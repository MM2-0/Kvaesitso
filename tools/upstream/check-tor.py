#!/usr/bin/env python3
"""Check the upstream for Telos Network."""

import json
import os
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[2]
MAVEN = "https://repo.maven.apache.org/maven2/info/guardianproject/tor-android"
GUARDIAN_PATH = "info/guardianproject/tor-android"
GUARDIAN_MAVEN = f"https://raw.githubusercontent.com/guardianproject/gpmaven/master/{GUARDIAN_PATH}"
GUARDIAN_INDEX = f"https://api.github.com/repos/guardianproject/gpmaven/contents/{GUARDIAN_PATH}?ref=master"


def read(url, *, limit=None):
    headers = {"User-Agent": "Telos-Upstream-Sentinel"}
    if limit is not None:
        headers["Range"] = f"bytes=0-{limit - 1}"
    # Anonymous GitHub API calls from shared runners hit the rate limit; send the token there only.
    if url.startswith("https://api.github.com/") and (token := os.environ.get("GH_TOKEN")):
        headers["Authorization"] = f"Bearer {token}"
    with urlopen(Request(url, headers=headers), timeout=15) as response:
        return response.read() if limit is None else response.read(limit)


def version(text):
    return tuple(map(int, text.split(".")))


def stable_maven_version(value):
    return value and re.fullmatch(r"\d+(?:\.\d+)+", value)


def tor_aar(root, candidate):
    stem = f"{root}/{candidate}/tor-android-{candidate}"
    try:
        pom = ET.fromstring(read(f"{stem}.pom"))
        fields = tuple(pom.findtext(f"{{*}}{field}") for field in
                       ("groupId", "artifactId", "version", "packaging"))
        if fields != ("info.guardianproject", "tor-android", candidate, "aar"):
            return None
        aar = f"{stem}.aar"
        # Probe the ZIP header instead of downloading each native archive.
        if read(aar, limit=4) == b"PK\x03\x04":
            return aar
    except HTTPError as error:
        if error.code != 404:
            raise
    return None


def latest_tor_android():
    metadata = ET.fromstring(read(f"{MAVEN}/maven-metadata.xml"))
    central = {node.text for node in metadata.findall("./versioning/versions/version")
               if stable_maven_version(node.text)}
    # Guardian's maven-metadata.xml can lag behind its published version directories.
    directories = json.loads(read(GUARDIAN_INDEX))
    guardian = {entry["name"] for entry in directories
                if entry["type"] == "dir" and stable_maven_version(entry["name"])}
    for candidate in sorted(central | guardian, key=version, reverse=True):
        # Match Gradle's repository order when the same version appears in both.
        for root, published in ((MAVEN, central), (GUARDIAN_MAVEN, guardian)):
            if candidate in published and (aar := tor_aar(root, candidate)):
                return candidate, aar
    raise RuntimeError("No published stable Tor Android AAR verified")


def main():
    network = (ROOT / "services/network/build.gradle.kts").read_text()
    pinned = re.search(r'"info\.guardianproject:tor-android:([\d.]+)"', network).group(1)
    latest, aar = latest_tor_android()
    status = "update available" if version(latest) > version(pinned) else "no newer verified version"
    report = [
        "## Tor upstream checks",
        f"- Telos Network tor-android: pinned {pinned}, latest verified {latest} ({status}). [AAR]({aar})",
    ]
    result = "\n".join(report)
    print(result)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with Path(summary).open("a", encoding="utf-8") as output:
            print(result, file=output)


if __name__ == "__main__":
    main()

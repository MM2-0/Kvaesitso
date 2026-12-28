package rikka.shizuku.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ServerLogTest {

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void oversizedLegacyLogIsDiscardedInsteadOfArchived() throws Exception {
        File log = new File(temp.getRoot(), "starter.log");
        File backup = new File(temp.getRoot(), "starter.log.old");
        Files.writeString(log.toPath(), "x".repeat(128));
        Files.writeString(backup.toPath(), "x".repeat(128));
        ServerLog.appendLine(log, "new\n", 16L);
        assertEquals("new\n", Files.readString(log.toPath()));
        assertTrue(!backup.exists());
    }

    @Test
    public void appendLine_rotatesWhenCapReached() throws Exception {
        File log = new File(temp.getRoot(), "starter.log");
        File backup = new File(temp.getRoot(), "starter.log.old");

        ServerLog.appendLine(log, "first-line\n", 16L);
        ServerLog.appendLine(log, "second-line\n", 16L);
        assertEquals("first-line\nsecond-line\n",
                Files.readString(log.toPath(), StandardCharsets.UTF_8));

        // File size (23 bytes) >= 16 bytes -> next append rotates to starter.log.old.
        ServerLog.appendLine(log, "third-line\n", 16L);
        assertTrue(backup.isFile());
        assertEquals("first-line\nsecond-line\n",
                Files.readString(backup.toPath(), StandardCharsets.UTF_8));
        assertEquals("third-line\n",
                Files.readString(log.toPath(), StandardCharsets.UTF_8));
    }
}

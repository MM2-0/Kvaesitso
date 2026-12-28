# Telos Files

![Telos Files](https://raw.githubusercontent.com/koukomin/Telos-Launcher/main/docs/public/img/telos-development-06-files.webp)


A file manager for your phone, for network storages and for cloud storages. Its layout takes inspiration from
Solid Explorer and MiXplorer (no code was copied).

::: info At a glance
<Badge type="tip" text="local storage" /> <Badge type="tip" text="WebDAV, Nextcloud, ownCloud" />
<Badge type="tip" text="SFTP, SMB, FTP" /> <Badge type="tip" text="Dropbox, Google Drive, OneDrive" />
<Badge type="tip" text="ISO and zip folders" /> <Badge type="tip" text="RAW HEIC HEVC thumbs" />
<Badge type="warning" text="Cryptomator (read only, experimental)" /> <Badge type="warning" text="root explorer (optional, untested)" />
:::

## Workspace and transfers

Files remembers up to 16 folder tabs and its two-pane workspace. The settings menu exports/imports display options, bookmarks, toolbar shortcuts and workspace as validated JSON, without account credentials. Import is disabled while the local transfer queue has unfinished work.

Local copy/move has a persistent queue, progress, pause/resume and up to 50 history entries. After an app restart, interrupted work is paused until you explicitly resume it. Cancelling retains completed copies and originals. Move removes only verified original files; newly added source files are retained. Final publication preserves any concurrently created destination. A power loss during that final write may leave incomplete output; the original and verified staging are retained, and resume refuses to replace mismatching output until the collision is resolved. Network/archive/vault transfers do not yet have persistent resume; cross-provider moves conservatively retain their originals.

Collections provide read-only recent files, bookmarks and file-type categories. Toolbar settings choose and order up to two optional shortcuts. Local folders can be shared read-only over HTTP during a visible foreground dialog, on a private LAN address with a random access link. Sharing stops when you close the dialog or background the app; it is not encrypted and requires filesystem support for secure directory-relative access.

## Pages in this section

| Page | Contents |
| --- | --- |
| [Σύγκριση MiXplorer και Solid Explorer](./feature-comparison) | Αναλυτικός πίνακας δυνατοτήτων, ελλείψεων και σταδίων υλοποίησης |
| [Browsing and file operations](./browsing) | Home page, drawer, breadcrumbs, views, sorting, search, selection, copy and paste, properties, opening files |
| [Root explorer](./root) <Badge type="warning" text="root" /> | Superuser mode, warnings, permissions, remounting `/system` |
| [Network and cloud storages](./network-cloud) | WebDAV, Nextcloud, ownCloud, SFTP, SMB, FTP, Dropbox, Google Drive, OneDrive, with per-provider client ID setup |
| [Password file encryption](./password-encryption) | Chunked authenticated AES-GCM, private staging and explicit output limitations |
| [Archives and Cryptomator vaults](./archives-vaults) | Browsing and unpacking archives, zip, read-only vaults |

For how the code is organised see the developer page [Telos Files internals](../../../developer-guide/project-structure/telos-files).

## How to open it

The file list sits on the wallpaper blur without a square frame. Tabs, new tab, two panes and settings sit in a floating pill. On a light wallpaper with a dark theme, the glass is thickened so white labels stay readable. The add button and the list stay above the system navigation bar.

Telos Files is a [virtual app](../#how-the-built-in-apps-work). Tap its icon in the app grid or find it in search.
You can switch it on and off in [Telos Store](../store/). It registers no file type of its own with Android, but
it opens pictures, videos and documents in the other Telos apps.

## Permissions

| Needed for | Permission | Notes |
| --- | --- | --- |
| Showing the files on the phone | **All files access** (`MANAGE_EXTERNAL_STORAGE`) on Android 11 and later; storage read and write on older versions | A gate screen "To show and manage the files on your phone, Telos needs access to all files." has **Allow access** and **Not now** |
| Network and cloud storages | Internet | Used only for the storages you added |
| Root explorer | A superuser grant from your root manager | Optional, see [Root explorer](./root) |
| Opening files in other apps | None | Files are handed over through a file provider |

Without All files access, only the gate screen is shown.

## A tour of the screens

### Gate screen

Shown until the permission is granted. **Allow access** opens Android's "All files access" page for Telos (or the
legacy storage permission prompt on Android 10 and older).

### Home page

| Section | Contents |
| --- | --- |
| Storage | One card per volume: **Internal storage**, and SD cards or USB drives, with a usage bar and "N free of M" |
| Quick access | Downloads, Camera, Pictures, Music, Movies and Documents of the internal storage (created if missing) |
| Favorites | Folders you added to favorites, each with a remove button |
| Network and cloud | Your saved [connections](./network-cloud), with free/total space when the server reports a quota |
| Tools | **Root file system**, enabled only while the [root explorer](./root) is on |

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:7b400c1282e82e9fdfdae3314a532c3a6cfac4a4042869dc2a6867b07c1ebcb2 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:f6ad065eb8a55cbfff258524b9e63bf743cbe40cf810d11faad81dc904b6fc04 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:f24df8e253be9f02af25f37ac91953d72a9868e4aebb030e6cd1176506ddabe8 -->

To install a single APK in a work profile, long-press the APK, open More, and choose **Install in work profile**. Review the APK and choose the work profile in the installer. This requires authorized Shizuku or root and an unlocked work profile. The install does not replace an existing app; use Applications to add an already installed version. Split APK bundles require a compatible installer.

In **Home → Storage**, Files can show work, Private Space and supported Dual Apps profiles.

<!-- /coderabbit-ai-generated:v1 -->

A locked card asks Android to resume the profile. If the storage path is accessible it opens in Files; otherwise Android’s document picker opens. Choose its Work tab to select an individual file. Your profile owner must allow cross-profile file picking; availability varies by Android and administrator policy. This does not mount the work profile as a folder.

<!-- /coderabbit-ai-generated:v1 -->

### Storage drawer

<!-- /coderabbit-ai-generated:v1 -->

The drawer (storage icon at the top left) lists Home, every volume with its free space, Favorites, Network and
cloud connections (free/total when known, plus **Add or manage...**), and Tools with the root explorer switch.

<!-- /coderabbit-ai-generated:v1 -->

### Folder view

**Require lock to open Files** is in the **More** menu and is off by default. When it is on, opening Telos Files asks
for the system PIN, pattern, password or biometrics, or the launcher PIN if you set one.

Top bar with the folder name, a **search** icon and a three-dot **More** menu. Under it a **breadcrumb** path bar
(Home > storage > folders) where every part is tappable. A **+** button creates a folder or a file. A progress bar
under the title shows loading. See [Browsing](./browsing).

### Selection bar

Long-press an entry to start selecting. The bar shows "N selected", **Copy**, **Cut**, **Delete** and a **More** menu.

### Bottom bars

A task bar with a progress and **Cancel** while copying, moving, deleting, compressing, extracting or downloading,
and a paste bar "N items to copy" with **Paste here** or **Move here** and **Cancel**.

## Feature matrix

| Feature | Local | Root | Network and cloud | Archive | Cryptomator vault |
| --- | --- | --- | --- | --- | --- |
| Browse and open | yes | yes | yes (downloaded first) | yes (extracted first) | yes (decrypted first) |
| New folder, new file | yes | yes | yes | no | no |
| Rename | yes | yes | yes | no | no |
| Delete | yes | yes | yes | no | no |
| Copy and move | yes | yes | yes, also across storages | copy out only | copy out only |
| Compress to zip | yes | no | no | no | no |
| Extract here | yes | no | no | from the local file | no |
| Search | recursive | recursive | current listing only | no | no |
| Properties and checksums | yes | yes | partly | partly | partly |
| Change permissions | no | yes | no | no | no |
| Share | yes | yes | yes (downloaded first) | yes | yes |
| Status | stable | <Badge type="info" text="untested" /> | stable | stable | <Badge type="warning" text="experimental" /> |

## Settings and stored state

Telos Files has no separate settings screen. View, sorting and hidden-file choices are remembered per folder; defaults from earlier versions are preserved.

| Setting | Where | Default | Effect |
| --- | --- | --- | --- |
| View | View button | List | List or two grid sizes, remembered per folder |
| Sort | More > Sort by... | Name, ascending, folders first | Name, date, size or type, remembered per folder |
| Hidden files | More > Show hidden files | hidden | Shows entries starting with a dot |
| Favorites | More > Add to favorites | none | Folders on the home page and in the drawer |
| Connections | Settings > Integrations > Cloud and network storage, or drawer > Add or manage | none | See [Network and cloud](./network-cloud) |

## Security of stored secrets

Passwords, private keys, client secrets and tokens of saved connections are encrypted with a key held in the Android
Keystore, which does not leave the device. Cryptomator passwords are never stored.

## Not supported

| Not supported | Reason |
| --- | --- |
| Mega | Its own encryption protocol is not implemented |
| iCloud | Apple has no public API |
| gocryptfs, EncFS, VeraCrypt | Not implemented |
| Writing to Cryptomator vaults | Read only |
| Shared client IDs for cloud storages | You need your own |
| Trash or undo | Delete is permanent |
| Writing into archives | Archives are read only |

## Limitations

- Everything runs in the launcher process, so a very large copy keeps the launcher busy; use **Cancel** if needed.
- Remote storages have no thumbnails and no recursive search.
- File names cannot contain `/`.

## Troubleshooting

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:26c23187f97cc167fd345006938ae202a3fcb936a71377e72eba65a47065d614 -->

When Files cannot open the current folder, use **Retry** to try again. The root access option remains available when applicable.

<!-- /coderabbit-ai-generated:v1 -->

| Problem | Try this |
| --- | --- |
| Only the gate screen shows | Tap **Allow access** and enable All files access for Telos |
| A folder says "Cannot open this folder" | The app cannot read it (for example `Android/data` on newer Android). Use the root explorer if you have root |
| The SD card is missing | Tap **Refresh** in the More menu to re-read the volumes |
| A file opens in the wrong app | Telos opens pictures in Photos, videos in Video and documents in Telos Viewer. Others use Android's chooser |
| Related apps | [Photos](../photos/), [Video](../video/) |

## Καρτέλες και δύο πάνελ

Η επάνω γραμμή ανοίγει νέες καρτέλες και ενεργοποιεί τα «Δύο πάνελ». Κάθε καρτέλα διατηρεί τον δικό της φάκελο και τις επιλογές της. Τα πάνελ εμφανίζονται δίπλα-δίπλα σε αρκετά μεγάλη οθόνη και το ένα πάνω από το άλλο σε μικρότερη. Το ενεργό πάνελ επισημαίνεται με το χρώμα του Telos. Copy/Cut/Paste μοιράζονται μεταξύ καρτελών. Με παρατεταμένο πάτημα και σύρσιμο μεταφέρετε επιλογή στο άλλο πάνελ και ο διάλογος ζητά αντιγραφή ή μετακίνηση πριν εκτελέσει την εργασία.

Με επιλογή πολλών αρχείων, το μενού προσφέρει «Μαζική μετονομασία»: όνομα/επέκταση, αρίθμηση με padding, εύρεση και αντικατάσταση με προαιρετική κανονική έκφραση. Εμφανίζεται preview και ελέγχονται οι συγκρούσεις πριν ξεκινήσει η αλλαγή. Σε αποτυχία επιχειρείται επαναφορά των αρχικών ονομάτων· αν η πηγή δεν επιτρέψει την επαναφορά, εμφανίζεται σχετικό μήνυμα.


## Κλειδιά SSH, Shizuku και αναζήτηση παντού

- **Κλειδιά SSH:** στη σύνδεση SFTP, το «Δημιουργία ζεύγους κλειδιών» φτιάχνει κλειδί RSA 3072. Το «Αντιγραφή δημόσιου κλειδιού» το αντιγράφει για να το βάλεις στο `~/.ssh/authorized_keys` του server. Το ιδιωτικό κλειδί αποθηκεύεται κρυπτογραφημένο μαζί με τη σύνδεση.
- **Shizuku:** από το μενού «Πρόσβαση μέσω Shizuku» το Files δουλεύει με τα δικαιώματα του Shizuku (adb), χωρίς root, και ανοίγει Android/data, Android/obb κ.ά. Την πρώτη φορά το Shizuku ζητά άδεια· μετά την έγκριση πάτα ξανά την επιλογή.
- **Αναζήτηση σε όλους τους χώρους:** στα φίλτρα αναζήτησης, η επιλογή ψάχνει στον εσωτερικό χώρο, στις κάρτες SD και στα USB, όχι μόνο στον τρέχοντα φάκελο (έως 300 αποτελέσματα).
- **Μουσική από το δίκτυο:** τραγούδια σε WebDAV/SFTP/SMB/FTP/cloud παίζουν απευθείας, όπως τα βίντεο, με τα διπλανά τραγούδια ως λίστα.

## Ανάλυση χώρου και διπλότυπα

Ανοίξτε τοπικό φάκελο και επιλέξτε «Ανάλυση χώρου» από το μενού. Θα δείτε χώρο ανά τύπο και τα δέκα μεγαλύτερα αρχεία. Η εύρεση πανομοιότυπων αρχείων συγκρίνει μέγεθος, SHA-256 και τελικά τα ίδια τα bytes. Πατήστε διαδρομή για να ανοίξετε τον φάκελο· δεν γίνεται αυτόματη διαγραφή. Η σάρωση δεν ακολουθεί symlinks, σταματά στις 50.000 εγγραφές και αναφέρει μερικά αποτελέσματα όταν υπάρχουν μη προσβάσιμοι φάκελοι. Κλείσιμο του διαλόγου ακυρώνει την εργασία. Δεν καλύπτει root, remote, archive ή vault φακέλους.

### Storage analysis

The local-folder menu offers storage analysis, the ten largest files and byte-verified duplicate groups. No files are automatically deleted. Scans are cancellable, skip symlinks and stop at 50,000 entries; inaccessible folders and limits produce an explicit partial-results note. Root, remote, archive and vault paths are excluded.


## Κοινός κάδος Telos

Πριν από διαγραφή επιλέγετε μεταφορά στον κάδο ή οριστική διαγραφή. Τα τοπικά αρχεία μεταφέρονται ατομικά σε ιδιωτικό φάκελο του app στον ίδιο χώρο αποθήκευσης· αποτυχία μεταφοράς δεν διαγράφει το πρωτότυπο. Προεπιλεγμένη διατήρηση: 30 ημέρες, ρυθμιζόμενη σε 1–365 ημέρες για επόμενες διαγραφές. Οι ήδη αποθηκευμένες ημερομηνίες λήξης δεν αλλάζουν. Ο καθημερινός καθαρισμός αφαιρεί ληγμένα στοιχεία όταν το Android εκτελέσει την εργασία. Ο κάδος είναι διαθέσιμος από Files, Viewer και Media, με επαναφορά στην αρχική θέση χωρίς αντικατάσταση υπάρχοντος αρχείου.

Χωρίς δικαίωμα πρόσβασης στο τοπικό αρχείο, φωτογραφίες/βίντεο/ήχος μπορούν να χρησιμοποιήσουν τον κάδο του Android (Android 11+), με συναίνεση του συστήματος και σταθερή διατήρηση 30 ημερών. Εμφανίζονται έως 1.000 στοιχεία του συστήματος που επιτρέπουν τα τρέχοντα δικαιώματα πολυμέσων. Remote/root/archive/vault πηγές και providers που δεν επιτρέπουν ασφαλή μεταφορά δεν έχουν γενικό κάδο· η οριστική διαγραφή ζητά επιβεβαίωση. Ο ιδιωτικός κάδος αφαιρείται όταν απεγκατασταθεί το Telos ή διαγραφούν τα δεδομένα του app.

### Shared trash

Files, Viewer and Media share a delete/trash choice and restore UI. Local files use an atomic same-volume move with durable metadata, a default 30-day retention configurable to 1–365 days for future deletions, and daily expiry cleanup. Restore never overwrites an existing file. Android-managed media trash uses the system’s fixed 30-day retention and permission dialog. Unsupported storages offer explicitly confirmed permanent deletion. The private trash is removed on app uninstall or app-data deletion.


**Γέμισε τον κάδο** σαρώνει άχρηστα αρχεία (cache του Telos, προσωρινά, logs, μικρογραφίες, παλιά APK στα Λήψεις, άδειους φακέλους) και τα βάζει στον κάδο όπου γίνεται. Ιδέες από [SD Maid SE](https://github.com/d4rken-org/sdmaid-se) (GPL-3), χωρίς αντιγραφή κώδικα. Στο virtual app Κάδος ρυθμίζεις αυτόματο καθάρισμα ανά ώρα/μέρα/εβδομάδα/μήνα, μόνο στη φόρτιση, και παράλειψη στο Battery Saver. Το Shizuku/root (υπολείμματα απεγκατεστημένων εφαρμογών, `pm trim-caches`) είναι **ανενεργό** μέχρι να το ενεργοποιήσεις μετά από προειδοποίηση.

Ο ίδιος διάλογος χρησιμοποιείται επίσης για εγγραφές ραδιοφώνου/φωνής/κλήσεων/οθόνης, ολοκληρωμένα αρχεία Downloads και το Delete στην ειδοποίηση screenshot. Οι εγγραφές κλήσεων παραμένουν κρυπτογραφημένες μέσα στον ιδιωτικό κάδο. Προσωρινά ή ημιτελή αρχεία εργασιών δεν αντιμετωπίζονται ως ολοκληρωμένα αρχεία χρήστη.

The same deletion choice also covers radio/voice/call/screen recordings, completed download outputs and screenshot notification actions. Call recordings remain encrypted in the private trash. Temporary or unfinished transfer files are not treated as completed user files.


## Προχωρημένη αναζήτηση και πληκτρολόγιο

Το κουμπί φίλτρων προσφέρει τύπο, επεκτάσεις, μέγεθος σε KiB και συμπεριληπτικά όρια ημερομηνίας τροποποίησης (έτος-μήνας-ημέρα). Η τοπική αναζήτηση μπορεί να περιλαμβάνει υποφακέλους. Το προσωρινό index κρατά έως 50.000 εγγραφές και περίπου 16 MiB μεταδεδομένων συνολικά, για ένα λεπτό, χωρίς να ακολουθεί symlinks. Εμφανίζονται έως 300 αποτελέσματα· όρια, βάθος και μη αναγνώσιμοι φάκελοι σημαίνονται ως μερικά αποτελέσματα. Πατήστε Ανανέωση για επαναδημιουργία. Στο δίκτυο, στα archives και στα vaults τα φίλτρα καλύπτουν την τρέχουσα λίστα.

| Συντόμευση | Ενέργεια |
| --- | --- |
| Ctrl+T / Ctrl+W | Νέα / κλείσιμο καρτέλας (η τελευταία παραμένει) |
| Ctrl+Tab / Ctrl+Shift+Tab | Επόμενη / προηγούμενη καρτέλα |
| Ctrl+F / Ctrl+R / Ctrl+H | Αναζήτηση / ανανέωση / κρυφά αρχεία |
| Backspace | Γονικός φάκελος |
| Ctrl+A / Ctrl+C / Ctrl+X / Ctrl+V | Επιλογή όλων / αντιγραφή / αποκοπή / επικόλληση |
| Ctrl+N / Alt+Up | Νέος φάκελος / πάνω φάκελος |
| F2 / Delete / Escape | Μετονομασία / διάλογος διαγραφής / κλείσιμο αναζήτησης ή ακύρωση επιλογής |

Οι συντομεύσεις επεξεργασίας στο πεδίο αναζήτησης παραμένουν διαθέσιμες για το κείμενο. Η οριστική τοπική διαγραφή συνδέσμου αφαιρεί μόνο τον σύνδεσμο. Η αντιγραφή μέσω τοπικού streaming δεν ακολουθεί symlinks και αρνείται υπάρχοντα αρχεία προορισμού.

### Advanced search and input

Local search supports type/extension, size and inclusive modified-date filters, optional subfolders, and a one-minute metadata cache bounded to 50,000 records and approximately 16 MiB. Results are capped at 300 and partial scans are labeled. Symlinks are not followed. Refresh invalidates the cache. Network, archive and vault filtering remains current-folder-only. Hardware shortcuts cover tabs, search, selection, copy/cut/paste, refresh, hidden files, folder creation, rename and confirmed deletion; search text-editing shortcuts are preserved. Internal panel drag-and-drop asks for copy or move. Permanent deletion unlinks symlinks without visiting targets, while streaming copy refuses symbolic links and existing destination files.

### Shizuku access

Shizuku access waits for the Android permission result before opening accessible folders. It uses the rights of the running Shizuku service, normally ADB shell; this is not superuser access and Android or the device vendor may still restrict folders. System partition remount controls are available only in superuser mode. Copy and drag operations retain the source access backend even when the destination tab uses another mode.

## FTP server

Open a supported local folder, then choose **FTP** from the overflow menu. Start sharing and use the displayed address, `telos` username and newly generated session password in a passive FTP client. Only the chosen folder is exposed; symbolic links cannot escape its directory handles. The session stops when the dialog closes or Telos enters the background. Unsupported filesystem providers fail to start. FTP is unencrypted; use a trusted local network.

Directory browsing, listings, file sizes, downloads and resumed downloads are supported. Uploads are off by default; enabling them permits new files up to 2 GiB each. Existing files are never overwritten, and failed uploads remove their own partial file. TLS, active-mode FTP, remote deletion/renaming, directory creation and upload resume are not implemented. At most four clients and 10,000 entries per listing are supported. This is a foreground transfer session, not a persistent background server.


## Export installed apps

Choose **Apps** in the overflow menu, search by app name or package and choose **Export**. Android asks where to create the file. Single-APK apps export as an APK; split apps export a ZIP containing base.apk and every split APK. A ZIP is not directly installable: installation requires a compatible split-package installer. App data and settings are not included. Interrupted exports are removed where the destination provider permits deletion; an app update during export is treated as a failed export.

## Automatic cache maintenance

Trash shows loading progress while reading its entries. Scheduled cleanup defaults to daily for new settings and respects an existing explicit off choice. It removes stale regenerable lyric, playlist, file thumbnail and launcher icon cache files, with a configurable per-directory budget. Modifying user documents, recordings, media databases, or active streaming caches requires their own controls. Broader junk cleaning remains a manual action.

Map tiles use a 48 MiB disk cache. Automatic maintenance also expires diagnostic crash reports after 30 days and reduces older reports to an 8 MiB budget. New floating dock file copies are stored as durable app files; the generic junk scanner excludes cache directories containing dock files, recovery work, active streaming data and other non-regenerable files.

The worker also removes expired gallery selection snapshots (seven days) and Stremio picker state (one day), using the same expiry rules as the owning screens. Lyrics have a 16 MiB write-time limit and recent access refreshes their eviction order.

Abandoned HDR bracket and still-export temporary files expire after seven days. The installer cleanup command only deletes the Store's temporary installer files; APK copies in dock, sharing, download or rollback folders are preserved.

### Cache budget and protected files

The scheduled budget applies per directory. The cleaner considers generated playlist, lyrics, icon, thumbnail, remote preview, temporary document copies, extracted comic pages, shifted subtitle, photo sharing, HDR, and Stremio pre-cache files. Files younger than a day are protected even when the folder exceeds its budget. Older files are removed oldest first to meet the target, and eligible files expire after seven days. The schedule can be disabled. Removable cache maintenance only targets Stremio pre-cache files.

The cleaner leaves imported subtitles, office undo files, PDF results, pending messages, edited clips, dock items, rollback copies, downloads and backups to the screens that own them. Live HTTP, image and media caches enforce their own budgets.

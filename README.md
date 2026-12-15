# Sweep for Android

Use JDK 17, Gradle 8.9 and Android SDK 35. The project does not include a Gradle wrapper. Run `gradle assembleDebug` and then `gradle connectedDebugAndroidTest` with a disposable emulator connected. Tests use a unique cache directory. These commands have not been run in the editing environment.

## Before using personal files

Test with disposable copies on Android 10 and Android 11 or newer. Deny and grant storage access, scan, switch filters, cancel a move, confirm a move, restart, restore, and cancel permanent deletion. Verify each file in the device file manager. Check that deleting one test item leaves other items untouched.

Sweep examines accessible Downloads, Documents, Pictures/Screenshots and WhatsApp Images and Documents directories up to three levels deep. Hidden items and unreadable files may be skipped. PDF age uses modification time. Duplicate matching protects the first matching path encountered, which may differ from the original download. Review paths before confirming. Rules reset on restart.

Trash occupies space in shared storage under .SweepTrash/v2. Other apps with storage access may change it. Keep a separate backup. A restore conflict leaves the item in Trash. Move the conflicting file elsewhere before retrying. Older versions used timestamp-prefixed files directly in .SweepTrash without storing the original folder. Enable hidden files in a file manager to recover these manually. Sweep leaves those files alone.

This personal build requests all-files access and installed package visibility. Review distribution requirements before publishing.

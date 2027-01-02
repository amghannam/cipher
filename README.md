# CIPHER

**Your data. Your control.**

CIPHER is a desktop application that encrypts files and folders into portable, passphrase-protected `.cph` containers.
It works entirely offline, without accounts, servers, or telemetry.

![Login keypad](docs/images/login.png)

![Encrypt screen with three queued items](docs/images/encrypt.png)

> [!WARNING]
> There is no way to recover a lost passphrase. CIPHER has not been independently audited. Keep a backup of important
> files, and read [SECURITY.md](SECURITY.md) before relying on it.

## Features

- Encrypt any combination of files and folders into a single container. Original files are never changed.
- Use your own passphrase, or generate a strong one from random words.
- Verify every new container right after it was written, before it replaces anything.
- Restore everything, or only the files you select, into a new folder. Existing files are never overwritten.
- Inspect a container without its passphrase, or verify its integrity and list its contents without extracting it.
- Detect wrong passphrases, modifications, and incomplete transfers.
- Decrypt containers on computers without CIPHER, with a [Python script](#decrypt-without-cipher).
- Process large files with constant memory, visible progress, and safe cancellation.
- Follow the system setting for reduced motion, which turns off all interface animations, including the one at startup.
- Review the operations of the current session, filtered by type and status.

| Inspect                                                            | Activity                                                          |
|:-------------------------------------------------------------------|:------------------------------------------------------------------|
| ![Inspect screen with verified integrity](docs/images/inspect.png) | ![Activity screen with four operations](docs/images/activity.png) |

## Technology

Java 25, JavaFX 27, Google Tink, Gson, SLF4J with Logback, JUnit 6, and Maven. The separate decryption script uses
Python and its `cryptography` package.

## User Guide

### Sign In and Out

CIPHER opens with an animation of less than five seconds, accompanied by sound. Press any key or click to skip it. You
can also start typing the access code right away, because the first digit already counts. To turn the animation or the
sounds off, see [Settings](#settings).

Enter the access code `0451` on the keypad or the keyboard. A soft sound confirms every digit, and the code
is checked after the fourth one.

Three wrong codes in a row lock the keypad for 30 minutes. Closing CIPHER neither ends the lockout nor resets the count
of wrong codes, and the correct code is refused until the countdown ends. **Exit** closes CIPHER.

**Sign Out** fades back to the keypad and clears the queue, entered passphrases, and activity history. It is unavailable
while an operation is running.

> [!NOTE]
> The access code is the same in every copy of CIPHER and only keeps the interface closed. Your files are protected by
> their passphrases, not by this code.

### Encrypt

1. Drop files or folders onto the **Encrypt** screen, or use **Add Files** and **Add Folder**. Files can have any type
   and any size that fits on the destination drive. A container can be encrypted again, and then needs both
   passphrases.
2. Enter a passphrase of 12 to 1,000 characters twice. Several unrelated words work well. Mere patterns such as
   `aaaaaaaaaaaa` or `password1234` are rejected. Alternatively, select **Generate** to get six random words, save them,
   and confirm that you did. Letters of all languages, digits, symbols, spaces, and emoji are allowed. CIPHER warns
   about invisible characters and about spaces at either end, and the field drops line breaks and tabs.
3. Check the container name and destination, then select **Initiate Encryption**.
4. Select **Open Folder** to see the new container highlighted in the file manager.

CIPHER reads every new container back from the drive, and discards it if anything is wrong with it. This takes
additional time, especially for large containers. You can turn it off in the [Settings](#settings).

CIPHER stops displaying a generated passphrase when the container has been created, and when you edit it, reset the
screen, or sign out. It cannot be displayed again. Use **Copy** to paste it into a password manager. The clipboard is
cleared after 60 seconds, and when you sign out or exit, unless you have copied something else since. You can copy the
passphrase again until encryption starts.

If you close the window during an operation, CIPHER asks first. It then stays open until the operation has stopped and
its temporary files are deleted. If some cannot be deleted, it shows where they are.

**Reset** empties the passphrase fields and suggests the name and destination again. It keeps the queue, which has its
own **Clear** button.

### Decrypt

1. Drop a `.cph` file onto the **Decrypt** screen. If you drop several, only the first one is used.
2. Enter its passphrase.
3. To restore only a part of the container, choose **Select** and mark files and folders in the list. Hold `Ctrl` or
   `Shift` to mark several. A folder includes everything inside it.
4. Check the destination, then select **Initiate Decryption**.

The files appear in a new folder named after the container once the whole container has been authenticated, even if you
restore only a part of it. **Open Folder** shows them in the file manager, and highlights the item if there is only one.
**Reset** empties all fields and deselects the container, here and on the **Inspect** screen.

### Decrypt Without CIPHER

Containers do not depend on CIPHER. The script [`tools/decrypt_cph.py`](tools/decrypt_cph.py) decrypts them on any
computer with Python 3.10 or later. It is a single file and not part of the installed application, so keep a copy of it
with your containers.

1. Install the package that provides the encryption algorithms. An internet connection is required for this step.

   ```shell
   python -m pip install cryptography
   ```

2. Run the script, and enter the passphrase when it asks for it. Nothing is displayed while you type.

   ```shell
   python decrypt_cph.py Documents.cph
   ```

On Windows, the command may be `py` instead of `python`, and on macOS and Linux `python3`.

The files appear in a new folder next to the container. To use another location, add `--destination` and an existing
folder. As in CIPHER, existing files are never overwritten, and nothing is restored unless the whole container has been
authenticated. The script always restores everything, and it cannot create containers.

To use the script in a pipeline, pass the passphrase as the first line of the standard input, encoded in UTF-8. There is
deliberately no option for it, because other programs can see the command line. The exit code is `0` for success, `1`
for a failure, `2` for invalid arguments, and `130` after `Ctrl`+`C`.

### Inspect

Select a container to see its format and algorithms. This only validates its structure. Enter the passphrase and select
**Verify Integrity** to prove that the contents are complete and unmodified. **Show Contents** then lists the files and
folders.

### Select Files and Folders

CIPHER has its own file browser. Open folders with a double-click, or paste a full path into the field at the top and
press `Enter`. Type while the list has the focus to filter it by name. When you select a destination, **New Folder**
creates one on the spot. Shortcuts pinned to the Windows file dialog, and devices without a drive letter such as phones,
are not listed.

### Settings

Changes take effect and are saved immediately, and the line at the bottom names the latest one. Nothing is saved while a
default location refers to a folder that does not exist. **Restore Defaults** resets all settings.

| Section           | Options                                                                           |
|:------------------|:----------------------------------------------------------------------------------|
| Default locations | The folders that are suggested for new containers and decrypted files             |
| Encryption        | Whether new containers are verified right after they were written                 |
| Startup           | Whether the startup animation plays, together with its sound                      |
| Interface sounds  | Whether sounds play at all, and which events they accompany                       |
| Confirmations     | Whether CIPHER asks before you clear the encryption queue or the activity history |

### Keyboard

| Key                                          | Action                                             |
|:---------------------------------------------|:---------------------------------------------------|
| Any key during the startup animation         | Skip the animation                                 |
| `0` to `9`, `Backspace`, `Esc` on the keypad | Enter, correct, or clear the access code           |
| `Ctrl`+`1` to `Ctrl`+`5`                     | Switch screens                                     |
| `Enter` in a passphrase field                | Start the operation                                |
| `Delete` in the queue                        | Remove the selected items                          |
| `Enter`, `Backspace` in the file browser     | Open the selected item, or go to the parent folder |
| `F1`                                         | Open the About dialog                              |
| `Ctrl`+`L`                                   | Sign out                                           |

## Development

### Prerequisites

- JDK 25 or later, with `JAVA_HOME` set to it
- An internet connection for the first build, which downloads Maven and the dependencies
- Python 3.10 or later with the `cryptography` package, only for the tests of the decryption script

### Commands

Use `.\mvnw.cmd` in PowerShell and the Windows command prompt, and `./mvnw` in other shells.

| Command                      | Purpose                                 |
|:-----------------------------|:----------------------------------------|
| `./mvnw compile javafx:run`  | Start the application                   |
| `./mvnw test`                | Run all tests                           |
| `./mvnw verify`              | Run all tests and the code style checks |
| `./mvnw clean verify -Pdist` | Build the standalone application        |

The tests include the user interface and need no display. They temporarily require about 1.5 GB of free disk space.

Maven does not run the tests of the [decryption script](#decrypt-without-cipher). Run them with
`python -m unittest discover tools`.

### IntelliJ IDEA

1. Open the directory that contains `pom.xml`, and let IntelliJ import the Maven project.
2. Under **File > Project Structure > Project**, select a JDK 25.
3. Run the **CipherLauncher** configuration, which is stored in `.run`. It passes the option that allows JavaFX to load
   its native libraries and CIPHER to call Windows. Without `--enable-native-access=ALL-UNNAMED`, Java prints a warning
   at startup.

Start `CipherLauncher` rather than `CipherApplication`, which cannot be started directly from the class path.

To work on the decryption script as well, install the Python plugin. Under **File > Project Structure**, add a Python
interpreter that has the `cryptography` package to **SDKs**, and a **Python** facet that uses it to the `CIPHER` module.
Without them, IntelliJ may mark the imports of the script as errors. The JDK of the project stays the same.

### Packaging

The `dist` profile uses `jpackage` to create `target/dist/CIPHER`. This folder includes the Java runtime and runs on
computers without Java. Start `CIPHER.exe`, and delete the folder to remove the application. Settings and logs are
stored separately, as listed in [ARCHITECTURE.md](docs/ARCHITECTURE.md#configuration).

To build an installer that adds a Start menu entry and opens `.cph` files with CIPHER, install version 3.14 of the
[WiX Toolset](https://github.com/wixtoolset/wix3/releases) and run:

```shell
./mvnw clean verify -Pdist -Dpackage.type=msi
```

The installer needs no administrator rights and always uses the folder `%LOCALAPPDATA%\CIPHER App`, because uninstalling
deletes that folder completely. Settings and logs are kept. `packaging/test-installer.ps1` installs, starts, and
uninstalls CIPHER to check all of this.

Packages can only be built for the operating system that runs the build. The included runtime comes from the JDK used
for the build, so check its license before distributing the result.

### Continuous Integration

GitHub runs all tests on Windows, macOS, and Linux for every change to `main` and every pull request, and tests the
Windows installer. It also tests the decryption script on all three systems, with the oldest supported and a recent
version of Python. The steps are defined in `.github/workflows/build.yml`.

### Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Container format](docs/CONTAINER_FORMAT.md)
- [Security](SECURITY.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md)

## Known Limitations

- Only contents, names, and modification times are preserved. Permissions, attributes, and alternate data streams are
  not.
- A modification time that the destination drive refuses is left out. The contents are restored nevertheless.
- Symbolic links and junctions are skipped inside folders and cannot be selected directly. Shortcuts are stored as
  ordinary files.
- An entire drive cannot be selected, only the files and folders on it.
- One container holds up to 1,000,000 files and folders. Folders that are nested thousands of levels deep cannot be
  encrypted.
- Files that another program has locked cannot be read. The operation then stops instead of leaving them out.
- Drives formatted with FAT32 cannot store files of 4 GB or more, which includes containers. CIPHER checks this before
  it starts writing.
- Items with names that Windows does not allow, or with more than 255 characters, cannot be encrypted on any system.
- A container cannot be extended. Restoring only a part of it still reads all of it.
- An operation cannot be paused or resumed.
- The application is not digitally signed, so Windows may show a warning when it starts.
- CIPHER has been used on Windows 11 only. On macOS and Linux, only the automatic tests run.

## License

CIPHER is source-available under the [PolyForm Noncommercial License 1.0.0](LICENSE.md). You may use, change, and share
it for any noncommercial purpose. Commercial use requires separate permission from the copyright holder. Third-party
components remain under [their own licenses](THIRD_PARTY_NOTICES.md).

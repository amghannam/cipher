# Architecture

CIPHER is a single-process desktop application without a server, database, or network access. Its parts are connected
through constructors in one place. There is no dependency injection framework.

## Components

```mermaid
flowchart TD
    application --> ui
    ui --> access
    ui --> service
    ui --> config
    access --> config
    config --> service
    service --> operation
    service --> container
    container --> crypto
```

The diagram shows the main direction of dependencies. No package depends on one above it. All packages may use
`exception`.

| Package       | Responsibility                                                                            |
|:--------------|:------------------------------------------------------------------------------------------|
| `application` | Startup, shutdown, sessions, and construction of all components in `CompositionRoot`      |
| `ui`          | Views, controllers, presentation state, animations, and sounds                            |
| `ui.control`  | Reusable controls, such as the passphrase field and drop zone                             |
| `access`      | The access code and the lockout after repeated failures                                   |
| `service`     | Use cases that work with files: encrypt, decrypt, inspect, verify, and browse folders     |
| `operation`   | Background execution, progress, cancellation, and activity history, independent of JavaFX |
| `container`   | The `.cph` format on top of streams, without access to the filesystem                     |
| `crypto`      | Passphrases, their rules and generation, key derivation, and authenticated encryption     |
| `config`      | Settings and the locations of application files                                           |
| `exception`   | The failures that CIPHER can explain to the user                                          |

The script `tools/decrypt_cph.py` is not part of the application. It implements the container format a second time, in
Python, so that containers can be decrypted without CIPHER. It shares no code with the application, and its tests are
next to it. They decrypt the same reference container as `FormatCompatibilityTest`, so both implementations have to
agree. A change to the format or to the rules for names has to be made in both.

Responsibilities within `ui` are divided as follows:

- Each controller handles the input and output of one view. `MeasuredQueue` measures queued items, `SuggestedText` fills
  inputs without overwriting what the user entered, and `ContainerName` and `DefaultDestination` in `service` hold the
  rules for names and default folders.
- `OperationForm` contains what the screens for encryption, decryption, and inspection have in common: when an operation
  can start, and how it starts. It checks the input again at the start, because a folder can disappear in the meantime.
  `OperationActions` holds their buttons. `ContainerInput` combines the container and the passphrase, which both
  decryption and inspection need. It also tells whether a result still belongs to the selected container.
- `DestinationInput` suggests and checks the destination folder. `CheckedFolder` does the checking in the background,
  because an unreachable network folder would otherwise freeze the window for seconds.
- `ContentChoiceController` lets the user select what to restore. It shows a `ContentsPane`, which shares its table and
  `FilterField` with the file browser, and the `SelectionPane` interface with all dialogs for selecting items.
- `LatestQuery` discards outdated results when the user selects something else in the meantime.
- `Theme`, `StatusBar`, and `ApplicationInfo` define the appearance, the bar at the bottom, and the names that all
  windows show. `EmblemPart` contains the only copy of the emblem. `EmblemLight` is the light that circles it on the
  login screen.
- `NewPassphraseController` handles the passphrase for a new container, whether entered or generated.
  `PassphraseClipboard` copies generated ones, and removes them from the system clipboard again.
- The file browser consists of `FileBrowserPane` for navigation and selection, `EntryTable` for the contents,
  `LocationList` for the starting points, and `NewFolderForm` for the names of new folders. `FolderService` in `service`
  lists and creates the folders. None of them opens a file.
- `StartupPane` contains the startup animation. It shares the layout of the login screen, because its last frame has to
  match the first one of that screen. `Soundtrack` keeps its sound in step, even if the audio device starts late.
- `AudioDevice` outlasts the sessions and holds one audio line open, so that sounds start without a noticeable delay.
- `SoundPlayer` decides which sounds to play according to the settings, and `SoundOutput` plays them. It joins sounds
  that belong together, such as the last digit and its result, into one. They cannot overlap, which a delay could not
  guarantee.
- `OperationCenter` publishes the state of the running operation and passes on requests to stop it. `CompositionRoot`
  connects its outcomes to sounds.

## Workflows

### Session

1. `SessionNavigator` creates a new `CompositionRoot` and shows the login screen. When the application starts,
   `StartupPane` plays first, unless the user has turned it off or the system asks for reduced motion. `WindowSize`
   limits the window to the size of the screen.
2. `LoginController` collects the digits, `CodeDisplay` shows how many there are, and `AccessCode` checks them.
   `LoginGuard` counts failures and locks the keypad for 30 minutes after the third one. Shortcuts of the main window
   are not registered before access is granted, and a container passed on the command line waits until then.
3. Meanwhile, `MainView` prepares the application out of sight. It creates one screen after another and handles input in
   between, because creating all of them at once would freeze the window for about half a second. The result is not part
   of the window until access is granted. If the user is faster, `ShellController` creates missing screens when they are
   opened.
4. Signing out removes a copied passphrase from the clipboard, closes the components, and starts again at step 1.
   Results that arrive after that, such as a list of contents, are not shown. Signing out is disabled while an
   operation is running.

### Encryption

1. `SourceScanner` lists the selected items and creates the manifest. Links are skipped and counted.
2. `EncryptionService` rejects an output that is also a source, even under another path. It creates a `PendingFile`, and
   checks the free space and, with `FileSizeLimit`, the largest file that the drive can store. The final size is known
   exactly in advance.
3. `ContainerEngine` derives the keys, writes the header, and returns a `ContainerWriter`.
4. `ContentCopier` streams each file. If a file changed since the scan, the operation fails instead of storing an
   inconsistent copy.
5. The writer completes the last segment, and the file is flushed to the drive.
6. Unless the user has turned this off, `FileCache` discards the copy in memory, and the file is read back and
   authenticated completely. Its manifest has to match the original one.
7. The file is renamed.

### Decryption

1. `ContainerFile` opens the container once and validates its structure.
2. The keys are derived and compared with the commitment. A wrong passphrase ends the operation before anything is
   written.
3. The manifest is authenticated and validated. `ContentSelection` reduces it to what the user selected, and the free
   space and the file size limit of the drive are checked.
4. `EntryRestorer` writes the files into a `StagingDirectory`. Other contents are read and discarded, because only the
   complete container can be authenticated.
5. After the last segment has been authenticated, the directory is renamed to a new folder named after the container.

Verification performs the same reading steps and discards the contents.

`tools/decrypt_cph.py` follows the same order, but always restores everything and does not check the drive in advance.

## Threading

| Thread                    | Work                                                        |
|:--------------------------|:------------------------------------------------------------|
| JavaFX application thread | All interface state, including the activity history         |
| `cipher-operation`        | One encryption, decryption, or verification at a time       |
| Virtual threads           | Short queries: queued items, container headers, and folders |
| `cipher-sound*`           | Virtual threads that open the audio output and play sounds  |
| `cipher-exit-sound`       | Keeps the process alive until the exit sound has ended      |

- `OperationRunner` passes all notifications to the JavaFX thread. Progress is reported at most about every 80 ms.
- Only one operation runs at a time. Parallel operations would compete for the same drive and complicate the interface.
- Cancellation is cooperative. The worker checks a token for every scanned item and every copied block. It is not
  checked during key derivation, which takes a fraction of a second, or after the output has been committed.
- When the user closes the window during an operation, `ExitRequest` keeps it open until the operation has stopped and
  cleaned up. If the application ends in another way, the operation has 10 seconds to do so.
- The exit button closes the window at once. Its sound has up to two seconds to end before the process does.

Memory use does not depend on file sizes, because contents are processed in 1 MiB segments. It grows with the number of
entries, because the manifest is held in memory. An integration test processes a 400 MB file with a 256 MB heap.

## Configuration

| System  | Settings                               | Logs                          |
|:--------|:---------------------------------------|:------------------------------|
| Windows | `%APPDATA%\CIPHER`                     | `%LOCALAPPDATA%\CIPHER\logs`  |
| macOS   | `~/Library/Application Support/CIPHER` | `~/Library/Logs/CIPHER`       |
| Linux   | `$XDG_CONFIG_HOME/cipher`              | `$XDG_STATE_HOME/cipher/logs` |

If a variable is missing or does not contain a full path, its usual default inside the home folder applies.

`LoginAttemptStore` keeps the number of failed sign-in attempts and the end of a lockout in `login.json`, next to the
settings. The file is read for every attempt, so several running instances share one count.

`SettingsStore` saves `settings.json` on every change by replacing the file. Missing or invalid values fall back to
their defaults individually, so a damaged file never prevents startup. Logs rotate daily and at 1 MB, and are limited to
14 days and 10 MB.

## Input Validation

No input is trusted, whether it comes from the user, a file, or a container. The interface explains problems early, and
the layers below enforce the rules again where a violation could cause harm.

| Input                         | Rules                                                                       | Location                                |
|:------------------------------|:----------------------------------------------------------------------------|:----------------------------------------|
| Access code                   | Only the digits `0` to `9`, one at a time                                   | `LoginController`                       |
| New passphrase                | 12 to 1,000 characters, and not predictable                                 | `PassphrasePolicy`, `EncryptionRequest` |
| Passphrase of a container     | Any text, because the key commitment decides                                | `ContainerEngine`                       |
| Container and folder names    | Allowed on every system, at most 255 characters                             | `EntryPath`, `ContainerName`            |
| Destination folder            | Full path of an existing folder, checked again at the start                 | `PathText`, `DestinationInput`          |
| Selected files and folders    | No links, devices, or entire drives                                         | `SourceScanner`, `FileKind`             |
| Selected contents             | Still part of the container when it is decrypted                            | `ContentSelection`                      |
| Output of an encryption       | Not one of the selected files, and replaced only after confirmation         | `EncryptionService`, `PendingFile`      |
| Containers                    | See the [reader requirements](CONTAINER_FORMAT.md#reader-requirements)      | `container`                             |
| Settings and sign-in attempts | Invalid values fall back to their defaults, and impossible ones are limited | `SettingsStore`, `LoginGuard`           |
| Command line argument         | Ignored unless it can be a path, then treated like a selected container     | `CipherApplication`                     |

`PassphrasePolicy` divides a passphrase into parts and requires at least six. `PredictableText` finds the repetitions,
sequences, rows of neighboring keys, and common words that count as a single part.

## Failure Handling

Expected failures are subclasses of the unchecked `CipherException` and carry a category rather than text to be parsed.
`FailureDescription` turns them into a message and advice. `FailureTrace` turns them into a log line that contains only
types and code locations, because exception messages often include paths.

`PendingFile` and `StagingDirectory` delete their temporary output unless it was committed. `TolerantFiles` retries both
renaming and deletion, because virus scanners briefly block new files. If something remains, closing throws a
`LeftoverOutputException`. Java attaches it to the failure or cancellation in progress as a suppressed exception, so the
original reason is kept. `OperationRunner` passes it on as a `LeftoverOutput`, and the interface shows the path.

## Decisions

| Decision                                                    | Reason                                                                                  |
|:------------------------------------------------------------|:----------------------------------------------------------------------------------------|
| Tink streaming encryption                                   | Segmenting, nonces, and truncation detection are easy to get wrong.                     |
| Custom container instead of encrypted ZIP                   | Hides names and sizes, and allows strict validation with a small parser.                |
| Manifest before contents                                    | Validates all names and sizes before the first file is written.                         |
| Key commitment                                              | Distinguishes a wrong passphrase from damage, and ties a container to one key.          |
| PBKDF2 from the JDK                                         | Avoids another cryptographic library. See [SECURITY.md](../SECURITY.md).                |
| Predictable passphrases are rejected, weak ones only rated  | A pattern protects nothing, but ratings are too inaccurate to overrule the user.        |
| Generated passphrases are made of words                     | They are easy to write down and type, and their strength is known.                      |
| Generated passphrases require a confirmation                | Repeating one would only reveal typing errors, not whether the user has saved it.       |
| New containers are read back by default                     | Users may delete the originals, so damage has to be found immediately.                  |
| `FileCache` calls Windows directly                          | The option that Java offers leaves files open on Windows, which blocks replacing them.  |
| The installer does not offer a choice of folder             | Uninstalling deletes the whole folder, which could contain files of the user.           |
| New folder for every decryption                             | Removes the need to merge with or overwrite existing files.                             |
| Explicit `ContainerWriter.finish()`                         | Closing a Tink stream completes it, so an aborted container must never be closed.       |
| No Java module descriptor                                   | Some dependencies are not modules. JavaFX itself is packaged as modules in the runtime. |
| Own file browser instead of the system dialog               | An application cannot change the theme of the system dialog.                            |
| New components for every session                            | Nothing has to be reset on sign-out, so no state can be forgotten.                      |
| Motion only in `Motion`, `StartupPane`, and the style sheet | Keeps animations restrained, and ensures that all of them honor reduced motion.         |
| Light on the login screen rests between its rounds          | A fade between dark colors steps visibly, and constant motion strains the processor.    |
| Main view prepared in steps on the JavaFX thread            | Signing in takes no noticeable time, and no other thread touches the interface.         |
| Audio line open but stopped                                 | Opening the first line is slow, and a playing one could keep the system awake.          |
| Session-only activity history                               | A persistent list of protected files would itself be sensitive.                         |
| Separate decryption script in Python                        | Files stay accessible without CIPHER, and a second decoder confirms the specification.  |
| The script is a single file that only decrypts              | It is easy to keep with containers, and only CIPHER has to create them correctly.       |

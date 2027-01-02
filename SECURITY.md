# Security

## Review Status

**CIPHER has not been independently audited.** It relies on established algorithms and libraries, and its own tests
cover tampering, truncation, and hostile containers, but tests are not a substitute for an external review. Do not rely
on CIPHER alone where a failure could endanger people, and keep a backup of important files.

## Threat Model

### Protected

CIPHER protects the contents of a `.cph` container against someone who obtains, copies, or modifies the file, for
example on a lost drive, in cloud storage, or in transit:

- **Confidentiality:** File contents, names, paths, individual sizes, and modification times are encrypted.
- **Integrity:** Changes to any part of the container are detected, including reordered, removed, or truncated data.
- **Safe extraction:** A hostile container cannot write outside the folder created for it, even if its author knows the
  passphrase.

### Not Protected

- **A compromised computer.** Malware, keyloggers, or other users with administrator rights can read the passphrase and
  the files while they are in use.
- **Weak passphrases.** Someone with the container can guess passphrases offline without any limit on attempts. CIPHER
  rejects passphrases with fewer than 12 characters, and those that are little more than repetitions, sequences,
  neighboring keys, or very common words. It rates other weak ones but accepts them, and it cannot recognize names,
  dates, or quotations.
- **Metadata of the container.** Its name, approximate content size, creation time, and use of CIPHER are visible.
- **The original files.** Encryption leaves them in place, and CIPHER does not provide secure deletion. Deleted files
  may be recoverable, particularly from solid-state drives.
- **Replacement with an older container.** An earlier container with the same passphrase is still authentic.
- **The login screen.** The access code is fixed, identical in every copy, and published in the README. It keeps the
  interface closed but protects no data. Its lockout after three wrong codes is equally limited: anyone with access to
  the user account can end it by deleting `login.json` or setting the system clock forward. Containers can be opened by
  anyone with the file and its passphrase.
- **Identity of the sender.** Anyone who knows the passphrase can create a container.
- **Harmful contents.** CIPHER never opens or runs what it restores, but it does not check for malware either. Treat
  files from others as you would treat any download.

## Cryptographic Design

| Purpose                       | Choice                                                      |
|:------------------------------|:------------------------------------------------------------|
| Encryption and authentication | AES-256-GCM-HKDF streaming from Google Tink, 1 MiB segments |
| Passphrase stretching         | PBKDF2-HMAC-SHA256 with 1,000,000 iterations                |
| Generated passphrases         | Six words, chosen with `SecureRandom` from a list of 7,776  |
| Key separation                | HKDF-SHA256 with distinct labels                            |
| Salt                          | 256 random bits from `SecureRandom` for each container      |
| Wrong passphrase detection    | Key commitment, compared in constant time                   |

- Every container has its own salt, and every encrypted stream its own derived key and nonce prefix. Encrypting the same
  files twice produces unrelated containers.
- A generated passphrase has about 77 bits of entropy, because its words are chosen independently and uniformly. The
  word list is public, and the strength does not depend on keeping it secret.
- The whole header is authenticated with every segment, so its parameters cannot be weakened unnoticed.
- The commitment binds a container to one key. It reveals whether a guessed passphrase is correct, which the encrypted
  contents would reveal at the same cost.
- **PBKDF2 was chosen over Argon2id** because the JDK provides it, which avoids a further cryptographic dependency. It
  does not require much memory and therefore resists specialized guessing hardware less well. The iteration count
  exceeds the OWASP recommendation of 600,000, and the format can identify another algorithm in the future. A long
  passphrase matters more than either choice.

[CONTAINER_FORMAT.md](docs/CONTAINER_FORMAT.md) describes every byte of the format.

## Decryption Script

`tools/decrypt_cph.py` decrypts containers without CIPHER. It is an independent implementation of the format in Python,
and has not been audited either. It performs the same checks as CIPHER, including those against hostile containers, and
also publishes its output only after the whole container has been authenticated. It differs in these respects:

- The algorithms come from Python and its `cryptography` package, which both use OpenSSL, instead of the JDK and Tink.
- Python cannot overwrite passphrases and keys, so they may remain in memory until the script ends, and in the page file
  or a crash dump after that.
- The passphrase is not displayed while it is entered, and cannot be passed on the command line. Passing it through the
  standard input is possible, but then the program or file that supplies it has to be protected.
- The script does not check the free space in advance. If the drive is full, it fails and deletes its output.

Only use a copy of the script from a source that you trust, because a manipulated one could reveal the passphrase.

## Assumptions

- The operating system, the Java runtime, and Google Tink work correctly, and `SecureRandom` is unpredictable. For the
  decryption script, the same applies to Python and its `cryptography` package.
- The user chooses or generates a strong passphrase and shares it through a separate channel.
- The installed copy of CIPHER is genuine. The distribution is currently not digitally signed.

## Sensitive Data

- **Passphrases** are never stored or logged. Input fields are cleared when an operation succeeds and discarded when the
  user signs out. Copying from them is disabled.
- **Generated passphrases** are displayed until the container has been created. Only they can be copied, and only with
  the **Copy** button. While a passphrase is on the clipboard, every program of the user can read it. CIPHER removes it
  after 60 seconds, on sign-out, and on exit, unless other content has replaced it. It also asks Windows to keep the
  passphrase out of the clipboard history and off other devices. Other clipboard managers may ignore this request, and
  after a crash the passphrase may stay on the clipboard.
- **Keys** and the working copies of passphrases are overwritten after use where CIPHER controls the memory. JavaFX text
  fields, the JDK, and Tink keep internal copies that Java does not allow CIPHER to erase, so they may remain in memory,
  the page file, or a crash dump until they are overwritten.
- **Logs** contain the type, outcome, and duration of operations, and the type and code location of failures. They
  contain no paths, filenames, exception messages, or passphrases.
- **Settings** contain preferences and the default folders. They do not contain passphrases.
- **Failed sign-in attempts** are stored as a count and the end of the latest lockout. Entered codes are not stored.
- **Activity history** exists only in memory and disappears when the user signs out or CIPHER closes.
- **Network:** CIPHER contains no code that connects to a network. It has no telemetry and no update check.

There is no recovery mechanism, master key, or backdoor. Without the passphrase, the contents are lost.

## Output and Temporary Files

- Encryption writes to `.cipher-<random>.partial` in the destination folder, flushes it to the drive, and then renames
  it. An existing container is replaced only after confirmation, and only once the new one is complete.
- Before the renaming, CIPHER reads the new container back and authenticates all of it, unless this is turned off in the
  settings. It first asks the operating system to discard the copy in memory, so that the drive itself is tested. This
  works on Windows if no other program uses the file at that moment. A drive can still fail later.
- Decryption writes to a folder with a name of the same form in the destination folder. Every segment is authenticated
  before its contents are written there. The folder receives its final name only after the entire container has been
  authenticated, even if only selected items are restored.
- A failed or cancelled operation deletes its temporary files. If another program keeps them in use, CIPHER retries for
  about two seconds, deletes everything else, and then shows what remains and where.
- **After a power failure, a crash, or a forced termination, temporary files can remain without a warning.** The same
  applies if Windows ends CIPHER when you sign out or shut down.
- The decryption script uses a temporary folder of the same form, and the same applies to it.
- A remaining folder can contain decrypted files. Delete leftover `.cipher-*.partial` items manually. CIPHER does not
  remove them automatically, because another running instance may be using them.
- On Windows, restored files inherit the permissions of the destination folder. On macOS and Linux, only the user who
  decrypted them can open the new folder. The same applies to the decryption script.

## Filesystem Safety

- Entry names are validated against the rules of all supported systems, and the resulting path must stay inside the
  staging folder. Duplicate names are rejected, including those that differ only in case.
- The output never replaces a selected file, even if its path leads there through a junction or hard link.
- Symbolic links and junctions are never followed during encryption and cannot be represented in a container.
- Limits on entries, name and path lengths, manifest size, and iterations bound the resources a hostile container can
  consume. The declared size is compared with the actual size and the free space before files are written.

## Reporting a Vulnerability

Use **Report a vulnerability** on the [Security page](https://github.com/amghannam/cipher/security) of the repository,
which keeps the report private. If the button is missing, contact the person who gave you CIPHER privately. Please do
not open a public issue or publish details before a correction is available. Include the version, the steps to reproduce
the problem, and its impact. Never send real passphrases or containers with private contents.

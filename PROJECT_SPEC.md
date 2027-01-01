# Project Specification — CIPHER

## 1. Project Overview

Develop a standalone Java desktop application named **CIPHER**, a personal file encryption and decryption utility.

CIPHER should allow users to encrypt individual files, multiple files, and entire directories into portable,
password-protected containers, which can subsequently be decrypted using the correct passphrase.

The application must be genuinely functional, polished, secure by design, and suitable for everyday personal use.

The visual identity should be heavily inspired by the computer interfaces found in *Deus Ex: Human Revolution* and *Deus
Ex: Mankind Divided*. Imagine a commercially available personal data protection utility installed on Adam Jensen's
apartment computer.

The application should feel like a mature piece of near-future commercial software, not a video game interface, student
project, or generic Java desktop application.

- **Application name:** CIPHER
- **Tagline:** Your data. Your control.
- **Initial release:** 1.0.0

---

## 2. Technology Stack

Use the following technology stack:

- Java 25.
- JavaFX for the graphical user interface.
- FXML for screen layouts where appropriate.
- JavaFX CSS for styling.
- Maven for dependency and build management.
- Java Cryptography Architecture (JCA) and established cryptographic libraries where necessary.
- AES-256-GCM for authenticated encryption.
- PBKDF2-HMAC-SHA256 for password-based key derivation.
- Gson for JSON configuration files.
- JUnit for automated testing.
- SLF4J and Logback for application logging.
- `jpackage` for standalone application distribution.

Select stable, compatible dependency versions.

The application must **not** require:

- A database of any kind.
- Spring or Spring Boot.
- A backend server.
- An internet connection.
- User accounts or registration.
- Cloud services.
- Telemetry or analytics.
- Administrator privileges for ordinary operation.

The application should primarily target Windows 11 while remaining platform-independent wherever reasonably possible.

---

## 3. Core Functionality

### 3.1. Encryption

The application must allow users to:

- Select an individual file.
- Select multiple files simultaneously.
- Select entire directories.
- Drag and drop files and directories into the application.
- View and modify the encryption queue before initiating an operation.
- View filenames, file sizes, item counts, and total input size.
- Specify and confirm an encryption passphrase.
- View a heuristic passphrase strength indicator.
- Toggle passphrase visibility.
- Specify the output container name and destination directory.
- Initiate, monitor, and cancel encryption operations.
- Open the output directory upon successful completion.

All selected files and directories should be packaged into a single encrypted container.

For example, encrypting the following:

```text
Passport.pdf
Bank Statement.pdf
Personal Notes.txt
Documents/
    Insurance.pdf
    Contracts/
        Contract.pdf
```

Should produce a single portable file:

```text
Personal.cph
```

The original files must remain completely untouched. Preserve the original directory hierarchy inside the encrypted
container.

### 3.2. Decryption

The application must allow users to:

- Open an existing `.cph` container.
- Drag and drop encrypted containers into the application.
- Enter the corresponding passphrase.
- Select an extraction destination.
- Authenticate the encrypted contents.
- Extract the original files and directories.
- Monitor decryption progress.
- Cancel an ongoing operation.
- Open the extraction directory upon successful completion.

The application must gracefully handle:

- Incorrect passphrases.
- Corrupted containers.
- Unsupported container versions.
- Incomplete or truncated containers.
- Insufficient disk space.
- Missing files.
- File permission problems.
- Filename conflicts.
- Interrupted operations.

Never present unauthenticated decrypted contents as valid files.

### 3.3. Container Inspection

Provide a dedicated interface for inspecting encrypted containers without necessarily decrypting them.

Display publicly available container information, including:

- Container filename.
- Container size.
- Container format version.
- Encryption algorithm.
- Key derivation algorithm.
- Key derivation parameters.
- Structural validation status.

Without the correct passphrase, the application must not reveal the original filenames, directory structure, document
contents, or other encrypted metadata.

Clearly distinguish between **structural validation** and **authenticated integrity verification**.

Optionally allow the user to provide a passphrase to perform a complete integrity verification without extracting the
contents.

### 3.4. Activity History

Maintain an in-memory, session-based history of encryption, decryption, and verification operations.

Display:

- Operation type.
- Timestamp.
- Number of processed items, where available.
- Total processed data.
- Execution duration.
- Operation status.
- Sanitized error descriptions.

Supported operation statuses should include:

- Pending.
- In progress.
- Completed.
- Failed.
- Cancelled.

Provide filtering and a mechanism to clear the activity history.

Do not persist activity history by default. Never include passphrases, encryption keys, decrypted contents, or sensitive
filenames in persistent application logs.

### 3.5. Settings

Provide a settings screen containing:

- Default encryption output directory.
- Default decryption output directory.
- Interface sound preferences.
- Theme preferences, if additional themes are implemented.
- Confirmation dialog preferences for non-security-critical actions.
- Option to restore default settings.

Persist non-sensitive settings in a local JSON configuration file located in an appropriate application configuration
directory.

Never persist passphrases or encryption keys in configuration files.

---

## 4. Encrypted Container Format

Define a versioned, documented encrypted container format using the `.cph` file extension.

Conceptually, a container should consist of:

```text
CIPHER Container
├── Public Header
│   ├── Magic Bytes
│   ├── Format Version
│   ├── Encryption Algorithm Identifier
│   ├── Key Derivation Algorithm Identifier
│   ├── Key Derivation Parameters
│   ├── Cryptographic Salt
│   └── Required Encryption Metadata
└── Authenticated Encrypted Payload
    ├── File Manifest
    ├── Original Filenames
    ├── Directory Hierarchy
    ├── File Metadata
    └── File Contents
```

*This structure is conceptual rather than a finalized binary specification.*

The container format must:

- Be portable between computers.
- Support explicit format versioning.
- Support authenticated encryption.
- Protect private metadata as well as file contents.
- Detect unauthorized modification, truncation, and corruption through appropriate authentication.
- Support large files without requiring the entire container in memory.
- Reject unsupported or malformed structures safely.
- Authenticate relevant public header fields.
- Enforce reasonable bounds on untrusted metadata and key derivation parameters.
- Allow future format evolution.

Document the exact container format in a dedicated Markdown specification.

Do not invent cryptographic algorithms or casually implement a custom cryptographic protocol. Prefer established and
reviewed cryptographic constructions.

If a streaming authenticated encryption construction is necessary, evaluate established implementations rather than
improvising one. Document the selected approach and its security implications before implementation.

---

## 5. Security Requirements

Security must be treated as a fundamental architectural requirement rather than an optional enhancement.

### 5.1. Cryptography

- Use AES-256-GCM authenticated encryption.
- Use PBKDF2-HMAC-SHA256 for password-based key derivation.
- Select and document appropriate key derivation parameters based on established guidance.
- Generate cryptographic salts and nonces using `SecureRandom`.
- Ensure nonce uniqueness under a given encryption key.
- Never reuse salts or encryption nonces intentionally.
- Never hardcode encryption keys.
- Never implement proprietary encryption algorithms.
- Never silently downgrade cryptographic security.
- Do not expose insecure algorithm choices through the user interface.
- Use authenticated encryption rather than encryption alone.

### 5.2. Sensitive Data Handling

- Never persist user passphrases.
- Never persist derived encryption keys.
- Never record sensitive information in application logs.
- Minimize the lifetime of sensitive information in memory.
- Clear mutable password and key buffers where reasonably possible.
- Avoid unnecessary immutable string representations of passphrases.
- Document limitations imposed by Java and the JavaFX password controls.
- Never transmit user information over a network.

### 5.3. Filesystem Safety

- Never automatically delete original files.
- Never silently overwrite existing files.
- Require explicit confirmation when an overwrite is supported.
- Prevent directory traversal vulnerabilities during extraction.
- Reject unsafe absolute paths and malicious archive entries.
- Define and enforce safe handling of symbolic links and junctions.
- Prevent extraction outside the selected destination directory.
- Clean up incomplete output files following failed or cancelled operations.
- Use appropriately restricted temporary storage when necessary.
- Do not expose unauthenticated plaintext to the final extraction destination.
- Commit completed output using atomic filesystem operations where supported.

Do not claim that deleting temporary files guarantees forensic erasure, particularly on SSDs.

### 5.4. Password Recovery

There must be no password recovery mechanism, master password, backdoor, or alternative means of decrypting a container
without the correct passphrase.

Clearly communicate this limitation to users.

### 5.5. Security Transparency

Do not market the application as independently audited, unbreakable, or suitable for protecting highly sensitive
information unless such claims can be substantiated.

Document security assumptions, limitations, dependencies, and the need for independent security review in `SECURITY.md`.

---

## 6. User Interface

The application should have five primary screens:

1. **Encrypt**
2. **Decrypt**
3. **Inspect**
4. **Activity**
5. **Settings**

Provide consistent navigation between these screens. The main application window should be resizable, with sensible
minimum dimensions and responsive layouts.

### 6.1. Encrypt Screen

This should be the default screen when the application launches.

Include:

- CIPHER branding.
- A prominent drag-and-drop area.
- A file and directory queue.
- Controls for adding and removing items.
- A clear-queue action.
- Total input size and item count.
- Encryption passphrase field.
- Passphrase confirmation field.
- Passphrase strength indicator.
- Output container configuration.
- Encryption standard information.
- Primary encryption action.
- Progress reporting and cancellation controls.

Suggested interface text:

```text
C I P H E R
PERSONAL DATA PROTECTION SYSTEM

ENCRYPT / DECRYPT / INSPECT / ACTIVITY

DROP FILES HERE
Select files or directories to secure.

ENCRYPTION QUEUE / 03 ITEMS

Personal Documents.zip       24.8 MB
Financial Records.pdf         1.4 MB
Private Notes.txt              12 KB

ENCRYPTION STANDARD
AES-256-GCM

OUTPUT FORMAT
CIPHER CONTAINER (.cph)

ENCRYPTION PASSPHRASE
••••••••••••••••

[ INITIATE ENCRYPTION ]

SYSTEM READY / OFFLINE MODE
```

### 6.2. Decrypt Screen

Include:

- Encrypted container selection area.
- Selected container information.
- Passphrase field.
- Extraction destination selector.
- Primary decryption action.
- Progress indicator.
- Cancellation control.
- Success and failure notifications.

### 6.3. Inspect Screen

Present container information in a clean, technical, read-only interface.

Use appropriately styled status indicators to distinguish structural validation, authenticated integrity verification,
unsupported formats, and corrupted containers.

### 6.4. Activity Screen

Use a searchable or filterable table with columns for:

`Timestamp | Operation | Items | Data Size | Duration | Status`

Allow users to inspect additional non-sensitive details about individual operations.

### 6.5. Settings Screen

Group settings into logical categories. Use consistent controls, descriptive labels, and appropriate validation. Keep
this screen simple.

### 6.6. About Dialog

Include:

- Application name.
- Application version.
- Application tagline.
- Brief description.
- Java runtime information.
- Relevant third-party acknowledgments.
- Security and privacy information.

---

## 7. Visual Identity and Design Language

The visual design is a major component of this project. The application should resemble sophisticated personal
cybersecurity software from a believable near-future setting.

Draw inspiration from the restrained black-and-gold aesthetic of *Deus Ex: Human Revolution*, combined with the mature
industrial appearance of *Deus Ex: Mankind Divided*.

Do not directly copy proprietary game assets, logos, fonts, or interface elements.

### 7.1. Color Palette

Use the following initial color palette:

| Purpose              | Color     |
|:---------------------|:----------|
| Primary background   | `#111411` |
| Secondary surface    | `#1C211C` |
| Primary amber accent | `#C5AA73` |
| Bright accent text   | `#D6BB85` |
| Muted text           | `#A99B7F` |
| Border               | `#554B37` |
| Success              | `#92A78A` |
| Error                | `#B86154` |

Adjust individual colors where necessary to ensure appropriate contrast and readability.

### 7.2. Design Characteristics

- Matte charcoal and near-black surfaces.
- Muted amber and gold accents.
- Thin geometric borders.
- Restrained use of uppercase labels.
- Monospaced typography for technical information.
- Clean sans-serif typography for general content.
- Consistent iconography.
- Compact but comfortable information density.
- Clear visual hierarchy.
- Subtle hover and selection effects.
- Smooth, restrained transitions.
- Custom-styled JavaFX controls.
- Consistent spacing and alignment.
- Original geometric application branding.

**Avoid:**

- Excessive neon lighting.
- Bright purple and pink cyberpunk clichés.
- Excessive gradients.
- Excessive rounded corners.
- Decorative animations that interfere with usability.
- Fake hacking sequences.
- Artificial processing delays.
- Unnecessary technical jargon.
- Generic, unstyled JavaFX controls.
- Visual clutter.

The application must prioritize usability over visual theatrics.

### 7.3. Interface Sounds

Optionally provide subtle, original interface sounds for:

- Successful operation completion.
- Operation failure.
- Important notifications.

Sounds must be individually configurable or globally disableable. Avoid intrusive or repetitive sound effects.

### 7.4. Accessibility and UX

- Support keyboard navigation.
- Provide meaningful tooltips.
- Maintain readable contrast.
- Provide clear focus indicators.
- Support standard keyboard shortcuts where appropriate.
- Communicate errors in understandable language.
- Do not rely exclusively on color to communicate status.
- Disable unavailable actions instead of allowing predictable failures.
- Present useful empty states.
- Provide meaningful progress feedback.
- Preserve UI responsiveness during all background operations.

Treat UX design as an engineering responsibility, not an afterthought.

---

## 8. Software Architecture

Follow the Java coding standards available to the agent throughout development. Use a clean, modular architecture with
clearly defined responsibilities.

A suggested initial project structure is:

```text
cipher/
├── pom.xml
├── README.md
├── SECURITY.md
├── .gitignore
├── docs/
│   ├── ARCHITECTURE.md
│   └── CONTAINER_FORMAT.md
└── src/
    ├── main/
    │   ├── java/com/cipher/
    │   │   ├── application/
    │   │   ├── config/
    │   │   ├── container/
    │   │   ├── controller/
    │   │   ├── crypto/
    │   │   ├── exception/
    │   │   ├── model/
    │   │   ├── service/
    │   │   └── util/
    │   └── resources/
    │       ├── fxml/
    │       ├── css/
    │       ├── icons/
    │       └── sounds/
    └── test/
        ├── java/
        └── resources/
```

Treat this structure as a starting point. Introduce or remove packages when justified by actual responsibilities.

### 8.1. Architectural Principles

- Keep the cryptographic engine completely independent of JavaFX.
- Keep container serialization and parsing independent of the UI.
- Keep business logic out of JavaFX controllers.
- Controllers should primarily coordinate UI events and delegate operations.
- Separate filesystem operations from cryptographic concerns where appropriate.
- Prefer composition over inheritance.
- Prefer immutable objects and records where appropriate.
- Prefer enums over string literals for related categories and statuses.
- Avoid unnecessary interfaces, factories, abstractions, and architectural layers.
- Avoid global mutable state.
- Use explicit, meaningful naming.
- Apply separation of concerns and single responsibility.
- Use dependency injection through constructors without introducing a heavyweight dependency injection framework.
- Keep the implementation understandable, maintainable, and testable.

Do not overengineer the application. Complexity must be justified by actual requirements.

---

## 9. Performance and Concurrency

Encryption and decryption operations may involve files several gigabytes in size.

The application must:

- Process files using bounded-memory streaming.
- Avoid loading entire files or containers into memory.
- Account for the memory behavior of the selected cryptographic provider.
- Perform expensive operations outside the JavaFX Application Thread.
- Keep the graphical interface responsive throughout processing.
- Report meaningful progress.
- Support cooperative cancellation.
- Manage background worker lifecycles correctly.
- Release filesystem handles and other resources reliably.
- Prevent conflicting concurrent operations against the same output.
- Handle application shutdown during active operations safely.

Display useful operation statistics where appropriate:

- Processed bytes.
- Total bytes.
- Percentage completed.
- Elapsed time.
- Processing throughput.
- Estimated remaining time, when reliably calculable.

Do not fabricate progress estimates when the total workload is unknown. Prefer correctness, reliability, and security
over premature performance optimization.

---

## 10. Exception Handling and Logging

Introduce meaningful domain-specific exceptions where justified. Examples include:

- `EncryptionException`
- `DecryptionException`
- `ContainerFormatException`
- `UnsupportedContainerVersionException`
- `ContainerAuthenticationException`
- `FileProcessingException`

Use a consistent mechanism for translating application exceptions into user-friendly notifications. Do not expose raw
stack traces to ordinary users.

Use SLF4J and Logback for diagnostic logging. Logging must:

- Be useful for troubleshooting.
- Include appropriate contextual information.
- Avoid excessive verbosity.
- Exclude sensitive information.
- Sanitize untrusted values.
- Use reasonable retention limits.

---

## 11. Testing Requirements

Automated testing is mandatory. The core application must be testable without launching JavaFX.

Follow the Arrange-Act-Assert pattern and keep tests deterministic, concise, and focused.

### 11.1. Unit Tests

Cover at least:

- Key derivation behavior.
- Encryption and decryption round trips.
- Incorrect passphrase handling.
- Authentication failure handling.
- Salt and nonce generation.
- Container header serialization.
- Container header parsing.
- Unsupported format versions.
- Malformed container rejection.
- Filename and path validation.
- Configuration serialization.
- Operation status transitions.
- Progress calculation.
- Cancellation behavior where practical.

### 11.2. Integration Tests

Cover at least:

- Encrypting and decrypting a single file.
- Encrypting and decrypting multiple files.
- Encrypting and decrypting nested directories.
- Preserving directory hierarchy.
- Empty files and directories.
- Unicode filenames.
- Large-file processing with bounded memory.
- Modified encrypted payloads.
- Modified container headers.
- Truncated containers.
- Unsafe archive paths.
- Malicious or excessively large metadata.
- Incorrect passphrases.
- Cancelled operations.
- Existing destination files.
- Temporary file cleanup.
- Compatibility between containers produced by supported format versions.

Verify that decrypted files are byte-for-byte identical to the original files. Use established cryptographic test
vectors where applicable.

Use temporary directories for filesystem tests and ensure they are cleaned up afterward. Add focused UI tests where
justified, without making the entire test suite dependent on a graphical environment.

---

## 12. Optional Enhancements

Implement these only after the core application is stable:

- Compression before encryption, performed safely using established libraries.
- Cryptographically secure random passphrase generation.
- Windows `.cph` file association.
- Opening containers by double-clicking them.
- Windows Explorer context menu integration.
- Additional visual themes.
- Optional interface sound effects.
- Standalone portable distribution.
- Additional keyboard shortcuts.
- Session activity export containing only non-sensitive information.

Do not introduce optional enhancements at the expense of core quality.

---

## 13. Documentation

Maintain accurate, useful documentation throughout development.

### `README.md`

Include:

- Application overview.
- Screenshots when available.
- Feature summary.
- Technology stack.
- Prerequisites.
- Build instructions.
- IntelliJ setup instructions.
- Application launch instructions.
- Testing instructions.
- Packaging instructions.
- Basic user guide.
- Known limitations.

### `SECURITY.md`

Include:

- Threat model.
- Cryptographic design.
- Security assumptions.
- Sensitive data handling.
- Known limitations.
- Temporary file handling.
- Security review status.
- Guidance for responsible vulnerability reporting.

### `ARCHITECTURE.md`

Include:

- Major application components.
- Responsibilities and dependencies.
- Encryption and decryption workflows.
- Threading model.
- Configuration management.
- Architectural decisions and their rationale.

### `CONTAINER_FORMAT.md`

Include:

- Binary format specification.
- Field definitions.
- Encoding rules.
- Format versioning strategy.
- Authentication boundaries.
- Validation requirements.
- Compatibility considerations.

Documentation must describe actual, verified application behavior. Remove outdated documentation, comments, and tests as
the implementation evolves. Use American English throughout the project.

---

## 14. Application Distribution

Provide a standalone Windows distribution using `jpackage`.

The distributed application should:

- Include the required Java runtime.
- Launch without requiring users to install Java separately.
- Have an original application icon.
- Display its version information.
- Store configuration in an appropriate location.
- Operate without administrator privileges for normal use.
- Require no external infrastructure.

Prefer a straightforward installation and removal experience.

---

## 15. Development Roadmap

Develop the application incrementally.

### Phase 1 — Project Foundation

- Initialize the Maven project.
- Configure Java 25 and JavaFX.
- Establish package structure.
- Configure testing and logging.
- Establish the application window and visual design system.

### Phase 2 — Cryptographic Engine

- Establish the threat model.
- Implement secure key derivation.
- Implement authenticated encryption and decryption.
- Establish bounded-memory processing.
- Implement comprehensive cryptographic tests.

### Phase 3 — Container Format

- Define and document the `.cph` specification.
- Implement container writing and reading.
- Implement format versioning and validation.
- Implement integrity verification.
- Add comprehensive container tests.

### Phase 4 — Encryption and Decryption UI

- Implement the primary application screens.
- Implement drag-and-drop functionality.
- Implement file and directory selection.
- Implement passphrase controls.
- Connect the UI to the underlying services.
- Implement background operations, progress reporting, and cancellation.

### Phase 5 — Filesystem and Reliability

- Support nested directories.
- Handle large files.
- Implement extraction safeguards.
- Implement failure recovery and cleanup.
- Address filesystem edge cases.

### Phase 6 — Secondary Screens

- Implement the Inspect screen.
- Implement the Activity screen.
- Implement the Settings screen.
- Implement the About dialog.
- Implement local configuration persistence.

### Phase 7 — UX and Security Refinement

- Review every screen for consistency.
- Improve accessibility and keyboard navigation.
- Refine typography, spacing, and iconography.
- Review error messages.
- Review cryptographic and filesystem safety.
- Expand automated test coverage.
- Remove unnecessary complexity and dead code.

### Phase 8 — Release Preparation

- Complete documentation.
- Verify all automated tests.
- Perform end-to-end testing.
- Build the standalone Windows distribution.
- Verify installation and application startup.
- Document any remaining limitations.

---

## 16. Acceptance Criteria

The initial release is considered complete when:

- The application can encrypt and decrypt individual files, multiple files, and entire directories.
- Encrypted containers can be transferred between computers and successfully decrypted.
- Incorrect passphrases and modified containers are rejected.
- Original files are preserved.
- Large files can be processed without excessive memory consumption.
- The UI remains responsive during processing.
- Operations can be cancelled safely.
- Failed operations do not leave misleading or unsafe output.
- Settings persist without a database.
- The application functions completely offline.
- Automated tests pass.
- Documentation accurately reflects the implementation.
- A standalone Windows distribution can be generated.
- The interface exhibits a cohesive, polished near-future visual identity.

---

## 17. Instructions to the Development Agent

Act as a senior Java software engineer, desktop application architect, security-conscious engineer, and UI/UX designer.

Before writing implementation code:

1. Inspect the existing repository and applicable agent instructions.
2. Review the project requirements and Java coding standards.
3. Establish the proposed architecture.
4. Identify security-sensitive design decisions.
5. Establish a clear implementation plan.

Then proceed with implementation incrementally.

After each development phase:

- Build the project.
- Execute the relevant automated tests.
- Review the implementation for correctness.
- Refactor unnecessarily complicated code.
- Update relevant documentation.
- Resolve defects before proceeding.

Make reasonable engineering decisions independently. Do not repeatedly request approval for routine implementation
details.

If a requirement introduces a significant security risk, architectural conflict, or technical limitation, explain the
issue and adopt a defensible alternative rather than implementing it blindly.

Do not substitute mock functionality for actual functionality. Do not leave placeholder implementations, unnecessary
TODOs, fabricated statistics, or nonfunctional UI controls in the completed application.

Do not introduce dependencies without justification.

The final product should demonstrate excellent software engineering fundamentals, a carefully considered user
experience, and a consistent visual identity.

Above all, remember that CIPHER is intended to be a small, focused desktop utility. It should do one thing exceptionally
well.

Build something that Adam Jensen would plausibly have installed on his personal computer — and that a real person would
genuinely want to use today.
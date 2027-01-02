# CIPHER Container Format, Version 1

This document specifies the `.cph` file format completely enough to write an independent decoder. There are two:

- [`tools/decrypt_cph.py`](../tools/decrypt_cph.py) is a complete one in Python, which satisfies all
  [reader requirements](#reader-requirements). The [README](../README.md#decrypt-without-cipher) explains how to use it.
- The test `ContainerFormatSpecificationTest` uses only the JDK and reads containers written by CIPHER. It is minimal
  and omits most checks.

## Conventions

- All integers are big-endian. `u16` and `u32` are unsigned, `i64` is signed two's complement.
- Offsets and lengths are in bytes.
- `||` denotes concatenation.
- Strings are UTF-8 without a byte order mark or terminator.

## Overall Layout

| Part               | Length   | Protection                  |
|:-------------------|:---------|:----------------------------|
| Header             | 88       | Readable, authenticated     |
| Stream header      | 40       | Readable, authenticated     |
| Encrypted segments | Variable | Encrypted and authenticated |

File names, paths, modification times, and individual sizes exist only inside the encrypted segments.

## Header

| Offset | Length | Type  | Field                    | Value in version 1                          |
|-------:|-------:|:------|:-------------------------|:--------------------------------------------|
|      0 |      8 | bytes | Signature                | `89 43 50 48 0D 0A 1A 0A`                   |
|      8 |      2 | u16   | Format version           | `1`                                         |
|     10 |      2 | u16   | Header length            | `88`                                        |
|     12 |      2 | u16   | Encryption suite         | `1`                                         |
|     14 |      2 | u16   | Key derivation algorithm | `1`                                         |
|     16 |      4 | u32   | Iterations               | 600,000 to 10,000,000, written as 1,000,000 |
|     20 |     32 | bytes | Salt                     | Random for each container                   |
|     52 |     32 | bytes | Key commitment           | See [Key Derivation](#key-derivation)       |
|     84 |      4 | u32   | Checksum                 | CRC-32 of bytes 0 to 83                     |

The signature contains a byte above `7F`, both line ending styles, and a DOS end-of-file character, so transfers that
alter text files are detected immediately.

The checksum only detects accidental damage and gives a clear message before a passphrase is requested. It provides no
security. The header is protected by authentication, as described below.

### Identifiers

| Field                    | Identifier | Meaning                                                                 |
|:-------------------------|-----------:|:------------------------------------------------------------------------|
| Encryption suite         |          1 | AES-256-GCM-HKDF streaming with SHA-256 and segments of 1,048,576 bytes |
| Key derivation algorithm |          1 | PBKDF2-HMAC-SHA256 followed by HKDF-SHA256 expansion                    |

All other identifiers are unassigned and must be rejected.

## Key Derivation

1. Normalize the passphrase to Unicode Normalization Form C and encode it as UTF-8. An unpaired surrogate, which UTF-8
   cannot represent, becomes `?`.
2. `rootKey = PBKDF2-HMAC-SHA256(passphrase, salt, iterations, 32 bytes)`
3. `payloadKey = HKDF-Expand-SHA256(rootKey, "CIPHER v1 payload key", 32 bytes)`
4. `keyCommitment = HKDF-Expand-SHA256(rootKey, "CIPHER v1 key commitment", 32 bytes)`

The labels are ASCII. A reader compares the computed commitment with the header in constant time. A mismatch means
that the passphrase is wrong, or that the salt, iteration count, or commitment was changed together with the checksum.

## Encrypted Payload

The payload uses the
[AES-GCM-HKDF streaming construction of Google Tink](https://developers.google.com/tink/streaming-aead/aes_gcm_hkdf_streaming).
The **associated data is the complete 88-byte header**, so every segment authenticates it.

### Stream Header

| Offset | Length | Field                           |
|-------:|-------:|:--------------------------------|
|      0 |      1 | Stream header length, always 40 |
|      1 |     32 | Random stream salt              |
|     33 |      7 | Random nonce prefix             |

`segmentKey = HKDF-SHA256(input key = payloadKey, salt = stream salt, info = header, 32 bytes)`

This step is the full HKDF, with extraction and expansion.

### Segments

Each segment is encrypted with AES-256-GCM, no additional associated data, and a 16-byte tag at its end:

`nonce = nonce prefix (7) || segment number u32 (4) || last segment flag (1)`

Segment numbers start at 0. The flag is 1 for the last segment and 0 for all others.

| Segment          | Length including tag |                           Plaintext |
|:-----------------|---------------------:|------------------------------------:|
| First of several |            1,048,536 |                           1,048,520 |
| Middle           |            1,048,576 |                           1,048,560 |
| Last             |        The remainder | Up to the plaintext of its position |

The first segment is 40 bytes shorter because the stream header counts toward its 1,048,576 bytes. The numbering and the
last segment flag make reordering, removing, repeating, and truncating segments detectable.

For a payload plaintext of `n` bytes, the number of segments is `s = max(1, ceil((n + 40) / 1,048,560))`, and the
container length is `88 + 40 + n + 16 * s`.

## Payload Plaintext

The decrypted payload is a manifest, immediately followed by the contents of all files in manifest order, without
separators or padding.

### Manifest

|   Length | Type | Field                                |
|---------:|:-----|:-------------------------------------|
|        4 | u32  | Number of entries, at most 1,000,000 |
| Variable |      | Entries                              |

Each entry consists of:

|   Length | Type  | Field                                                        |
|---------:|:------|:-------------------------------------------------------------|
|        1 | u8    | Type: `1` for a file, `2` for a directory                    |
|        8 | i64   | Modification time in milliseconds since 1970-01-01T00:00:00Z |
|        8 | i64   | Size in bytes, never negative and always 0 for a directory   |
|        2 | u16   | Length of the path, at most 8,192                            |
| Variable | UTF-8 | Relative path with `/` between names                         |

### Path Rules

A path consists of one or more names. Every name must satisfy all of these rules on every operating system, so that a
container can be restored anywhere:

- It has at most 255 UTF-16 code units, which is the limit of Windows.
- It is not empty or blank, and does not end with a dot or a space. This excludes `.` and `..`. A name is blank if it
  consists only of whitespace, which does not include the control character `U+0085` and the non-breaking spaces
  `U+00A0`, `U+2007`, and `U+202F`.
- It contains no control characters (`00` to `1F`, `7F`) and none of `/ \ : * ? " < > |`.
- It is not a name reserved by Windows, ignoring case, trailing spaces, and any extension: `CON`, `PRN`, `AUX`, `NUL`,
  `CONIN$`, `CONOUT$`,
  or `COM` and `LPT` followed by a digit or one of `¹ ² ³`.

Consequently, absolute paths, drive letters, alternate data streams, and parent references cannot be expressed.

## Reader Requirements

A reader must perform these checks and must not present any output as restored until all of them have passed:

1. The signature matches. Otherwise, the file is not a container.
2. The version is supported. This is checked before all other fields, because they may differ in later versions.
3. The header length is 88, and the header is complete.
4. The checksum matches.
5. Both identifiers are known, and the iteration count is in the accepted range. The upper limit prevents a manipulated
   file from causing excessive computation.
6. The remaining length is possible for a segmented payload.
7. The key commitment matches.
8. Every segment authenticates, including the last one.
9. The manifest is at most 134,217,728 bytes long, and its entries satisfy all limits and path rules.
10. Every parent directory is listed before its contents. No two paths are equal when case is ignored,
    which means after converting each code point to uppercase and then to lowercase.
11. The length of the manifest plus the sum of all file sizes equals the length of the payload plaintext.
12. The plaintext ends after the last file.

Readers must not trust counts or lengths for allocating memory before the corresponding data has been read.

## Authentication Boundaries

| Question                                             | Answered by   | Passphrase required |
|:-----------------------------------------------------|:--------------|:--------------------|
| Is this a well-formed container?                     | Steps 1 to 6  | No                  |
| Is the passphrase correct?                           | Step 7        | Yes                 |
| Are the header and contents unmodified and complete? | Steps 8 to 12 | Yes                 |

Structural validity never implies authenticity. Anyone can create a file that passes steps 1 to 6.

Authentication proves that the container was created by someone who knows the passphrase. It does not identify that
person, and it cannot reveal that a container was replaced by an older one with the same passphrase.

## Versioning and Compatibility

- The signature, and the position and type of the version field, are the same in every version.
- Any change that a version 1 reader could misinterpret requires a new version number.
- A new algorithm requires a new identifier. Identifiers are never reused.
- Readers reject unknown versions and identifiers instead of guessing.
- CIPHER writes the newest version and is intended to keep reading all earlier ones.
- `src/test/resources/containers/sample-v1.cph` is a permanent reference file. It must never be regenerated. A release
  that cannot read it breaks compatibility. Its passphrase is `compatibility sample`.
- `tools/decrypt_cph.py` reads the same file in its tests, and has to support every version that CIPHER writes.

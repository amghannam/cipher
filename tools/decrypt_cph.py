# /// script
# requires-python = ">=3.10"
# dependencies = ["cryptography>=42"]
# ///
"""Decrypt a CIPHER container (.cph) without CIPHER.

This script is an independent implementation of docs/CONTAINER_FORMAT.md, version 1.
It is for computers on which CIPHER is not available, and consists of this one file,
so it can be stored next to the containers. It can only decrypt.

Requirements: Python 3.10 or later, and the "cryptography" package:

    python -m pip install cryptography

Usage:

    python decrypt_cph.py Documents.cph
    python decrypt_cph.py Documents.cph --destination Restored

The script asks for the passphrase without displaying it. If the standard input is not
a terminal, the first line of it is the passphrase, encoded in UTF-8. There is no
option for the passphrase, because other programs can see the command line.

The contents appear in a new folder named after the container. As in CIPHER, they are
written to a temporary folder (.cipher-<random>.partial) first, which gets its final
name only after the whole container has been authenticated. Existing files are never
overwritten, and a failure leaves nothing behind.

Exit codes: 0 for success, 1 for a failure, 2 for invalid arguments, and 130 if the
user cancels with Ctrl+C.
"""

from __future__ import annotations

import argparse
import contextlib
import getpass
import hashlib
import hmac
import io
import logging
import os
import re
import shutil
import struct
import sys
import time
import unicodedata
import uuid
import zlib
from collections.abc import Callable, Iterator, Sequence
from dataclasses import dataclass
from functools import partial
from pathlib import Path
from typing import BinaryIO

try:
    from cryptography.exceptions import InvalidTag
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
    from cryptography.hazmat.primitives.hashes import SHA256
    from cryptography.hazmat.primitives.kdf.hkdf import HKDF, HKDFExpand
except ModuleNotFoundError as missing:
    raise SystemExit(
        f"A required package is missing ({missing.name}). Install it with:\n"
        "    python -m pip install cryptography"
    ) from missing

_LOGGER = logging.getLogger(__name__)

# Header
_SIGNATURE = b"\x89CPH\r\n\x1a\n"
_VERSION = 1
_VERSION_FIELD = struct.Struct(">H")
_HEADER = struct.Struct(">8sHHHHI32s32sI")
_CHECKSUM_LENGTH = 4
_ENCRYPTION_SUITE = 1
_KEY_DERIVATION_ALGORITHM = 1
_ACCEPTED_ITERATIONS = range(600_000, 10_000_000 + 1)

# Keys
_KEY_LENGTH = 32
_PAYLOAD_KEY_LABEL = b"CIPHER v1 payload key"
_COMMITMENT_LABEL = b"CIPHER v1 key commitment"

# Encrypted payload
_SEGMENT_LENGTH = 1 << 20
_STREAM_HEADER = struct.Struct(">B32s7s")
_TAG_LENGTH = 16

# Manifest
_ENTRY_COUNT = struct.Struct(">I")
_ENTRY = struct.Struct(">BqqH")
_FILE_TYPE = 1
_DIRECTORY_TYPE = 2
_MAXIMUM_ENTRIES = 1_000_000
_MAXIMUM_MANIFEST_LENGTH = 128 << 20
_MAXIMUM_PATH_LENGTH = 8192
_MAXIMUM_NAME_LENGTH = 255
_FORBIDDEN_CHARACTERS = re.compile(r'[\x00-\x1F\x7F/\\:*?"<>|]')
_RESERVED_NAME = re.compile(
    r"(CON|PRN|AUX|NUL|CONIN\$|CONOUT\$|(COM|LPT)[0-9\u00B9\u00B2\u00B3]) *(\..*)?",
    re.ASCII | re.IGNORECASE,
)
# CIPHER does not regard non-breaking spaces and U+0085 as blank, but Python does.
_BLANK_NAME = re.compile(r"[^\S\u0085\u00A0\u2007\u202F]*")

# Output
_FALLBACK_NAME = "Decrypted files"
_MAXIMUM_ATTEMPTS = 20
_RETRY_DELAY_SECONDS = 0.1

_TRUNCATED = (
    "The container is incomplete. Copy or download it again, because the transfer may "
    "have been interrupted."
)
_DAMAGED = "The container was damaged or modified. Use another copy of it."
_UNSUPPORTED = (
    "The container uses {}, which this script does not support. It may have been "
    "created with a newer release of CIPHER."
)


class ContainerError(Exception):
    """A container that cannot be decrypted. The message is meant for the user."""


@dataclass(frozen=True)
class Header:
    """The public parameters of a container.

    They are not trustworthy until a segment of the payload has been authenticated.

    Attributes:
        encoded: The complete header, which every segment authenticates.
        iterations: The number of PBKDF2 iterations.
        salt: The salt for PBKDF2.
        key_commitment: The value that reveals whether a passphrase is correct.
    """

    encoded: bytes
    iterations: int
    salt: bytes
    key_commitment: bytes


@dataclass(frozen=True)
class Entry:
    """A file or directory in a container.

    Attributes:
        path: The validated relative path, with "/" between names.
        is_directory: Whether this is a directory rather than a file.
        size: The length of the contents in bytes, which is 0 for a directory.
        modified_millis: The modification time in milliseconds since the Unix epoch.
    """

    path: str
    is_directory: bool
    size: int
    modified_millis: int


class PayloadReader:
    """Decrypts a payload from start to end, holding one segment in memory.

    Plaintext is returned only after its segment has been authenticated. The payload as
    a whole is authentic once all of its plaintext has been read, because only then has
    the last segment proved that nothing is missing.
    """

    def __init__(
            self, source: BinaryIO, length: int, payload_key: bytes, header: Header
    ) -> None:
        """Read the stream header and derive the segment key.

        Args:
            source: The container, positioned after its header.
            length: The length of the encrypted payload, as checked by read_header().
            payload_key: The key derived from the passphrase.
            header: The header of the container.

        Raises:
            ContainerError: If the stream header is invalid or incomplete.
        """
        header_length, salt, self._nonce_prefix = _STREAM_HEADER.unpack(
            _read_exactly(source, _STREAM_HEADER.size)
        )
        if header_length != _STREAM_HEADER.size:
            raise ContainerError(_DAMAGED)

        segment_key = HKDF(
            algorithm=SHA256(), length=_KEY_LENGTH, salt=salt, info=header.encoded
        ).derive(payload_key)
        self._cipher = AESGCM(segment_key)
        self._source = source
        self._segment_count = -(-length // _SEGMENT_LENGTH)
        self._next_segment = 0
        self._unread_ciphertext = length - _STREAM_HEADER.size
        self._available = memoryview(b"")
        self._remaining = self._unread_ciphertext - self._segment_count * _TAG_LENGTH

    @property
    def remaining(self) -> int:
        """The number of plaintext bytes that have not been read yet."""
        return self._remaining

    def read(self, length: int) -> bytes:
        """Return exactly the given number of plaintext bytes.

        Raises:
            ContainerError: If the payload ends earlier or is not authentic.
        """
        return b"".join(self.chunks(length))

    def chunks(self, length: int) -> Iterator[memoryview]:
        """Yield exactly the given number of plaintext bytes in parts.

        Raises:
            ContainerError: If the payload ends earlier or is not authentic.
        """
        while length > 0:
            if not self._available:
                self._available = memoryview(self._decrypt_next_segment())
            chunk = self._available[:length]
            self._available = self._available[length:]
            self._remaining -= len(chunk)
            length -= len(chunk)
            yield chunk

    def _decrypt_next_segment(self) -> bytes:
        number = self._next_segment
        if number == self._segment_count:
            raise ContainerError(_DAMAGED)

        # The stream header counts toward the length of the first segment.
        capacity = _SEGMENT_LENGTH - (_STREAM_HEADER.size if number == 0 else 0)
        segment = _read_exactly(self._source, min(capacity, self._unread_ciphertext))
        is_last = number == self._segment_count - 1
        nonce = self._nonce_prefix + struct.pack(">I?", number, is_last)
        try:
            plaintext = self._cipher.decrypt(nonce, segment, None)
        except InvalidTag:
            raise ContainerError(_DAMAGED) from None

        self._unread_ciphertext -= len(segment)
        self._next_segment += 1
        return plaintext


def decrypt_container(
        container: Path, destination: Path, ask_passphrase: Callable[[], str]
) -> Path:
    """Restore a container into a new folder that is named after it.

    Args:
        container: The container file.
        destination: The existing folder that will contain the new one.
        ask_passphrase: Supplies the passphrase. It is called only if the file is a
            well-formed container, so that nobody enters one in vain.

    Returns:
        The new folder.

    Raises:
        ContainerError: If the passphrase is wrong, or the container is invalid.
        OSError: If a file cannot be read or written.
    """
    destination = Path(os.path.abspath(destination))
    if not destination.is_dir():
        raise NotADirectoryError(f"The destination is not a folder: {destination}")

    with container.open("rb") as source:
        length = os.fstat(source.fileno()).st_size
        header = read_header(source, length)
        payload_key = derive_payload_key(header, ask_passphrase())
        payload = PayloadReader(source, length - _HEADER.size, payload_key, header)
        entries = read_manifest(payload)

        _LOGGER.info("Decrypting %s bytes ...", f"{payload.remaining:,}")
        name = container.stem if is_safe_name(container.stem) else _FALLBACK_NAME
        return _restore(payload, entries, destination, name)


def read_header(source: BinaryIO, container_length: int) -> Header:
    """Read the header and check the structure of a container without a passphrase.

    Args:
        source: The container, positioned at its start.
        container_length: The length of the whole container in bytes.

    Returns:
        The header, which has not been authenticated yet.

    Raises:
        ContainerError: If the file is not a container of a supported kind.
    """
    encoded = source.read(_HEADER.size)
    if not encoded.startswith(_SIGNATURE):
        raise ContainerError("The file is not a CIPHER container.")

    # The version comes first, because all later fields may differ in other versions.
    _require_supported_version(encoded)
    if len(encoded) < _HEADER.size:
        raise ContainerError(_TRUNCATED)

    (
        _,
        _,
        header_length,
        suite,
        key_derivation,
        iterations,
        salt,
        key_commitment,
        checksum,
    ) = _HEADER.unpack(encoded)
    if (
            header_length != _HEADER.size
            or zlib.crc32(encoded[:-_CHECKSUM_LENGTH]) != checksum
    ):
        raise ContainerError(_DAMAGED)
    if suite != _ENCRYPTION_SUITE or key_derivation != _KEY_DERIVATION_ALGORITHM:
        raise ContainerError(_UNSUPPORTED.format("an unknown algorithm"))
    if iterations not in _ACCEPTED_ITERATIONS:
        raise ContainerError(_UNSUPPORTED.format(f"{iterations:,} iterations"))
    if not _is_possible_payload_length(container_length - _HEADER.size):
        raise ContainerError(_TRUNCATED)

    return Header(encoded, iterations, salt, key_commitment)


def derive_payload_key(header: Header, passphrase: str) -> bytes:
    """Derive the payload key and check the passphrase. This is deliberately slow.

    Args:
        header: The header of the container.
        passphrase: The passphrase as the user entered it.

    Returns:
        The key for the payload.

    Raises:
        ContainerError: If the passphrase does not match the container.
    """
    root_key = hashlib.pbkdf2_hmac(
        "sha256",
        encode_passphrase(passphrase),
        header.salt,
        header.iterations,
        _KEY_LENGTH,
    )
    if not hmac.compare_digest(
            _expand(root_key, _COMMITMENT_LABEL), header.key_commitment
    ):
        raise ContainerError(
            "The passphrase is incorrect. Check the keyboard layout and Caps Lock, "
            "then try again."
        )

    return _expand(root_key, _PAYLOAD_KEY_LABEL)


def encode_passphrase(passphrase: str) -> bytes:
    """Convert a passphrase to the bytes from which CIPHER derives keys.

    The console of Windows supplies characters such as emoji as two surrogates, which
    are combined first. Surrogates without a counterpart become "?", as in Java.
    """
    utf16 = passphrase.encode("utf-16-le", "surrogatepass")
    combined = utf16.decode("utf-16-le", "surrogatepass")
    return unicodedata.normalize("NFC", combined).encode("utf-8", "replace")


def read_manifest(payload: PayloadReader) -> list[Entry]:
    """Read and validate the list of everything in a container.

    A container can be authentic and still hostile, so no value is trusted. Afterwards,
    exactly the contents of the listed files remain in the payload.

    Args:
        payload: The payload, positioned at its start.

    Returns:
        The entries in the order of their contents. Every directory precedes whatever
        is inside it.

    Raises:
        ContainerError: If the manifest violates the format.
    """
    (count,) = _ENTRY_COUNT.unpack(payload.read(_ENTRY_COUNT.size))
    _require(count <= _MAXIMUM_ENTRIES)

    entries: list[Entry] = []
    directory_by_key: dict[str, bool] = {}
    manifest_length = _ENTRY_COUNT.size
    for _ in range(count):
        entry_type, modified_millis, size, path_length = _ENTRY.unpack(
            payload.read(_ENTRY.size)
        )
        manifest_length += _ENTRY.size + path_length
        _require(path_length <= _MAXIMUM_PATH_LENGTH)
        _require(manifest_length <= _MAXIMUM_MANIFEST_LENGTH)
        _require(entry_type in (_FILE_TYPE, _DIRECTORY_TYPE))
        is_directory = entry_type == _DIRECTORY_TYPE
        _require(size == 0 if is_directory else size >= 0)

        path = _decode_path(payload.read(path_length))
        _register_path(path, is_directory, directory_by_key)
        entries.append(Entry(path, is_directory, size, modified_millis))

    _require(sum(entry.size for entry in entries) == payload.remaining)
    return entries


def is_safe_name(name: str) -> bool:
    """Return whether a file or directory name is allowed on every operating system.

    In particular, this excludes everything that could lead out of a directory.
    """
    return (
            not _BLANK_NAME.fullmatch(name)
            and len(name.encode("utf-16-le", "surrogatepass")) // 2 <= _MAXIMUM_NAME_LENGTH
            and not name.endswith((".", " "))
            and not _FORBIDDEN_CHARACTERS.search(name)
            and not _RESERVED_NAME.fullmatch(name)
    )


def case_insensitive_key(path: str) -> str:
    """Return a key that is equal for paths that differ only in case.

    Each character is converted to uppercase and then to lowercase, without the
    conversions that would change the length of the text, such as from "ß" to "SS".
    """
    return "".join(_simple_uppercase(character).lower()[0] for character in path)


def read_passphrase() -> str:
    """Ask for the passphrase, or read it from a redirected standard input.

    Raises:
        ContainerError: If the redirected input is not encoded in UTF-8.
    """
    if sys.stdin.isatty():
        return getpass.getpass("Passphrase: ")

    try:
        # Windows PowerShell can place a byte order mark in front of piped text.
        line = sys.stdin.buffer.readline().decode("utf-8-sig")
    except UnicodeDecodeError:
        raise ContainerError("The passphrase is not encoded in UTF-8.") from None
    return line.rstrip("\r\n")


def main(arguments: Sequence[str] | None = None) -> int:
    """Run the command line interface.

    Args:
        arguments: The command line arguments, or None for those of the process.

    Returns:
        The exit code.
    """
    logging.basicConfig(level=logging.INFO, format="%(message)s")
    if isinstance(sys.stdout, io.TextIOWrapper):
        # Names may contain characters that the console cannot display.
        sys.stdout.reconfigure(errors="backslashreplace")

    options = _parse_arguments(arguments)
    container: Path = options.container
    destination: Path = options.destination or container.absolute().parent
    try:
        restored = decrypt_container(container, destination, read_passphrase)
    except (ContainerError, OSError) as error:
        _LOGGER.error("%s\nNo files were restored.", error)
        return 1
    except KeyboardInterrupt:
        _LOGGER.error("Cancelled. No files were restored.")
        return 130

    print(f"Restored to: {restored}")
    return 0


def _parse_arguments(arguments: Sequence[str] | None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Decrypt a CIPHER container (.cph) without CIPHER.",
        epilog="The script asks for the passphrase, or reads it from the first line of "
               "a redirected standard input.",
    )
    parser.add_argument("container", type=Path, help="the .cph file to decrypt")
    parser.add_argument(
        "-d",
        "--destination",
        type=Path,
        metavar="FOLDER",
        help="an existing folder, in which a new one named after the container is "
             "created (default: the folder of the container)",
    )
    return parser.parse_args(arguments)


def _require_supported_version(encoded: bytes) -> None:
    if len(encoded) < len(_SIGNATURE) + _VERSION_FIELD.size:
        raise ContainerError(_TRUNCATED)
    (version,) = _VERSION_FIELD.unpack_from(encoded, len(_SIGNATURE))
    if version != _VERSION:
        raise ContainerError(_UNSUPPORTED.format(f"format version {version}"))


def _is_possible_payload_length(length: int) -> bool:
    if length < _SEGMENT_LENGTH:
        return length >= _STREAM_HEADER.size + _TAG_LENGTH

    # Only the first segment may be empty, so a later one is longer than its tag.
    last_segment_length = length % _SEGMENT_LENGTH
    return last_segment_length == 0 or last_segment_length > _TAG_LENGTH


def _expand(root_key: bytes, label: bytes) -> bytes:
    return HKDFExpand(algorithm=SHA256(), length=_KEY_LENGTH, info=label).derive(
        root_key
    )


def _read_exactly(source: BinaryIO, length: int) -> bytes:
    data = source.read(length)
    if len(data) < length:
        raise ContainerError(_TRUNCATED)
    return data


def _require(condition: bool) -> None:
    """Reject the container unless a rule of the format is satisfied."""
    if not condition:
        raise ContainerError(_DAMAGED)


def _decode_path(encoded: bytes) -> str:
    try:
        path = encoded.decode("utf-8")
    except UnicodeDecodeError:
        raise ContainerError(_DAMAGED) from None

    _require(all(is_safe_name(name) for name in path.split("/")))
    return path


def _register_path(
        path: str, is_directory: bool, directory_by_key: dict[str, bool]
) -> None:
    """Remember a path, which must be unique and follow its parent directory."""
    key = case_insensitive_key(path)
    parent, separator, _ = key.rpartition("/")
    _require(not separator or directory_by_key.get(parent, False))
    _require(key not in directory_by_key)
    directory_by_key[key] = is_directory


def _simple_uppercase(character: str) -> str:
    # Some characters, such as "ᾳ", have a single uppercase form only as a title.
    for converted in (character.upper(), character.title()):
        if len(converted) == 1:
            return converted
    return character


def _restore(
        payload: PayloadReader, entries: Sequence[Entry], destination: Path, name: str
) -> Path:
    """Write all entries to a temporary folder, and then give it its final name."""
    with _temporary_directory(destination) as root:
        for entry in entries:
            _write_entry(payload, entry, _locate(root, entry))

        # The manifest accounts for every byte of the payload, so the last segment has
        # been authenticated at this point, and with it the whole container.
        # Writing to a directory changes its time, so those are restored at the end.
        for entry in reversed(entries):
            if entry.is_directory:
                _restore_time(_locate(root, entry), entry)

        return _publish(root, destination, name)


def _locate(root: Path, entry: Entry) -> Path:
    return root.joinpath(*entry.path.split("/"))


def _write_entry(payload: PayloadReader, entry: Entry, target: Path) -> None:
    if entry.is_directory:
        target.mkdir()
        return
    with target.open("xb") as output:
        for chunk in payload.chunks(entry.size):
            output.write(chunk)
    _restore_time(target, entry)


@contextlib.contextmanager
def _temporary_directory(destination: Path) -> Iterator[Path]:
    """Create a folder that is deleted at the end, unless it has been renamed."""
    directory = _without_length_limit(destination) / f".cipher-{uuid.uuid4()}.partial"
    # Only the owner has access, except on Windows, where Python would also replace the
    # permissions that the folder inherits from the destination.
    directory.mkdir(mode=0o777 if os.name == "nt" else 0o700)
    try:
        yield directory
    finally:
        if directory.exists():
            _delete(directory, destination / directory.name)


def _without_length_limit(path: Path) -> Path:
    """Return a path that Windows does not limit to 260 characters."""
    text = str(path)
    if os.name != "nt" or text.startswith("\\\\?\\"):
        return path
    if text.startswith("\\\\"):
        return Path("\\\\?\\UNC\\" + text[2:])
    return Path("\\\\?\\" + text)


def _restore_time(path: Path, entry: Entry) -> None:
    nanoseconds = entry.modified_millis * 1_000_000
    # Some drives refuse certain times. The contents are complete nevertheless.
    with contextlib.suppress(OSError, OverflowError, ValueError):
        os.utime(path, ns=(nanoseconds, nanoseconds))


def _publish(directory: Path, destination: Path, name: str) -> Path:
    """Rename a folder to the first available variation of a name."""
    candidate = name
    suffix = 2
    while True:
        target = destination / candidate
        if not os.path.lexists(target):
            with contextlib.suppress(FileExistsError):
                _retry(partial(directory.rename, target))
                return target
        candidate = f"{name} ({suffix})"
        suffix += 1


def _delete(directory: Path, displayed_path: Path) -> None:
    try:
        _retry(partial(shutil.rmtree, directory))
    except OSError:
        shutil.rmtree(directory, ignore_errors=True)
        _LOGGER.warning(
            "Some decrypted files could not be deleted. Delete this folder manually: "
            "%s",
            displayed_path,
        )


def _retry(change: Callable[[], object]) -> None:
    """Repeat a change that virus scanners can prevent for a moment on Windows."""
    for _ in range(_MAXIMUM_ATTEMPTS - 1):
        try:
            change()
        except FileExistsError:
            raise
        except OSError:
            time.sleep(_RETRY_DELAY_SECONDS)
        else:
            return
    change()


if __name__ == "__main__":
    sys.exit(main())

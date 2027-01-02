"""Tests for decrypt_cph.py. Run them with: python -m unittest discover tools."""

from __future__ import annotations

import functools
import hashlib
import os
import struct
import subprocess
import sys
import tempfile
import unittest
import zlib
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.hashes import SHA256
from cryptography.hazmat.primitives.kdf.hkdf import HKDF, HKDFExpand
from pathlib import Path
from unittest import mock

import decrypt_cph

_REPOSITORY = Path(__file__).resolve().parent.parent
_SAMPLE = _REPOSITORY / "src/test/resources/containers/sample-v1.cph"
_SAMPLE_PASSPHRASE = "compatibility sample"

_PASSPHRASE = "correct horse battery staple"
_ITERATIONS = 600_000
_SALT = bytes(range(32))
_SEGMENT = 1 << 20
_FILE = 1
_DIRECTORY = 2


@functools.cache
def _root_key(passphrase: bytes) -> bytes:
    return hashlib.pbkdf2_hmac("sha256", passphrase, _SALT, _ITERATIONS)


def _expand(root_key: bytes, label: bytes) -> bytes:
    return HKDFExpand(SHA256(), 32, label).derive(root_key)


def _header(
        *,
        version: int = 1,
        length: int = 88,
        suite: int = 1,
        key_derivation: int = 1,
        iterations: int = _ITERATIONS,
        passphrase: bytes = _PASSPHRASE.encode(),
) -> bytes:
    commitment = _expand(_root_key(passphrase), b"CIPHER v1 key commitment")
    fields = b"\x89CPH\r\n\x1a\n" + struct.pack(
        ">HHHHI32s32s",
        version,
        length,
        suite,
        key_derivation,
        iterations,
        _SALT,
        commitment,
    )
    return fields + struct.pack(">I", zlib.crc32(fields))


def _container(plaintext: bytes, passphrase: bytes = _PASSPHRASE.encode()) -> bytes:
    """Encrypt a payload, which does not have to be valid."""
    header = _header(passphrase=passphrase)
    salt, prefix = b"s" * 32, b"n" * 7
    payload_key = _expand(_root_key(passphrase), b"CIPHER v1 payload key")
    cipher = AESGCM(HKDF(SHA256(), 32, salt, header).derive(payload_key))

    first_length = _SEGMENT - 40 - 16
    segments = [plaintext[:first_length]]
    segments += [
        plaintext[start: start + _SEGMENT - 16]
        for start in range(first_length, len(plaintext), _SEGMENT - 16)
    ]
    container = header + bytes([40]) + salt + prefix
    for number, segment in enumerate(segments):
        is_last = number == len(segments) - 1
        nonce = prefix + struct.pack(">IB", number, is_last)
        container += cipher.encrypt(nonce, segment, None)
    return container


def _entry(
        path: str | bytes, size: int = 0, kind: int = _FILE, modified_millis: int = 0
) -> bytes:
    encoded = path.encode() if isinstance(path, str) else path
    return struct.pack(">BqqH", kind, modified_millis, size, len(encoded)) + encoded


def _payload(*entries: bytes, contents: bytes = b"") -> bytes:
    return struct.pack(">I", len(entries)) + b"".join(entries) + contents


class DecryptionTestCase(unittest.TestCase):
    """Provides a folder that has to be clean after every failure."""

    def setUp(self) -> None:
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        self.destination = self.folder / "destination"
        self.destination.mkdir()

    def decrypt(
            self, container: bytes, passphrase: str = _PASSPHRASE, name: str = "Backup.cph"
    ) -> Path:
        path = self.folder / name
        path.write_bytes(container)
        return decrypt_cph.decrypt_container(path, self.destination, lambda: passphrase)

    def assert_rejected(
            self, container: bytes, message: str, passphrase: str = _PASSPHRASE
    ) -> None:
        with self.assertRaisesRegex(decrypt_cph.ContainerError, message):
            self.decrypt(container, passphrase)
        self.assertEqual([], list(self.destination.iterdir()))


class RestorationTest(DecryptionTestCase):
    """Covers containers that can be decrypted."""

    def test_restores_container_written_by_cipher(self) -> None:
        restored = self.decrypt(
            _SAMPLE.read_bytes(), _SAMPLE_PASSPHRASE, "sample-v1.cph"
        )

        self.assertEqual(self.destination / "sample-v1", restored)
        self.assertEqual([restored], list(self.destination.iterdir()))
        self.assertEqual(
            [restored / "Documents", restored / "Documents" / "Übersicht.txt"],
            sorted(restored.rglob("*")),
        )
        self.assertEqual(
            b"CIPHER format version 1\n",
            (restored / "Documents" / "Übersicht.txt").read_bytes(),
        )

    def test_restores_files_that_span_segments(self) -> None:
        # The payload lengths surround the ends of the first and the second segment.
        overhead = len(_payload(_entry("a", 0), _entry("b", 0)))
        for segments in (1, 2):
            boundary = segments * (_SEGMENT - 16) - 40
            for length in (boundary - 1, boundary, boundary + 1):
                with self.subTest(length=length):
                    size = length - overhead
                    first, second = os.urandom(size // 2), os.urandom(size - size // 2)
                    entries = _entry("a", len(first)), _entry("b", len(second))
                    payload = _payload(*entries, contents=first + second)
                    self.assertEqual(length, len(payload))

                    restored = self.decrypt(_container(payload))

                    self.assertEqual(first, (restored / "a").read_bytes())
                    self.assertEqual(second, (restored / "b").read_bytes())

    def test_restores_empty_contents(self) -> None:
        restored = self.decrypt(_container(_payload()))
        self.assertEqual([], list(restored.iterdir()))

        entries = _entry("folder", kind=_DIRECTORY), _entry("folder/empty")
        restored = self.decrypt(_container(_payload(*entries)))
        self.assertEqual(b"", (restored / "folder" / "empty").read_bytes())

    def test_restores_modification_times(self) -> None:
        entries = (
            _entry("folder", kind=_DIRECTORY, modified_millis=1_000_000_000_000),
            _entry("folder/file", modified_millis=1_234_567_890_123),
        )
        restored = self.decrypt(_container(_payload(*entries)))

        folder, file = restored / "folder", restored / "folder" / "file"
        self.assertAlmostEqual(1_000_000_000, folder.stat().st_mtime, delta=2)
        self.assertAlmostEqual(1_234_567_890.123, file.stat().st_mtime, delta=2)

    def test_ignores_impossible_modification_times(self) -> None:
        for millis in (-(1 << 63), (1 << 63) - 1):
            with self.subTest(millis=millis):
                entry = _entry("file", 1, modified_millis=millis)
                restored = self.decrypt(_container(_payload(entry, contents=b"x")))
                self.assertEqual(b"x", (restored / "file").read_bytes())

    def test_restores_paths_beyond_the_limit_of_windows(self) -> None:
        names = ["n" * 100] * 4
        folders = ["/".join(names[:depth]) for depth in range(1, 5)]
        entries = [_entry(folder, kind=_DIRECTORY) for folder in folders]
        entries.append(_entry(folders[-1] + "/file", 1))
        # Reading and deleting such a path requires the prefix on Windows, too.
        self.destination = decrypt_cph._without_length_limit(self.destination)

        restored = self.decrypt(_container(_payload(*entries, contents=b"x")))

        self.assertEqual(b"x", restored.joinpath(*names, "file").read_bytes())

    def test_never_overwrites(self) -> None:
        container = _container(_payload(_entry("file", 1), contents=b"x"))
        (self.destination / "Backup").write_bytes(b"existing")

        self.assertEqual(self.destination / "Backup (2)", self.decrypt(container))
        self.assertEqual(self.destination / "Backup (3)", self.decrypt(container))
        self.assertEqual(b"existing", (self.destination / "Backup").read_bytes())

    def test_replaces_unsafe_folder_name(self) -> None:
        restored = self.decrypt(_container(_payload()), name="com1.old.cph")
        self.assertEqual("Decrypted files", restored.name)

    def test_normalizes_passphrase(self) -> None:
        container = _container(_payload(), "\u00dcbung macht den Meister".encode())
        self.decrypt(container, "U\u0308bung macht den Meister")


class RejectionTest(DecryptionTestCase):
    """Covers containers that must not produce any output."""

    def test_rejects_wrong_passphrase(self) -> None:
        container = _container(_payload())
        self.assert_rejected(container, "passphrase is incorrect", "wrong passphrase")

    def test_rejects_invalid_header_before_asking_for_passphrase(self) -> None:
        valid = _container(_payload())
        payload = valid[88:]
        damaged = bytearray(valid)
        damaged[30] ^= 1
        cases = {
            "empty": (b"", "not a CIPHER container"),
            "other file": (b"PK\x03\x04" * 50, "not a CIPHER container"),
            "signature only": (valid[:8], "incomplete"),
            "partial header": (valid[:87], "incomplete"),
            "no payload": (valid[:88], "incomplete"),
            "partial payload": (valid[:143], "incomplete"),
            "checksum": (bytes(damaged), "damaged"),
            "version": (_header(version=2) + payload, "format version 2"),
            "header length": (_header(length=89) + payload, "damaged"),
            "suite": (_header(suite=2) + payload, "unknown algorithm"),
            "algorithm": (_header(key_derivation=2) + payload, "unknown algorithm"),
            "few iterations": (_header(iterations=599_999) + payload, "599,999"),
            "many iterations": (_header(iterations=10_000_001) + payload, "10,000,001"),
        }
        path = self.folder / "Backup.cph"
        for name, (container, message) in cases.items():
            with self.subTest(name):
                path.write_bytes(container)
                ask = mock.Mock()
                with self.assertRaisesRegex(decrypt_cph.ContainerError, message):
                    decrypt_cph.decrypt_container(path, self.destination, ask)
                ask.assert_not_called()

    def test_rejects_modified_payload(self) -> None:
        container = _container(_payload(_entry("file", 1), contents=b"x"))
        # The stream header length, the salt, the nonce prefix, and the ciphertext.
        for offset in (88, 89, 121, 128, len(container) - 1):
            with self.subTest(offset=offset):
                modified = bytearray(container)
                modified[offset] ^= 1
                self.assert_rejected(bytes(modified), "damaged or modified")

    def test_rejects_rearranged_segments(self) -> None:
        size = 3 * _SEGMENT
        container = _container(_payload(_entry("file", size), contents=bytes(size)))
        start = 88 + _SEGMENT
        before, second, third, last = (
            container[:start],
            container[start: start + _SEGMENT],
            container[start + _SEGMENT: start + 2 * _SEGMENT],
            container[start + 2 * _SEGMENT:],
        )
        cases = {
            "swapped": before + third + second + last,
            "removed": before + third + last,
            "repeated": before + second + second + third + last,
            "truncated": before + second + third,
            "truncated within a segment": container[:-1],
            "extended": container + b"x",
        }
        for name, modified in cases.items():
            with self.subTest(name):
                self.assert_rejected(modified, "damaged or modified")

    def test_deletes_output_if_only_the_last_segment_is_damaged(self) -> None:
        size = 2 * _SEGMENT
        container = bytearray(
            _container(_payload(_entry("file", size), contents=bytes(size)))
        )
        container[-1] ^= 1

        with mock.patch.object(
                decrypt_cph, "_delete", wraps=decrypt_cph._delete
        ) as delete:
            self.assert_rejected(bytes(container), "damaged or modified")
        delete.assert_called_once()

    def test_rejects_hostile_manifest(self) -> None:
        folder = _entry("a", kind=_DIRECTORY)
        cases = {
            "no manifest": b"",
            "partial count": b"\0\0",
            "missing entry": struct.pack(">I", 1),
            "too many entries": struct.pack(">I", 1_000_001) + bytes(100),
            "unknown type": _payload(_entry("a", kind=3)),
            "negative size": _payload(_entry("a", -1)),
            "directory with size": _payload(_entry("a", 1, _DIRECTORY), contents=b"x"),
            "missing contents": _payload(_entry("a", 2), contents=b"x"),
            "extra contents": _payload(_entry("a", 1), contents=b"xy"),
            "huge size": _payload(_entry("a", (1 << 63) - 1), contents=b"x"),
            "long path": _payload(_entry("/".join(["n" * 200] * 41), kind=_DIRECTORY)),
            "invalid UTF-8": _payload(_entry(b"\xff")),
            "duplicate": _payload(_entry("a"), _entry("a")),
            "duplicate except for case": _payload(_entry("\u00e4"), _entry("\u00c4")),
            "missing parent": _payload(_entry("a/b")),
            "parent after child": _payload(_entry("a/b"), folder),
            "file as parent": _payload(_entry("a"), _entry("a/b")),
            "parent reference": _payload(folder, _entry("a/../../b")),
            "absolute path": _payload(_entry("/b")),
            "trailing separator": _payload(folder, _entry("a/")),
        }
        for name, payload in cases.items():
            with self.subTest(name):
                self.assert_rejected(_container(payload), "damaged or modified")

    def test_rejects_missing_destination(self) -> None:
        self.destination = self.folder / "missing"
        with self.assertRaises(NotADirectoryError):
            self.decrypt(_container(_payload()))


class RuleTest(unittest.TestCase):
    """Covers the rules for names and passphrases."""

    def test_unsafe_names(self) -> None:
        for name in (
                *("", " ", "\u3000", ".", "..", "a.", "a ", "n" * 256, "\U0001f600" * 128),
                *("a/b", "a\\b", "C:", "a*", "a?", 'a"', "a<", "a>", "a|", "a\0", "a\x7f"),
                *("CON", "nul", "Aux.txt", "COM1", "lpt\u00b9.a.b", "CONIN$", "PRN .txt"),
        ):
            with self.subTest(name=name):
                self.assertFalse(decrypt_cph.is_safe_name(name))

    def test_safe_names(self) -> None:
        for name in (
                *("a", ".profile", "a.b", " a", "n" * 255, "\U0001f600" * 127, "\u00a0"),
                *("CONSOLE", "COM", "COM10", "a.CON", "\u00dcbersicht.txt", "..a"),
        ):
            with self.subTest(name=name):
                self.assertTrue(decrypt_cph.is_safe_name(name))

    def test_case_insensitive_key(self) -> None:
        for first, second in (
                ("a/B", "A/b"),
                ("\u00e4", "\u00c4"),
                ("\u1fb3", "\u1fbc"),
        ):
            with self.subTest(first=first):
                self.assertEqual(
                    decrypt_cph.case_insensitive_key(first),
                    decrypt_cph.case_insensitive_key(second),
                )
        self.assertNotEqual(
            decrypt_cph.case_insensitive_key("\u00df"),
            decrypt_cph.case_insensitive_key("ss"),
        )

    def test_passphrase_encoding(self) -> None:
        for passphrase, expected in (
                ("\U0001f600", b"\xf0\x9f\x98\x80"),
                ("\ud83d\ude00", b"\xf0\x9f\x98\x80"),
                ("a\ud83d", b"a?"),
                ("e\u0301", b"\xc3\xa9"),
        ):
            with self.subTest(expected=expected):
                self.assertEqual(expected, decrypt_cph.encode_passphrase(passphrase))


class CommandLineTest(DecryptionTestCase):
    """Runs the script the way a user does."""

    def run_script(
            self, standard_input: bytes, *arguments: object
    ) -> subprocess.CompletedProcess[bytes]:
        return subprocess.run(
            [sys.executable, decrypt_cph.__file__, *map(str, arguments)],
            input=standard_input,
            capture_output=True,
            check=False,
        )

    def test_success(self) -> None:
        container = self.folder / "sample.cph"
        container.write_bytes(_SAMPLE.read_bytes())
        for line in (
                b"compatibility sample\n",
                b"\xef\xbb\xbfcompatibility sample\r\n",
        ):
            with self.subTest(line=line):
                result = self.run_script(line, container)
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertIn(b"Restored to: ", result.stdout)
        # Without the option, the output is placed next to the container.
        self.assertTrue((self.folder / "sample (2)" / "Documents").is_dir())

    def test_destination(self) -> None:
        result = self.run_script(
            _SAMPLE_PASSPHRASE.encode(), _SAMPLE, "--destination", self.destination
        )
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertTrue((self.destination / "sample-v1").is_dir())

    def test_failures(self) -> None:
        missing = self.folder / "missing.cph"
        for line, container, message in (
                (b"wrong\n", _SAMPLE, b"passphrase is incorrect"),
                (b"\xff\n", _SAMPLE, b"not encoded in UTF-8"),
                (b"", missing, b"missing.cph"),
        ):
            with self.subTest(message=message):
                result = self.run_script(line, container, "-d", self.destination)
                self.assertEqual(1, result.returncode)
                self.assertIn(message, result.stderr)
                self.assertNotIn(b"Traceback", result.stderr)
                self.assertEqual([], list(self.destination.iterdir()))

    def test_invalid_arguments(self) -> None:
        self.assertEqual(2, self.run_script(b"").returncode)

    def test_cancellation(self) -> None:
        arguments = [str(_SAMPLE), "--destination", str(self.destination)]
        with (
            mock.patch.object(
                decrypt_cph, "read_passphrase", return_value=_SAMPLE_PASSPHRASE
            ),
            mock.patch.object(decrypt_cph, "_publish", side_effect=KeyboardInterrupt),
            mock.patch("logging.basicConfig"),
            self.assertLogs(decrypt_cph.__name__),
        ):
            self.assertEqual(130, decrypt_cph.main(arguments))
        self.assertEqual([], list(self.destination.iterdir()))


if __name__ == "__main__":
    unittest.main()

/**
 * Passphrases and their rules, key derivation, and streaming authenticated encryption.
 *
 * <p>This package combines established primitives and defines none of its own: PBKDF2-HMAC-SHA256 and HKDF-SHA256 come
 * from the Java runtime, and the AES-256-GCM streaming construction comes from Google Tink. It knows nothing about the
 * container layout, the filesystem, or the user interface.
 */
package com.cipher.crypto;

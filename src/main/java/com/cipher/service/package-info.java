/**
 * The use cases of CIPHER: encrypting selections, decrypting containers, inspecting containers, and listing and
 * creating folders.
 *
 * <p>This package owns all access to the contents of user files. It translates filesystem failures into domain
 * exceptions, never modifies source files, and makes output visible under its final name only after the whole operation
 * has succeeded. It does not depend on JavaFX.
 */
package com.cipher.service;

package com.cipher.service;

/**
 * A filename divided into its stem and extension. A name such as {@code .profile} has no extension.
 *
 * @param stem      the name without the extension
 * @param extension the extension including its dot, or an empty string
 */
record FilenameParts(String stem, String extension) {

    /**
     * Divides a filename.
     *
     * @param filename the filename
     * @return the parts
     */
    static FilenameParts of(String filename) {
        int extensionStart = filename.lastIndexOf('.');
        int stemEnd = extensionStart > 0 ? extensionStart : filename.length();
        return new FilenameParts(filename.substring(0, stemEnd), filename.substring(stemEnd));
    }
}

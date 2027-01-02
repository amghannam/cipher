package com.cipher.service;

import java.nio.file.Path;
import java.time.Instant;

/**
 * What a listing tells about a file or folder on a drive.
 *
 * @param path     the absolute path
 * @param folder   whether the path leads to a folder
 * @param hidden   whether the operating system hides the file or folder by default
 * @param size     the number of bytes of a file, or zero for a folder
 * @param modified the time of the last change
 */
public record FileDetails(Path path, boolean folder, boolean hidden, long size, Instant modified) {
}

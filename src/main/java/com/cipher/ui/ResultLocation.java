package com.cipher.ui;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Where the user finds the result of an operation.
 *
 * @param folder the folder that contains the result
 * @param item   the file or folder to highlight there, or an empty value if the whole folder is the result
 */
public record ResultLocation(Path folder, Optional<Path> item) {
}

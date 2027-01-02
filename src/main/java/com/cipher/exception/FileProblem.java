package com.cipher.exception;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.NoSuchFileException;

/**
 * Filesystem reasons for an operation to fail.
 */
public enum FileProblem {

    /**
     * A file or folder does not exist.
     */
    NOT_FOUND("A file or folder could not be found."),

    /**
     * The operating system refused access.
     */
    ACCESS_DENIED("Access to a file or folder was denied."),

    /**
     * The output already exists and replacing it was not approved.
     */
    ALREADY_EXISTS("The output already exists."),

    /**
     * The destination volume does not have enough free space.
     */
    INSUFFICIENT_SPACE("There is not enough free disk space at the destination."),

    /**
     * A file is larger than the filesystem of the destination allows.
     */
    TOO_LARGE_FOR_DRIVE("The destination drive uses FAT32, which cannot store files of 4 GB or more."),

    /**
     * A new container could not be read back intact.
     */
    VERIFICATION_FAILED("The new container was not stored correctly, so it was discarded."),

    /**
     * The container changed after items in it were selected.
     */
    SELECTION_OUTDATED("The container no longer holds all selected items."),

    /**
     * A source file changed while it was being read.
     */
    CHANGED_DURING_READ("A file changed while it was being encrypted."),

    /**
     * A name cannot be stored safely in a portable container.
     */
    UNSUPPORTED_NAME("A file or folder has a name that cannot be stored safely in a container."),

    /**
     * Two entries would occupy the same path on a case-insensitive filesystem.
     */
    DUPLICATE_NAME("Two items have names that differ only by letter case."),

    /**
     * The selection contains more entries or metadata than a container allows.
     */
    TOO_MANY_ENTRIES("The selection contains too many files for a single container."),

    /**
     * The output container would replace one of the files being encrypted.
     */
    OUTPUT_IS_SOURCE("The output container would replace one of the selected files."),

    /**
     * A selected item is a link or another special file.
     */
    UNSUPPORTED_FILE_TYPE("Links and special files cannot be encrypted."),

    /**
     * The root of a drive or network share was selected, which has no name to store.
     */
    WHOLE_DRIVE("An entire drive cannot be encrypted at once."),

    /**
     * The folder with the result of an earlier operation is gone.
     */
    FOLDER_MISSING("This folder no longer exists."),

    /**
     * The file manager of the operating system could not open a folder.
     */
    FOLDER_NOT_OPENED("The folder could not be opened."),

    /**
     * Reading or writing failed for another reason.
     */
    INPUT_OUTPUT_FAILURE("A file could not be read or written. It may be in use by another program.");

    private final String description;

    FileProblem(String description) {
        this.description = description;
    }

    /**
     * Determines the problem that best describes an I/O failure.
     *
     * @param failure the failure reported by the filesystem
     * @return the matching problem, or {@link #INPUT_OUTPUT_FAILURE} if no specific problem applies
     */
    public static FileProblem classify(IOException failure) {
        return switch (failure) {
            case NoSuchFileException _ -> NOT_FOUND;
            case AccessDeniedException _ -> ACCESS_DENIED;
            case FileAlreadyExistsException _ -> ALREADY_EXISTS;
            default -> INPUT_OUTPUT_FAILURE;
        };
    }

    /**
     * Returns a sentence that describes the problem to the user.
     *
     * @return the description, which contains no sensitive values
     */
    public String description() {
        return description;
    }
}

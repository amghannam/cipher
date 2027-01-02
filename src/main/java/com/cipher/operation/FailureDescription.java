package com.cipher.operation;

import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerAuthenticationException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.exception.IncorrectPassphraseException;
import java.util.Optional;

/**
 * An explanation of a failure in language that helps the user decide what to do next.
 *
 * @param summary      what happened, free of filenames and other sensitive values
 * @param advice       what the user can do about it
 * @param affectedPath the affected file, for display only, or {@code null} if the failure concerns no specific file
 */
public record FailureDescription(String summary, String advice, String affectedPath) {

    private static final String UNEXPECTED_SUMMARY = "CIPHER encountered an unexpected problem.";
    private static final String DAMAGE_ADVICE = "Use another copy of the container if you have one.";
    private static final String UNEXPECTED_ADVICE = "Try again. If the problem persists, consult the application log.";

    /**
     * Describes a failure.
     *
     * @param failure the failure that stopped an operation
     * @return the description
     */
    public static FailureDescription of(Throwable failure) {
        return switch (failure) {
            case FileProcessingException e ->
                    new FailureDescription(e.getMessage(), adviceFor(e.problem()), e.path().toString());
            case CipherException e -> new FailureDescription(e.getMessage(), adviceFor(e), null);
            case OutOfMemoryError _ -> new FailureDescription(
                    "There is not enough memory to complete the operation.",
                    "Close other programs or process fewer files at once.",
                    null);
            default -> new FailureDescription(UNEXPECTED_SUMMARY, UNEXPECTED_ADVICE, null);
        };
    }

    /**
     * Returns the affected file, for display only.
     *
     * @return the path, or an empty result if the failure concerns no specific file
     */
    public Optional<String> path() {
        return Optional.ofNullable(affectedPath);
    }

    private static String adviceFor(CipherException failure) {
        return switch (failure) {
            case IncorrectPassphraseException _ ->
                    "Check the keyboard layout and Caps Lock, then try again. A lost passphrase cannot be recovered.";
            case ContainerAuthenticationException _ -> "No files were restored. " + DAMAGE_ADVICE;
            case ContainerFormatException e -> adviceFor(e);
            default -> UNEXPECTED_ADVICE;
        };
    }

    private static String adviceFor(ContainerFormatException failure) {
        return switch (failure.problem()) {
            case NOT_A_CONTAINER -> "Select a file that was created with CIPHER.";
            case UNSUPPORTED_VERSION, UNSUPPORTED_ALGORITHM ->
                    "The container may have been created with a newer release of CIPHER.";
            case TRUNCATED -> "Copy or download the container again. The transfer may have been interrupted.";
            case MALFORMED -> DAMAGE_ADVICE;
        };
    }

    private static String adviceFor(FileProblem problem) {
        return switch (problem) {
            case NOT_FOUND -> "Check that the item still exists and that its drive is connected.";
            case ACCESS_DENIED -> "Check your permissions, or select another location.";
            case ALREADY_EXISTS -> "Choose a different name.";
            case INSUFFICIENT_SPACE -> "Free up disk space, or select another drive.";
            case TOO_LARGE_FOR_DRIVE -> "Select another drive, or divide the files among several containers.";
            case VERIFICATION_FAILED -> "Your original files are unchanged. Use another drive, as this one may fail.";
            case SELECTION_OUTDATED -> "Select the items again.";
            case CHANGED_DURING_READ -> "Close programs that use the file, then try again.";
            case UNSUPPORTED_NAME, DUPLICATE_NAME -> "Rename the item, then try again.";
            case TOO_MANY_ENTRIES -> "Divide the files among several containers.";
            case OUTPUT_IS_SOURCE -> "Choose a different container name or destination.";
            case UNSUPPORTED_FILE_TYPE -> "Select the original file or folder instead.";
            case WHOLE_DRIVE -> "Select the files and folders on the drive instead.";
            case FOLDER_MISSING -> "It may have been moved, renamed, or deleted, or its drive may be disconnected. "
                    + "If you still need restored files, decrypt their container again.";
            case FOLDER_NOT_OPENED -> "Open it in your file manager instead.";
            case INPUT_OUTPUT_FAILURE -> "Close programs that use the file and check the drive, then try again.";
        };
    }
}

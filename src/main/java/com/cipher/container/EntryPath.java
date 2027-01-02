package com.cipher.container;

import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The validated relative path of a container entry.
 *
 * <p>An instance can only be created from names that are safe on every supported platform, so resolving it can never
 * leave the directory it is resolved against. Parent references, absolute paths, drive letters, alternate data stream
 * syntax, control characters, and names reserved by Windows are all rejected, on every operating system.
 *
 * @param names the file and directory names from the root to the entry
 */
public record EntryPath(List<String> names) {

    /**
     * The longest accepted path in UTF-8 bytes.
     */
    static final int MAXIMUM_LENGTH_BYTES = 8192;

    /**
     * The longest accepted name in UTF-16 code units, which is the limit of Windows.
     */
    public static final int MAXIMUM_NAME_LENGTH = 255;

    private static final char SEPARATOR = '/';
    private static final Pattern FORBIDDEN_CHARACTERS = Pattern.compile("[\\x00-\\x1F\\x7F/\\\\:*?\"<>|]");
    private static final Pattern RESERVED_NAME = Pattern.compile(
            "(CON|PRN|AUX|NUL|CONIN\\$|CONOUT\\$|(COM|LPT)[0-9\u00B9\u00B2\u00B3]) *(\\..*)?",
            Pattern.CASE_INSENSITIVE);

    /**
     * Creates a path from individual names.
     *
     * @throws IllegalArgumentException if there are no names, a name is unsafe, or the path is too long
     */
    public EntryPath {
        names = List.copyOf(names);

        if (names.isEmpty() || !names.stream().allMatch(EntryPath::isSafeName)) {
            throw new IllegalArgumentException("The path contains an unsafe name");
        }

        if (encode(names).length > MAXIMUM_LENGTH_BYTES) {
            throw new IllegalArgumentException("The path is too long");
        }
    }

    /**
     * Creates a path from its textual form.
     *
     * @param text the names separated by forward slashes
     * @return the path
     * @throws IllegalArgumentException if the path is unsafe
     */
    public static EntryPath parse(String text) {
        return new EntryPath(List.of(text.split(String.valueOf(SEPARATOR), -1)));
    }

    /**
     * Returns whether a single file or directory name can be stored in a container.
     *
     * @param name the name
     * @return {@code true} if the name is safe on every supported platform
     */
    public static boolean isSafeName(String name) {
        return !name.isBlank()
                && name.length() <= MAXIMUM_NAME_LENGTH
                && !name.endsWith(".")
                && !name.endsWith(" ")
                && !FORBIDDEN_CHARACTERS.matcher(name).find()
                && !RESERVED_NAME.matcher(name).matches()
                && isEncodable(name);
    }

    /**
     * Returns the path of an entry inside the directory that this path denotes.
     *
     * @param name the name of the nested entry
     * @return the nested path
     * @throws IllegalArgumentException if the resulting path is unsafe
     */
    public EntryPath child(String name) {
        return parse(toString() + SEPARATOR + name);
    }

    /**
     * Returns the path of the directory that contains this entry.
     *
     * @return the parent, or an empty result for a top-level entry
     */
    public Optional<EntryPath> parent() {
        return names.size() == 1
                ? Optional.empty()
                : Optional.of(new EntryPath(names.subList(0, names.size() - 1)));
    }

    /**
     * Converts this path to a filesystem path below a directory.
     *
     * @param directory the directory to resolve against
     * @return the resulting path, which is always inside the directory
     * @throws IllegalArgumentException if the platform interprets the names in a way that leaves the directory
     */
    public Path resolveAgainst(Path directory) {
        var base = directory.toAbsolutePath().normalize();
        Path resolved = base;
        for (String name : names) {
            resolved = resolved.resolve(name);
        }

        boolean contained = resolved.normalize().equals(resolved) && resolved.startsWith(base);
        if (!contained || resolved.getNameCount() != base.getNameCount() + names.size()) {
            throw new IllegalArgumentException("The path leaves its base directory");
        }

        return resolved;
    }

    /**
     * Returns the names separated by forward slashes, as stored in a manifest.
     */
    @Override
    public String toString() {
        return join(names);
    }

    /**
     * Returns this path as stored in a manifest.
     *
     * @return the encoded names and separators
     */
    byte[] encoded() {
        return encode(names);
    }

    /**
     * Returns a key that is equal for paths that a case-insensitive filesystem treats as the same.
     *
     * <p>Characters are folded individually, as Windows does, rather than by language rules that change text length.
     *
     * @return the case-folded path
     */
    String caseInsensitiveKey() {
        return toString().codePoints()
                .map(character -> Character.toLowerCase(Character.toUpperCase(character)))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    private static byte[] encode(List<String> names) {
        return join(names).getBytes(StandardCharsets.UTF_8);
    }

    private static String join(List<String> names) {
        return String.join(String.valueOf(SEPARATOR), names);
    }

    private static boolean isEncodable(String name) {
        try {
            return StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(name)).hasRemaining();
        } catch (CharacterCodingException _) {
            return false;
        }
    }
}

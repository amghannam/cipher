package com.cipher.config;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A small file that holds one value as JSON.
 */
final class JsonFile {

    private static final Logger LOGGER = LoggerFactory.getLogger(JsonFile.class);

    private final Path path;
    private final Gson gson;

    /**
     * Creates a file without accessing it.
     *
     * @param path the location
     * @param gson the converter, which determines the layout of the file
     */
    JsonFile(Path path, Gson gson) {
        this.path = path;
        this.gson = gson;
    }

    /**
     * Returns the location.
     *
     * @return the path
     */
    Path path() {
        return path;
    }

    /**
     * Reads the value. A damaged file counts as a missing one.
     *
     * @param <T>  the type of the value
     * @param type the type of the value
     * @return the value, or an empty result if the file is missing, empty, or unreadable
     */
    <T> Optional<T> read(Class<T> type) {
        try {
            return Optional.ofNullable(gson.fromJson(Files.readString(path), type));
        } catch (NoSuchFileException _) {
            LOGGER.debug("The file {} does not exist yet", path.getFileName());
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("The file {} could not be read ({})", path.getFileName(), e.getClass().getSimpleName());
        }

        return Optional.empty();
    }

    /**
     * Replaces the value. The previous file stays intact if writing fails.
     *
     * @param value the new value
     * @throws IOException if the file cannot be written
     */
    void write(Object value) throws IOException {
        FileReplacement.write(path, gson.toJson(value));
    }
}

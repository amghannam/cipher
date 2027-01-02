package com.cipher.service;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Makes Windows forget the contents of a file that it keeps in memory.
 *
 * <p>A file that was just written would otherwise be read from memory, which hides errors of the drive. Windows
 * discards its copy when a program opens the file without caching and no other program uses it. Java has an option for
 * this as well, but on Windows it leaves the file open, so that it can no longer be replaced.
 */
final class FileCache {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileCache.class);
    private static final Optional<WindowsFunctions> WINDOWS = WindowsFunctions.find();

    private FileCache() {
        // Prevents instantiation because the operating system owns the cache.
    }

    /**
     * Discards the cached contents of a file. Where that is not possible, the file can still be read, but possibly from
     * memory.
     *
     * @param file the absolute path of the file, which must be closed
     * @return {@code true} if the system accepted the request
     */
    static boolean discard(Path file) {
        boolean accepted = WINDOWS.isPresent() && WINDOWS.get().openWithoutCache(file);
        if (!accepted) {
            LOGGER.debug("A file may be read from memory");
        }

        return accepted;
    }

    /**
     * The functions of Windows that open and close files.
     *
     * @param createFile  opens a file and returns its handle
     * @param closeHandle closes a handle
     */
    private record WindowsFunctions(MethodHandle createFile, MethodHandle closeHandle) {

        private static final String LIBRARY = "kernel32";
        private static final String LONG_PATH_PREFIX = "\\\\?\\";
        private static final String NETWORK_PREFIX = "\\\\";
        private static final int GENERIC_READ = 0x80000000;
        private static final int SHARE_READ_WRITE_DELETE = 7;
        private static final int OPEN_EXISTING = 3;
        private static final int NO_BUFFERING = 0x20000000;
        private static final long INVALID_HANDLE = -1;

        /**
         * Finds the functions, which exist only on Windows.
         */
        @SuppressWarnings("restricted") // The build and the packages permit native access.
        static Optional<WindowsFunctions> find() {
            try {
                var library = SymbolLookup.libraryLookup(LIBRARY, Arena.global());
                var linker = Linker.nativeLinker();
                var createFile = FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS);
                var closeHandle = FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG);
                return Optional.of(new WindowsFunctions(
                        linker.downcallHandle(library.findOrThrow("CreateFileW"), createFile),
                        linker.downcallHandle(library.findOrThrow("CloseHandle"), closeHandle)));
            } catch (IllegalArgumentException | IllegalCallerException _) {
                return Optional.empty(); // This is another system, or Java does not permit native access.
            }
        }

        boolean openWithoutCache(Path file) {
            var path = file.toString().startsWith(NETWORK_PREFIX) ? file.toString() : LONG_PATH_PREFIX + file;
            try (var arena = Arena.ofConfined()) {
                long handle = (long) createFile.invokeExact(
                        arena.allocateFrom(path, StandardCharsets.UTF_16LE), GENERIC_READ, SHARE_READ_WRITE_DELETE,
                        MemorySegment.NULL, OPEN_EXISTING, NO_BUFFERING, MemorySegment.NULL);
                return handle != INVALID_HANDLE && (int) closeHandle.invokeExact(handle) != 0;
            } catch (Throwable e) {
                throw new IllegalStateException("A function of Windows could not be called", e);
            }
        }
    }
}

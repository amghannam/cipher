package com.cipher.config;

import com.cipher.service.PathText;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * The per-user locations for application files. None of them requires administrator privileges.
 *
 * @param configuration the directory for settings
 * @param logs          the directory for diagnostic logs
 */
public record ApplicationDirectories(Path configuration, Path logs) {

    private static final String WINDOWS_AND_MAC_NAME = "CIPHER";
    private static final String LINUX_NAME = "cipher";

    /**
     * Determines the locations for the current user and operating system.
     *
     * @return the directories, which may not exist yet
     */
    public static ApplicationDirectories forCurrentUser() {
        return resolve(System.getProperty("os.name"), Path.of(System.getProperty("user.home")), System::getenv);
    }

    /**
     * Determines the locations for an operating system by following its conventions.
     *
     * @param operatingSystem the name of the operating system, as reported by the Java runtime
     * @param home            the home directory of the user
     * @param environment     the lookup for environment variables, which returns {@code null} for undefined variables
     * @return the directories
     */
    static ApplicationDirectories resolve(String operatingSystem, Path home, UnaryOperator<String> environment) {
        var name = operatingSystem.toLowerCase(Locale.ROOT);

        if (name.startsWith("windows")) {
            Path roaming = directory(environment.apply("APPDATA"), home.resolve("AppData/Roaming"));
            Path local = directory(environment.apply("LOCALAPPDATA"), home.resolve("AppData/Local"));
            return inside(roaming, local, WINDOWS_AND_MAC_NAME);
        }

        if (name.startsWith("mac")) {
            return new ApplicationDirectories(
                    home.resolve("Library/Application Support").resolve(WINDOWS_AND_MAC_NAME),
                    home.resolve("Library/Logs").resolve(WINDOWS_AND_MAC_NAME));
        }

        Path configuration = directory(environment.apply("XDG_CONFIG_HOME"), home.resolve(".config"));
        Path state = directory(environment.apply("XDG_STATE_HOME"), home.resolve(".local/state"));
        return inside(configuration, state, LINUX_NAME);
    }

    private static ApplicationDirectories inside(Path configurationRoot, Path stateRoot, String name) {
        return new ApplicationDirectories(configurationRoot.resolve(name), stateRoot.resolve(name).resolve("logs"));
    }

    /**
     * Ignores values that are not full paths. The files would otherwise depend on where CIPHER was started.
     */
    private static Path directory(String configured, Path fallback) {
        return Optional.ofNullable(configured).flatMap(PathText::fullPath).orElse(fallback);
    }
}

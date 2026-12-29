package org.mbari.vars.annotation.util;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Starts another copy of this app, for restarting it. Only works in the packaged app: jpackage's
 * launcher tells the JVM where the launcher is. There's no such thing when running from Gradle or an IDE.
 */
public class AppRelauncher {

    private static final String APP_PATH_PROPERTY = "jpackage.app-path";

    private AppRelauncher() {
    }

    public static boolean isSupported() {
        return command().isPresent();
    }

    /**
     * Starts another copy of the app. The caller is responsible for exiting this one.
     *
     * @throws IOException If the app can't be restarted
     */
    public static void relaunch() throws IOException {
        var command = command().orElseThrow(() -> new IOException("Not running from a packaged app"));
        var process = new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        try {
            // Starting the process can work even if starting the app doesn't. Those failures are quick.
            if (process.waitFor(1, TimeUnit.SECONDS) && process.exitValue() != 0) {
                throw new IOException(command + " failed with exit code " + process.exitValue());
            }
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Optional<List<String>> command() {
        return command(System.getProperty(APP_PATH_PROPERTY), System.getProperty("os.name"));
    }

    static Optional<List<String>> command(String launcher, String osName) {
        if (launcher == null || launcher.isBlank()) {
            return Optional.empty();
        }
        if (osName.toLowerCase(Locale.ROOT).startsWith("mac")) {
            // Open the bundle like Finder does, so macOS doesn't treat the new app as part of this one.
            // -n is needed because this one is still running.
            for (var path = Path.of(launcher); path != null; path = path.getParent()) {
                if (path.toString().endsWith(".app")) {
                    return Optional.of(List.of("/usr/bin/open", "-n", path.toString()));
                }
            }
        }
        return Optional.of(List.of(launcher));
    }
}

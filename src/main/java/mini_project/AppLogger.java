package mini_project;

import java.io.IOException;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Thin wrapper around java.util.logging so the app has one real,
 * persistent log file (app.log) instead of only ad-hoc System.err
 * prints that disappear when the console closes. User-facing messages
 * still go through System.out/err in BillingDAO (the console app and
 * the GUI's console panel both depend on that), but every exception is
 * also captured here for later debugging.
 */
public final class AppLogger {

    private static final Logger LOGGER = Logger.getLogger("mini_project");

    static {
        try {
            FileHandler handler = new FileHandler("app.log", 1_000_000, 3, true);
            handler.setFormatter(new SimpleFormatter());
            LOGGER.addHandler(handler);
        } catch (IOException e) {
            // If we can't even open the log file, don't crash the app over it --
            // just fall back to whatever console handlers are already registered.
            System.err.println("AppLogger: could not open app.log, logging to console only.");
        }
    }

    private AppLogger() {}

    public static void error(String message, Throwable t) {
        LOGGER.log(Level.SEVERE, message, t);
    }

    public static void warn(String message) {
        LOGGER.log(Level.WARNING, message);
    }

    public static void info(String message) {
        LOGGER.log(Level.INFO, message);
    }
}

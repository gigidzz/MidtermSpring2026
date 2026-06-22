import java.io.IOException;
import java.io.InputStream;
import java.util.logging.LogManager;
import java.util.logging.Logger;

/**
 * Central logging setup. Loads logging.properties from the classpath so log
 * level/handlers can be tuned without touching game code, and exposes a
 * single named logger for game events.
 */
final class GameLog {
    private static final Logger LOGGER = Logger.getLogger("uno");

    static {
        try (InputStream config = GameLog.class.getResourceAsStream("/logging.properties")) {
            if (config != null) {
                LogManager.getLogManager().readConfiguration(config);
            }
        } catch (IOException e) {
            LOGGER.warning("Could not load logging.properties, using defaults: " + e.getMessage());
        }
    }

    private GameLog() {
    }

    static Logger get() {
        return LOGGER;
    }
}

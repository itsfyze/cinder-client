package dev.cinder.fabric;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Central support logger. Every Cinder runtime line uses the single "Cinder" tag so
 * one log filter captures all of it; sub-topics are bracketed in the message
 * ([topic]) so they stay grep-able. Level rules: info for ordinary state, warn for
 * recovered failures, error for failures that lost user-visible work or state.
 */
public final class CinderLog {
    private static final Logger LOGGER = LoggerFactory.getLogger("Cinder");

    private CinderLog() {}

    private static String topic(String topic, String message) {
        return topic == null || topic.isBlank() ? message : "[" + topic + "] " + message;
    }

    public static void info(String topic, String message, Object... arguments) {
        LOGGER.info(topic(topic, message), arguments);
    }

    public static void warn(String topic, String message, Object... arguments) {
        LOGGER.warn(topic(topic, message), arguments);
    }

    public static void warn(String topic, String message, Throwable failure) {
        LOGGER.warn(topic(topic, message), failure);
    }

    public static void error(String topic, String message, Throwable failure) {
        LOGGER.error(topic(topic, message), failure);
    }

    /** Convenience for classes that prefer a live logger instance. */
    public static Logger logger() { return LOGGER; }
}

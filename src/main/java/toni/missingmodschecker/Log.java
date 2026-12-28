package toni.missingmodschecker;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/** Goes to the game's log, or to plain output when the window runs in its own process, which has no log4j. */
public final class Log {
    interface Sink {
        void write(boolean warning, String text, Throwable error);
    }

    static volatile Sink sink = (warning, text, error) -> {
        System.out.println("[" + LocalTime.now().truncatedTo(ChronoUnit.SECONDS) + "] [" + Thread.currentThread().getName()
            + (warning ? "/WARN" : "/INFO") + "] (Missing Mods Checker) " + text);
        if (error != null) error.printStackTrace(System.out);
    };

    private Log() {}

    public static void info(String text) {
        sink.write(false, text, null);
    }

    public static void warn(String text, Throwable error) {
        sink.write(true, text, error);
    }
}

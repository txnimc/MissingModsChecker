package toni.missingmodschecker.ui;

import javax.swing.Timer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** One timer for all animations. It stops when nothing moves, and while the player is in another window. */
final class Motion {
    interface Step {
        /** Moves on by some seconds and returns whether there is more to do. A very long time must lead to the end state. */
        boolean advance(double seconds);
    }

    private static final double FOREVER = 1000;
    private static final Set<Step> STEPS = new LinkedHashSet<>();
    private static final Timer TIMER = new Timer(16, e -> tick());
    private static boolean active;
    private static long last;

    private Motion() {}

    static void run(Step step) {
        if (!active) {
            step.advance(FOREVER);
        } else if (STEPS.add(step) && !TIMER.isRunning()) {
            last = System.nanoTime();
            TIMER.start();
        }
    }

    static boolean isActive() {
        return active;
    }

    static boolean isRunning(Step step) {
        return STEPS.contains(step);
    }

    static void setActive(boolean value) {
        active = value;
        if (active) return;
        TIMER.stop();
        List<Step> open = List.copyOf(STEPS);
        STEPS.clear();
        open.forEach(step -> step.advance(FOREVER));
    }

    private static void tick() {
        long now = System.nanoTime();
        double seconds = Math.min(.05, (now - last) / 1e9);
        last = now;
        for (Step step : List.copyOf(STEPS)) if (!step.advance(seconds)) STEPS.remove(step);
        if (STEPS.isEmpty()) TIMER.stop();
    }

    static double towards(double value, double target, double amount) {
        return value < target ? Math.min(target, value + amount) : Math.max(target, value - amount);
    }
}

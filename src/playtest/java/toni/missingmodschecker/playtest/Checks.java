package toni.missingmodschecker.playtest;

import ol1v3.comparator.api.CheckSet;
import toni.missingmodschecker.platform.Platform;

/** This mod's playtest checks (dev/playtest/README.md). Only part of dev runs, never in the release jar. */
public final class Checks implements CheckSet {
    @Override
    public void register() {
        ol1v3.comparator.api.Checks.register("folders", () -> ol1v3.comparator.api.Checks.result(
            Platform.modsDir().startsWith(Platform.gameDir()) && Platform.configDir().startsWith(Platform.gameDir()),
            Platform.loader() + " " + Platform.modsDir() + " " + Platform.configDir()));
    }
}

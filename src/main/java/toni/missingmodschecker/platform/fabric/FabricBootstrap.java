package toni.missingmodschecker.platform.fabric;

//? fabric {
import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import toni.missingmodschecker.MissingModsChecker;

/**
 * Fabric creates language adapters before it runs any mod's code. On a 1.16.5 dedicated server Gson is part of the game's
 * jar, which Fabric doesn't open until just before the preLaunch entrypoints: there the check waits for that one.
 */
public final class FabricBootstrap implements LanguageAdapter, PreLaunchEntrypoint {
    static {
        if (gsonReady()) MissingModsChecker.launch();
    }

    private static boolean gsonReady() {
        try {
            Class.forName("com.google.gson.Gson", false, FabricBootstrap.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError notYet) {
            return false;
        }
    }

    /** Does nothing when the check has already run. */
    @Override
    public void onPreLaunch() {
        MissingModsChecker.launch();
    }

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type) {
        throw new UnsupportedOperationException();
    }
}
//?}

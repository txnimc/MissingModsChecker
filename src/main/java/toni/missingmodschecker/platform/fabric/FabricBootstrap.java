package toni.missingmodschecker.platform.fabric;

//? fabric {
import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.ModContainer;
import toni.missingmodschecker.MissingModsChecker;

/** Fabric creates language adapters before it runs any mod's code. */
public final class FabricBootstrap implements LanguageAdapter {
    static {
        MissingModsChecker.launch();
    }

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type) {
        throw new UnsupportedOperationException();
    }
}
//?}

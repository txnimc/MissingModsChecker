package toni.missingmodschecker.platform.neoforge;

//? neoforge && >=26.1 {
/*import net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper;
import toni.missingmodschecker.MissingModsChecker;

/^* Runs right before NeoForge opens its loading window. A server never opens one, see {@link DiscoveryBootstrap}. ^/
public final class EarlyWindowBootstrap implements GraphicsBootstrapper {
    @Override
    public String name() {
        return "missing_mods_checker";
    }

    @Override
    public void bootstrap(String[] arguments) {
        MissingModsChecker.launch();
    }
}
*///?}

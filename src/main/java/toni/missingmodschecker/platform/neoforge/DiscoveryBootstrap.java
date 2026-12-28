package toni.missingmodschecker.platform.neoforge;

//? neoforge && >=26.1 {
/*import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import toni.missingmodschecker.MissingModsChecker;

/^* Created when NeoForge starts to look for mods. Does nothing if {@link EarlyWindowBootstrap} already ran. ^/
public final class DiscoveryBootstrap implements IModFileCandidateLocator {
    public DiscoveryBootstrap() {
        MissingModsChecker.launch();
    }

    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
    }
}
*///?}

package toni.missingmodschecker.platform.forge;

//? forge {
/*import net.minecraftforge.fml.common.Mod;
import toni.missingmodschecker.MissingModsChecker;

/^* Forge wants a class for every mod it lists. It only lists this one in dev runs, see {@link ModLauncherBootstrap}. ^/
@Mod(MissingModsChecker.ID)
public final class ForgeEntry {
    public ForgeEntry() {
        // the same as displayTest = "IGNORE_ALL_VERSION" in mods.toml, which only the last builds of these versions read
        //? if >=1.17 {
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.fml.IExtensionPoint.DisplayTest.class,
            () -> new net.minecraftforge.fml.IExtensionPoint.DisplayTest(() -> net.minecraftforge.network.NetworkConstants.IGNORESERVERONLY, (version, network) -> true));
        //?} else {
        /^net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.fml.ExtensionPoint.DISPLAYTEST,
            () -> org.apache.commons.lang3.tuple.Pair.of(() -> net.minecraftforge.fml.network.FMLNetworkConstants.IGNORESERVERONLY, (version, network) -> true));
        ^///?}
        MissingModsChecker.launch();
    }
}
*///?}

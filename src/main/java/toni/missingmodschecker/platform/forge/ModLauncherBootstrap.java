package toni.missingmodschecker.platform.forge;

//? forge {
/*import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLPaths;
import toni.missingmodschecker.MissingModsChecker;

/^* Set up before the loader looks for mods, so a missing one can't fail the start first. ^/
public final class ModLauncherBootstrap implements ITransformationService {
    @Override
    public String name() {
        return "missing_mods_checker";
    }

    @Override
    public void initialize(IEnvironment environment) {
        FMLPaths.setup(environment); // Forge itself may have its turn after us, and doesn't know the game folder until then
        MissingModsChecker.launch();
    }

    //? if <1.17 {
    /^@Override
    public void beginScanning(IEnvironment environment) {
    }
    ^///?}

    @Override
    public void onLoad(IEnvironment environment, Set<String> otherServices) {
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public List transformers() {
        return List.<ITransformer>of();
    }
}
*///?}

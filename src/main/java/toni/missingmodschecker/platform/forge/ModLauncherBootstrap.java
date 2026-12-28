package toni.missingmodschecker.platform.forge;

//? forge || (neoforge && <26.1) {
/*import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import java.util.List;
import java.util.Set;
import toni.missingmodschecker.MissingModsChecker;

/^* Forge, and NeoForge before 26.1: created before the loader looks for mods, so a missing one can't fail the start first. ^/
public final class ModLauncherBootstrap implements ITransformationService {
    public ModLauncherBootstrap() {
        MissingModsChecker.launch();
    }

    @Override
    public String name() {
        return "missing_mods_checker";
    }

    @Override
    public void initialize(IEnvironment environment) {
    }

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

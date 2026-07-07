package toni.missingmodschecker;

#if FORGELIKE

import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.IncompatibleEnvironmentException;
import lombok.SneakyThrows;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;

public class NeoBootstrap implements ITransformationService {
    @SneakyThrows
    public NeoBootstrap() {
        try {
            MissingModsChecker.launch();
        } catch (Exception e) {
            MissingModsChecker.LOGGER.error("Error thrown while opening! Exiting", e);
        }
    }

    @Override
    public @NotNull String name() {
        return "missing_mods_checker";
    }

    @Override
    public void initialize(IEnvironment iEnvironment) {

    }

    @Override
    public void onLoad(IEnvironment iEnvironment, Set<String> set) throws IncompatibleEnvironmentException {

    }

    #if NEO
    @Override
    public @NotNull List<? extends ITransformer<?>> transformers() {
        return List.of();
    }
    #else
    @Override
    public @NotNull List<ITransformer> transformers() {
        return List.of();
    }
    #endif
}
#endif
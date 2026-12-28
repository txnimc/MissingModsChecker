package toni.missingmodschecker;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.SneakyThrows;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;



#if FORGE
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
#endif


#if NEO
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLPaths;
#endif


#if FORGELIKE
@Mod("missingmodschecker")
#endif
public class MissingModsChecker
{
    public static final String MODNAME = "Missing Mods Checker";
    public static final String ID = "missingmodschecker";
    public static final Logger LOGGER = LogManager.getLogger(MODNAME);
    private static final Gson GSON = new Gson();
    private static List<RequiredMod> requiredMods;


    public MissingModsChecker(#if NEO IEventBus modEventBus, ModContainer modContainer #endif) { }

    @SneakyThrows
    public static void launch() throws IOException {

        try {
            requiredMods = loadRequiredMods();

            var missingMods = getMissingMods();
            if (missingMods.isEmpty()) {
                LOGGER.info("All mods found!");
                return;
            }

            // open() builds the window, starts the download watcher, and blocks
            // until the user closes the window (or quits via the button).
            MissingModsWindow.open(missingMods);
        } catch (Exception e) {
            LOGGER.error("Error thrown while opening! Exiting", e);
            Thread.sleep(10000);
            System.exit(1);
        }
        LOGGER.info("missingmodsExiting");

        Runtime.getRuntime().halt(0);
    }

    public static List<RequiredMod> loadRequiredMods() throws IOException {
        #if FORGE
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("missing_mods_checker.json");
        #elif NEO
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("missing_mods_checker.json");
        #else
        Path configPath = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("missing_mods_checker.json");
        #endif

        if (!Files.exists(configPath)) {
            return List.of();
        }

        String json = Files.readString(configPath);
        Type type = new TypeToken<List<RequiredMod>>() {}.getType();
        List<RequiredMod> mods = GSON.fromJson(json, type);
        return mods != null ? mods : List.of();
    }

    /**
     * Checks each required mod against its own destination folder, rather than
     * scanning a fixed set of folders (mods/resourcepacks/shaderpacks/datapacks).
     */
    public static List<RequiredMod> getMissingMods() throws IOException {
        if (requiredMods == null || requiredMods.isEmpty()) {
            return List.of();
        }

        List<RequiredMod> missing = new ArrayList<>();
        for (RequiredMod mod : requiredMods) {
            Path destFolder = resolveDestination(mod.destination);
            if (!isModPresent(mod, destFolder)) {
                missing.add(mod);
            }
        }

        return missing;
    }

    private static boolean isModPresent(RequiredMod mod, Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return false;
        }
        try (Stream<Path> stream = Files.list(folder)) {
            return stream
                .map(p -> p.getFileName().toString())
                .anyMatch(mod::matches);
        }
    }

    /**
     * Resolves a RequiredMod's "destination" string (e.g. "mods", "resourcepacks",
     * "shaderpacks", "datapacks") into an actual folder path.
     */
    public static Path resolveDestination(String destination) {
        if (destination == null || destination.isBlank() || destination.equalsIgnoreCase("mods")) {
            return getModsFolder();
        }
        return getFolder(destination);
    }

    public static Path getModsFolder() {
        #if FORGE
        return FMLPaths.MODSDIR.get();
        #elif NEO
        return FMLPaths.MODSDIR.get();
        #else
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("mods");
        #endif
    }

    public static Path getFolder(String folder) {
        #if FORGELIKE
        return FMLPaths.GAMEDIR.get().resolve(folder);
        #else
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve(folder);
        #endif
    }

    public static final class RequiredMod {
        public String displayName;
        public String pattern;
        public String url;
        public String destination;
        private transient Pattern compiledPattern;
        private transient boolean patternCompileFailed;

        public Pattern getPattern() {
            if (compiledPattern == null && !patternCompileFailed) {
                try {
                    compiledPattern = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
                } catch (java.util.regex.PatternSyntaxException e) {
                    patternCompileFailed = true;
                    LOGGER.warn("Pattern for '{}' is not valid regex, will only match literal filenames: {}",
                        displayName, e.getMessage());
                }
            }
            return compiledPattern;
        }

        public boolean matches(String fileName) {
            if (fileName.equalsIgnoreCase(pattern)) {
                return true;
            }
            Pattern p = getPattern();
            return p != null && p.matcher(fileName).matches();
        }
    }
}
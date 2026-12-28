package toni.missingmodschecker;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import toni.missingmodschecker.platform.Platform;
import toni.missingmodschecker.ui.Entry;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Every loader's bootstrap class calls {@link #launch}, long before the game or any other mod starts. */
public final class MissingModsChecker {
    public static final String MODNAME = "Missing Mods Checker";
    public static final String ID = "missingmodschecker";
    public static final Logger LOGGER = LogManager.getLogger(MODNAME);
    private static final Gson GSON = new Gson();
    private static List<RequiredMod> requiredMods;

    private static boolean launched;

    private MissingModsChecker() {}

    /** Only comes back when nothing is missing. */
    public static synchronized void launch() {
        if (launched) return;
        launched = true;

        int exitCode = 0;
        Log.sink = (warning, text, error) -> LOGGER.log(warning ? Level.WARN : Level.INFO, text, error);
        LOGGER.info("{} loaded on {}", MODNAME, Platform.loader());
        try {
            requiredMods = loadRequiredMods();

            var missingMods = getMissingMods();
            if (missingMods.isEmpty()) {
                LOGGER.info("All mods found!");
                return;
            }

            var entries = missingMods.stream().map(mod -> new Entry(mod, resolveDestination(mod.destination))).toList();
            if (Platform.isServer()) { // nobody would see a window or a web page there
                LOGGER.error("{}\nPut the files there and start the server again.", MissingFiles.describe(entries));
                System.exit(1);
            }
            if (!MissingFiles.show(entries, getModsFolder(), getFolder(""))) exitCode = 1;
        } catch (Exception e) {
            LOGGER.error("Error thrown while opening! Exiting", e);
            try {
                Thread.sleep(10000);
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
            }
            System.exit(1);
        }
        LOGGER.info("missingmodsExiting");

        Runtime.getRuntime().halt(exitCode);
    }

    public static List<RequiredMod> loadRequiredMods() throws IOException {
        Path configPath = Platform.configDir().resolve("missing_mods_checker.json");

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
        return Platform.modsDir();
    }

    public static Path getFolder(String folder) {
        return Platform.gameDir().resolve(folder);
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
                    // Not LOGGER: the window's own process has no log4j.
                    Log.warn("Pattern for '" + displayName + "' is not valid regex, will only match literal filenames: " + e.getMessage(), null);
                }
            }
            return compiledPattern;
        }

        public boolean matches(String fileName) {
            if (pattern == null) {
                return false;
            }
            if (fileName.equalsIgnoreCase(pattern)) {
                return true;
            }
            Pattern p = getPattern();
            return p != null && p.matcher(fileName).matches();
        }
    }
}

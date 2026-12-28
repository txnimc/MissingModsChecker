package toni.missingmodschecker.platform;

import java.nio.file.Path;
//? fabric {
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
//?}
//? forge {
/*import net.minecraftforge.fml.loading.FMLPaths;
*///?}
//? neoforge {
/*import net.neoforged.fml.loading.FMLPaths;
*///?}
//? forge || (neoforge && <26.1) {
/*import java.nio.file.Files;
import java.util.Locale;
import java.util.regex.Pattern;
*///?}
//? neoforge && >=26.1 {
/*import net.neoforged.fml.loading.FMLLoader;
*///?}

/** What the mod needs from the loader. It is asked very early, when no mod is loaded yet. */
public final class Platform {
    private Platform() {
    }

    public static String loader() {
        //? fabric {
        return "fabric";
        //?} else if neoforge {
        /*return "neoforge";
        *///?} else {
        /*return "forge";
        *///?}
    }

    public static Path gameDir() {
        //? fabric {
        return FabricLoader.getInstance().getGameDir();
        //?} else {
        /*return FMLPaths.GAMEDIR.get();
        *///?}
    }

    public static Path configDir() {
        //? fabric {
        return FabricLoader.getInstance().getConfigDir();
        //?} else {
        /*return FMLPaths.CONFIGDIR.get();
        *///?}
    }

    public static Path modsDir() {
        //? fabric {
        return gameDir().resolve("mods");
        //?} else {
        /*return FMLPaths.MODSDIR.get();
        *///?}
    }

    public static boolean isServer() {
        //? fabric {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER;
        //?}
        //? neoforge && >=26.1 {
        /*return FMLLoader.getCurrent().getDist().isDedicatedServer();
        *///?}
        //? forge || (neoforge && <26.1) {
        /*// FML doesn't know its side yet when this runs, but the start command names it, as in "--launchTarget forgeserver".
        var target = Pattern.compile("--launchTarget[ =](\\S+)").matcher(System.getProperty("sun.java.command", ""));
        if (target.find()) return target.group(1).toLowerCase(Locale.ROOT).contains("server");
        // Started through a wrapper jar: only server installs have this folder.
        return Files.isDirectory(Path.of(System.getProperty("libraryDirectory", "libraries"), "net", "minecraft", "server"));
        *///?}
    }
}

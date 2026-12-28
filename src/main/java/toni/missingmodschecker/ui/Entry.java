package toni.missingmodschecker.ui;

import toni.missingmodschecker.MissingModsChecker.RequiredMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

/** One missing file and how far along it is. Only {@link Model} changes it, on the event thread. */
public final class Entry {
    /** In the order the progress bar shows them, so finished files always fill it from the left. */
    enum State { INSTALLED, DOWNLOADING, BROWSER, FAILED, WAITING }

    enum Kind {
        MOD("Mod", "mod", "mods", Icon.CUBE),
        RESOURCE_PACK("Resource pack", "resource pack", "resource packs", Icon.IMAGE),
        SHADER_PACK("Shader pack", "shader pack", "shader packs", Icon.SUN),
        DATA_PACK("Data pack", "data pack", "data packs", Icon.LAYERS),
        OTHER("File", "other file", "other files", Icon.FILE);

        final String label, one, many;
        final Icon icon;

        Kind(String label, String one, String many, Icon icon) {
            this.label = label;
            this.one = one;
            this.many = many;
            this.icon = icon;
        }

        private static Kind of(String destination) {
            String folder = destination == null ? "" : destination.toLowerCase(Locale.ROOT);
            if (folder.contains("resourcepack")) return RESOURCE_PACK;
            if (folder.contains("shaderpack")) return SHADER_PACK;
            if (folder.contains("datapack")) return DATA_PACK;
            return folder.isBlank() || folder.startsWith("mods") ? MOD : OTHER;
        }
    }

    public final RequiredMod mod;
    public final Path folder;
    public final String name, link;
    final Kind kind;

    volatile State state = State.WAITING;
    /** From 0 to 1, or -1 when the size is unknown. */
    double progress;
    /** The progress as drawn, which glides after the real one. */
    double shown;

    public Entry(RequiredMod mod, Path folder) {
        this.mod = mod;
        this.folder = folder;
        this.kind = Kind.of(mod.destination);
        this.link = Objects.requireNonNullElse(mod.url, "").strip();
        String name = Objects.requireNonNullElse(mod.displayName, "").replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        this.name = name.isEmpty() ? Objects.requireNonNullElse(mod.pattern, "Unnamed file") : name;
    }

    public boolean matches(String fileName) {
        return mod.matches(fileName);
    }

    public String kindLabel() {
        return kind.label;
    }

    public boolean isInPlace() {
        if (!Files.isDirectory(folder)) return false;
        try (Stream<Path> files = Files.list(folder)) {
            return files.anyMatch(file -> matches(file.getFileName().toString()));
        } catch (IOException e) {
            return false;
        }
    }
}

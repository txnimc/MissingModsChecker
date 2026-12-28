// This mod's own build logic, applied to every target after its build.<toolchain>.gradle.kts. The other build files
// belong to the template and are replaced by a template sync (dev/template.json).

val t = extra["target"] as ModTarget

// Each loader starts the mod through its own early service, and stops on a service file it can't use.
val services = when {
    t.loader == "neoforge" && t.matches(">=26.1") -> listOf("net.neoforged")
    t.loader != "fabric" -> listOf("cpw.mods")
    else -> emptyList()
}
tasks.named<ProcessResources>("processResources") {
    exclude { it.path.startsWith("META-INF/services/") && services.none { name -> it.name.startsWith(name) } }
}
tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE.md"))
    manifest.attributes.remove("MixinConfigs") // the mod has no mixins
}

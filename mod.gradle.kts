// This mod's own build logic, applied to every target after its build.<toolchain>.gradle.kts. The other build files
// belong to the template and are replaced by a template sync (dev/template.json).

val t = extra["target"] as ModTarget

// Only Forge can use the service file.
tasks.named<ProcessResources>("processResources") {
    if (t.loader == "fabric") exclude("META-INF/services/**")
}
tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE.md"))
    manifest.attributes.remove("MixinConfigs") // the mod has no mixins
}

plugins {
	id("toni.blahaj")
}

blahaj {
	config {	}
	setup {
		deps.modImplementation(modrinth("txnilib", "${mod.loader}-${mod.mcVersion}-1.0.24")) { exclude("org.jetbrains.kotlin") }
		build.mod.depends.putIfAbsent("txnilib", "*")
		markRequiredAll("txnilib")

		forgeConfig()
		conditionalMixin()
	}
}

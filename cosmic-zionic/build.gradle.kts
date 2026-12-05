val neoforgeVersion: String = providers.gradleProperty("neoforge_version").get()

base {
    archivesName.set("cosmiczionic")
}

dependencies {
    api(project(":zionic-fx"))
    api(project(":zionic-core"))

    implementation("com.geckolib:geckolib-neoforge-26.1.2:${providers.gradleProperty("geckolib_version").get()}")
    // Optional integration.
    compileOnly("mezz.jei:jei-26.1.2-neoforge:${providers.gradleProperty("jei_version").get()}")
}

neoForge {
    version = neoforgeVersion

    accessTransformers.from(file("src/main/resources/META-INF/accesstransformer.cfg"))

    mods {
        create("cosmiczionic") {
            sourceSet(sourceSets.main.get())
        }
    }
}

tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(props)
    }
}

sourceSets.main.get().resources.srcDir("src/generated/resources")

neoForge {
    runs {
        create("client") {
            client(); gameDirectory.set(file("run-client"))
            // Dev-only GL validation rejects Iris shader substitutions (Missing sampler Sampler1); -PglValidation restores it.
            if (!providers.gradleProperty("glValidation").isPresent) systemProperty("neoforge.disableGlValidation", "true")
        }
        create("data") {
            serverData()
            gameDirectory.set(file("run-data"))
            programArguments.addAll("--mod", "cosmiczionic", "--all", "--output", file("src/generated/resources").absolutePath, "--existing", file("src/main/resources").absolutePath)
        }
    }
    mods {
        create("zionicfx") { sourceSet(project(":zionic-fx").extensions.getByType<SourceSetContainer>()["main"]) }
        create("zioniccore") { sourceSet(project(":zionic-core").extensions.getByType<SourceSetContainer>()["main"]) }
    }
}

val gameTest by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().runtimeClasspath
}
neoForge {
    mods { create("zionic_tests") { sourceSet(gameTest) } }
    runs { create("gameTestServer") { type.set("gameTestServer"); gameDirectory.set(file("run-gametest")); programArguments.addAll("--tests", "zionic_tests:*", "--report", "results.xml") } }
}

neoForge.runs {
    create("compatGameTestServer") { type.set("gameTestServer"); gameDirectory.set(file("run-compat")); programArguments.addAll("--tests", "zionic_tests:*", "--report", "results.xml") }
}

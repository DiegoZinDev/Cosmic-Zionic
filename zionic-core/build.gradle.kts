val neoforgeVersion: String = providers.gradleProperty("neoforge_version").get()

base {
    archivesName.set("zioniccore")
}

dependencies {
    // Base module: must not depend on zionic-fx.
}

neoForge {
    version = neoforgeVersion

    mods {
        create("zioniccore") {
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

val energyRegression by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.zionic.core.energy.EnergyRegression")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) })
    enableAssertions = true
}
val objRegression by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.zionic.core.model.ObjMeshRegression")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) })
}
tasks.check { dependsOn(energyRegression, objRegression) }

sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
}

// Assertions run through energyRegression, without an additional test framework.
tasks.test { failOnNoDiscoveredTests.set(false) }

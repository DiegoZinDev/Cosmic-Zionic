val neoforgeVersion: String = providers.gradleProperty("neoforge_version").get()

val bladeAuraRegression by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.zionic.fx.client.render.BladeAuraRegression")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) })
    enableAssertions = true
}
tasks.check { dependsOn(bladeAuraRegression) }
val entropicMotionRegression by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.zionic.fx.client.render.EntropicMotionRegression")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) })
    enableAssertions = true
}
tasks.check { dependsOn(entropicMotionRegression) }
tasks.test { failOnNoDiscoveredTests.set(false) }

base {
    archivesName.set("zionicfx")
}

dependencies {
    api(project(":zionic-core"))
    implementation("com.geckolib:geckolib-neoforge-26.1.2:${providers.gradleProperty("geckolib_version").get()}")
    // Optional at runtime: only used when Iris is installed.
    compileOnly("maven.modrinth:iris:${providers.gradleProperty("iris_version").get()}")
}

neoForge {
    version = neoforgeVersion

    mods {
        create("zionicfx") {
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

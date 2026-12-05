plugins {
    id("net.neoforged.moddev") version "2.0.146" apply false
}

val zionicVersion: String = providers.gradleProperty("zionic_version").get()
val neoforgeVersion: String = providers.gradleProperty("neoforge_version").get()

subprojects {
    apply(plugin = "java-library")
    apply(plugin = "net.neoforged.moddev")

    group = "com.zionic"
    version = zionicVersion

    repositories {
        maven("https://maven.neoforged.net/releases")
        mavenCentral()
        maven("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/") { content { includeGroup("com.geckolib") } }
        maven("https://maven.blamejared.com/") { content { includeGroup("mezz.jei") } }
        maven("https://api.modrinth.com/maven") { content { includeGroup("maven.modrinth") } }
    }

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
    }
}

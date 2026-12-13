plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
    java
}

val modVersion = project.property("mod_version").toString()
val mavenGroup = project.property("maven_group").toString()
val archivesBaseName = project.property("archives_base_name").toString()
val minecraftVersion = project.property("minecraft_version").toString()
val loaderVersion = project.property("loader_version").toString()
val fabricApiVersion = project.property("fabric_api_version").toString()

version = "$modVersion-mc$minecraftVersion-fabric"
group = mavenGroup

base {
    archivesName.set(archivesBaseName)
}

repositories {
    mavenCentral()
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks {
    processResources {
        val props = mapOf(
            "version" to modVersion,
            "minecraft_version" to minecraftVersion,
            "loader_version" to loaderVersion
        )
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("fabric.mod.json") {
            expand(props)
        }
    }

    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
    }
}

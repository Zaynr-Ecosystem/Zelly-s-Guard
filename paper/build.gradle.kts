// Copyright (c) 2026 Zar
//
// This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
//
// Zelly's Guard is free software: you can redistribute it and/or modify it
// under the terms of the GNU General Public License as published by
// the Free Software Foundation, either version 3 of the License, or
// (at your option) any later version. It is distributed WITHOUT ANY
// WARRANTY. See the LICENSE file at the root of this repository.

import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.Properties
import org.gradle.api.tasks.bundling.AbstractArchiveTask
import org.gradle.language.jvm.tasks.ProcessResources

plugins {
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

dependencies {
    implementation(project(":common"))
    implementation("org.bstats:bstats-bukkit:3.2.1")
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    compileOnly("org.apache.logging.log4j:log4j-core:2.26.0")
    listOf(
        "com.sk89q.worldguard:worldguard-bukkit:7.0.12",
        "com.sk89q.worldguard:worldguard-core:7.0.12",
        "com.sk89q.worldedit:worldedit-bukkit:7.3.0",
        "com.sk89q.worldedit:worldedit-core:7.3.0"
    ).forEach { compileOnly(it) { isTransitive = false } }
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("de.bluecolored.bluemap:BlueMapAPI:2.7.2")
    compileOnly("xyz.jpenilla:squaremap-api:1.4.4")
    compileOnly("us.dynmap:DynmapCoreAPI:3.8")
    compileOnly(fileTree("${rootProject.projectDir}/libs") { include("ZellysNexus-api*.jar") })
    compileOnly(fileTree("${rootProject.projectDir}/libs") { include("blockprot-spigot*.jar", "BlockProtReloaded*.jar") })
    compileOnly("com.zaxxer:HikariCP:${project.property("hikariVersion")}")
    compileOnly("org.geysermc.floodgate:api:2.2.4-SNAPSHOT")
    compileOnly("org.geysermc.cumulus:cumulus:1.1.2")
    testImplementation("io.papermc.paper:paper-api:26.3.build.+")
    testImplementation(fileTree("${rootProject.projectDir}/libs") { include("ZellysNexus-api*.jar") })
    testCompileOnly(fileTree("${rootProject.projectDir}/libs") { include("blockprot-spigot*.jar", "BlockProtReloaded*.jar") })
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.geysermc.cumulus:cumulus:1.1.2")
    testImplementation("org.xerial:sqlite-jdbc:${project.property("sqliteVersion")}")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:${project.property("mariadbVersion")}")
}

base {
    archivesName.set("ZellysGuard")
}

tasks {
    named<JavaCompile>("compileJava") {
        val libs = rootProject.projectDir.resolve("libs")
        doFirst {
            val names = libs.list().orEmpty()
            require(names.any { it.startsWith("ZellysNexus-api") } &&
                names.any { it.startsWith("blockprot-spigot") || it.startsWith("BlockProtReloaded") }) {
                "libs/ needs the Zelly's Nexus API jar and the BlockProt Reloaded 1.4.7 jar: see Install in README.md"
            }
        }
    }
    named<AbstractArchiveTask>("jar") {
        isEnabled = false
    }
    named<ShadowJar>("shadowJar") {
        archiveBaseName.set("ZellysGuard")
        archiveClassifier.set("")
        relocate("org.bstats", "dev.zellys.guard.lib.bstats")
        dependsOn(rootProject.tasks.named("generateBuildInfo"))
        from(rootProject.files("LICENSE", "legal/THIRD_PARTY_NOTICES.md", "legal/THIRD_PARTY_LICENSES.txt")) {
            into("META-INF")
        }
        doFirst {
            val info = Properties()
            val infoFile = rootProject.layout.buildDirectory.file("generated/build-info/build-info.properties").get().asFile
            if (infoFile.exists()) {
                infoFile.inputStream().use { info.load(it) }
            }
            manifest.attributes(
                mapOf(
                    "Implementation-Title" to "ZellysGuard",
                    "Implementation-Version" to project.version.toString(),
                    "Build-Compiled" to info.getProperty("compiled", "0"),
                    "Build-Published" to info.getProperty("published", "0")
                )
            )
        }
    }
    named("build") {
        dependsOn("shadowJar")
    }
    named<ProcessResources>("processResources") {
        val replacements = mapOf(
            "version" to project.version.toString(),
            "hikariVersion" to project.property("hikariVersion").toString(),
            "sqliteVersion" to project.property("sqliteVersion").toString(),
            "mariadbVersion" to project.property("mariadbVersion").toString()
        )
        inputs.properties(replacements)
        filesMatching(listOf("paper-plugin.yml", "libraries.properties")) {
            expand(replacements)
        }
        from(rootProject.tasks.named("generateBuildInfo"))
    }
    runServer {
        minecraftVersion("26.3")
    }
    withType<Test>().configureEach {
        classpath = classpath.plus(fileTree("${rootProject.projectDir}/libs") {
            include("blockprot-spigot*.jar", "BlockProtReloaded*.jar")
        })
    }
}

tasks.named<Test>("test") {
    classpath += fileTree("${rootProject.projectDir}/libs") { include("blockprot-spigot*.jar", "BlockProtReloaded*.jar") }
}

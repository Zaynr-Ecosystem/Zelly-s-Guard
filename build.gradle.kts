// Copyright (c) 2026 Zar
//
// This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
//
// Zelly's Guard is free software: you can redistribute it and/or modify it
// under the terms of the GNU General Public License as published by
// the Free Software Foundation, either version 3 of the License, or
// (at your option) any later version. It is distributed WITHOUT ANY
// WARRANTY. See the LICENSE file at the root of this repository.

import java.net.URI
import net.ltgt.gradle.errorprone.ErrorProneOptions
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    `java-library`
    id("net.ltgt.errorprone") version "4.4.0" apply false
}

val guardVersion: String = project.property("guardVersion") as String
val versionSuffix: String = (project.property("versionSuffix") as String).trim()
val fullVersion: String = if (versionSuffix.isBlank()) guardVersion else "$guardVersion-$versionSuffix"

allprojects {
    apply(plugin = "org.gradle.java-library")
    apply(plugin = "net.ltgt.errorprone")

    group = "dev.zellys.guard"
    version = fullVersion

    dependencies {
        add("errorprone", "com.google.errorprone:error_prone_core:2.53.0")
    }

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.opencollab.dev/main/")
        maven("https://maven.enginehub.org/repo/")
        maven("https://repo.extendedclip.com/releases/")
        maven("https://repo.bluecolored.de/releases/")
        maven("https://repo.mikeprimm.com/")
    }

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(25)
        options.encoding = "UTF-8"
    }

    // UPD-1: shipped code that calls an API marked for removal fails the build (tests keep their Unsafe helpers).
    tasks.named<JavaCompile>("compileJava") {
        options.compilerArgs.addAll(listOf("-Xlint:removal", "-Xlint:deprecation", "-Werror"))
        // REV-1: Error Prone fails the build only on the patterns this code is already clean of; every other warning is off.
        // Add a pattern here once its findings are fixed (the AUDIT-2 report lists what is still open).
        (options as ExtensionAware).extensions.configure<ErrorProneOptions>("errorprone") {
            disableAllWarnings.set(true)
            error("MisleadingEscapedSpace", "SelfComparison", "ReturnValueIgnored", "MissingOverride")
        }
    }
    tasks.named<JavaCompile>("compileTestJava") {
        (options as ExtensionAware).extensions.configure<ErrorProneOptions>("errorprone") { isEnabled.set(false) }
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}

val buildCounterFile = layout.projectDirectory.file("build-counter.properties").asFile
val buildInfoFile = layout.buildDirectory.file("generated/build-info/build-info.properties").get().asFile
val releaseBuild = providers.gradleProperty("releaseBuild").isPresent

fun counterValue(file: File, key: String): Int =
    if (file.exists()) file.readLines().firstOrNull { it.startsWith("$key=") }?.substringAfter('=')?.trim()?.toIntOrNull() ?: 0 else 0

fun bumpCounter(file: File, key: String): Int {
    val next = counterValue(file, key) + 1
    val kept = if (file.exists()) file.readLines().filterNot { it.startsWith("$key=") } else emptyList()
    file.writeText((kept + "$key=$next").joinToString("\n", postfix = "\n"))
    return next
}

tasks.register("generateBuildInfo") {
    outputs.file(buildInfoFile)
    outputs.upToDateWhen { false }
    doLast {
        if (releaseBuild) {
            bumpCounter(buildCounterFile, "compiled.$fullVersion")
        }
        buildInfoFile.parentFile.mkdirs()
        buildInfoFile.writeText(
            "version=$fullVersion\n" +
                "compiled=${counterValue(buildCounterFile, "compiled.$fullVersion")}\n" +
                "published=${counterValue(buildCounterFile, "published.$fullVersion")}\n"
        )
    }
}

tasks.register("recordPublish") {
    doLast {
        val published = bumpCounter(buildCounterFile, "published.$fullVersion")
        println("Published builds of $fullVersion: $published")
    }
}

// UPD-1: dependency report. Lists every resolved dependency of the shipped jar and, when the network
// answers, the newest release in the repository metadata, so a stale library shows in the gates.
tasks.register("dependencyReport") {
    group = "verification"
    description = "Writes build/reports/dependencies.txt: resolved versions and the newest release found."
    val out = layout.buildDirectory.file("reports/dependencies.txt")
    doLast {
        val repoMetadata = listOf(
            "https://repo.maven.apache.org/maven2",
            "https://repo.papermc.io/repository/maven-public",
            "https://repo.opencollab.dev/main"
        )
        fun newest(group: String, name: String): String {
            for (repo in repoMetadata) {
                try {
                    val url = URI("$repo/${group.replace('.', '/')}/$name/maven-metadata.xml").toURL()
                    val conn = url.openConnection().apply { connectTimeout = 4000; readTimeout = 4000 }
                    val xml = conn.getInputStream().use { it.readBytes().decodeToString() }
                    val release = Regex("<release>([^<]+)</release>").find(xml)?.groupValues?.get(1)
                    if (release != null) return release
                } catch (_: Exception) {
                    // next repository, or unknown when offline
                }
            }
            return "unknown (offline or not published)"
        }
        val lines = sortedSetOf<String>()
        listOf(project(":paper"), project(":common")).forEach { p ->
            listOf("compileClasspath", "runtimeClasspath").forEach { cfg ->
                p.configurations.findByName(cfg)?.incoming?.resolutionResult?.allComponents?.forEach { c ->
                    val id = c.moduleVersion
                    if (id != null && !c.toString().startsWith("project ")) {
                        lines.add("${id.group}:${id.name} ${id.version}")
                    }
                }
            }
        }
        val report = lines.joinToString("\n") { line ->
            val (ga, version) = line.split(" ")
            val (g, n) = ga.split(":")
            val latest = newest(g, n)
            val preRelease = Regex("(?i)(alpha|beta|rc|snapshot|-m[0-9])").containsMatchIn(latest)
            val flag = if (latest.startsWith("unknown") || latest == version || preRelease) "" else "  <-- newer stable release available"
            "$ga resolved $version, newest $latest$flag"
        }
        val file = out.get().asFile
        file.parentFile.mkdirs()
        file.writeText(report + "\n")
        println(report)
    }
}

plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.valhala"
// Versión con formato x.x.x y cada número entre 0 y 9.
// Al llegar a x.x.9 la siguiente versión debe ser (x.x+1).0 (ejemplo: 1.0.9 -> 1.1.0).
version = "1.2.0"
description = "Sistema de crafteos personalizados con GUI y configuración por archivos por zPaulinho"

require(version.toString().split(".").let { parts ->
    parts.size == 3 && parts.all { it.toIntOrNull() in 0..9 }
}) {
    "Versión inválida '$version': usa x.x.x con cada número entre 0 y 9 (1.0.9 -> 1.1.0)"
}

// ============================================================================
// PROPIEDADES DE CONSTRUCCIÓN MULTI-VERSIÓN
// Pásalas con -P, por ejemplo:
//   ./gradlew clean build -PpaperVersion=1.20.6-R0.1-SNAPSHOT -PjavaRelease=17 -PapiVersion=1.20
// Valores por defecto: Paper 1.21.11 / Java 25 / api-version 1.21.11
// ============================================================================
val paperVersion =
    project.findProperty("paperVersion")?.toString() ?: "1.21.11-R0.1-SNAPSHOT"
// Toolchain: siempre la JVM instalada (25) para poder resolver cualquier
// paper-api (incluidos snapshots de 1.20 que exigen JVM 21+).
val javaRelease =
    project.findProperty("javaRelease")?.toString()?.toIntOrNull() ?: 25
// Versión de bytecode objetivo (servidor de destino). Mínimo 21 porque las
// paper-api modernas (1.20.6+ y 26.x) exigen JVM 21+ para poder resolverse.
val targetReleaseRaw =
    project.findProperty("targetRelease")?.toString()?.toIntOrNull() ?: javaRelease
val targetRelease = targetReleaseRaw.coerceAtLeast(21)
val apiVersion =
    project.findProperty("apiVersion")?.toString() ?: "1.21.11"

// Para versiones 26.x de Paper usar Java 25 (release y bytecode).
val isPaper26 = apiVersion.startsWith("26")
val effectiveJavaRelease = if (isPaper26) 25.coerceAtLeast(javaRelease) else javaRelease
val effectiveTargetRelease = if (isPaper26) 25 else targetReleaseRaw.coerceAtLeast(21)

java {
    toolchain.languageVersion = JavaLanguageVersion.of(effectiveJavaRelease.coerceAtLeast(17))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperVersion")
    compileOnly("me.clip:placeholderapi:2.12.3")
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release = effectiveTargetRelease
    }

    // Sustituye ${version} y ${api-version} de plugin.yml por las propiedades del proyecto.
    processResources {
        filteringCharset = "UTF-8"
        val props = mapOf("version" to project.version.toString(), "apiVersion" to apiVersion)
        inputs.properties(props)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }

    shadowJar {
        archiveClassifier.set("")
        archiveFileName.set("ValhalaCraft-${version}.jar")
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
        manifest {
            attributes(mapOf("Main-Class" to "com.valhala.craft.ValhalaCraftPlugin"))
        }
    }

    build {
        dependsOn(shadowJar)
    }
}

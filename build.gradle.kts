plugins {
    java
    // Adds `./gradlew runServer`: downloads Paper and boots a local test server with this plugin installed.
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "io.vasuvo"
version = "1.2.0"

// Only has to run on ATDisc (Paper 26.3), so it compiles against that API directly.
val paperApiVersion = "26.3.build.231-stable"
// The MythicMobs build running on ATDisc. Its API is published on Lumine's Maven repo.
val mythicVersion = "5.14.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://mvn.lumine.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    compileOnly("io.lumine:Mythic-Dist:$mythicVersion")
    // ValhallaMMO is not published to any Maven repo; it is reached through reflection (ValhallaAreaLevel).

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25) // 26.x API jars are Java 25 class files
        options.compilerArgs.addAll(listOf("-Xlint:all,-processing,-serial,-classfile", "-parameters"))
    }

    processResources {
        // Injects the Gradle version into plugin.yml so there is a single source of truth.
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") { expand(props) }
    }

    jar {
        archiveBaseName.set("ValhallaMythicBridge")
        from("LICENSE")
    }

    test {
        useJUnitPlatform()
    }

    runServer {
        minecraftVersion("26.3")
    }
}

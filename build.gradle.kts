plugins {
    java
    id("io.github.goooler.shadow") version "8.1.8"
}

group = "com.example.dungeon"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.onarandombox.com/content/groups/public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://mvn.lumine.io/repository/maven-public/") // MythicMobs
}

dependencies {
    // Purpur API (1.21.10)
    compileOnly("io.papermc.paper:paper-api:1.21.10-R0.1-SNAPSHOT")

    // Multiverse-Core (required)
    compileOnly("com.onarandombox.multiversecore:multiverse-core:4.3.12")

    // MythicMobs (optional - custom mobs)
    compileOnly("io.lumine:Mythic-Dist:5.6.1")

    // Vault (optional - economy)
    // compileOnly("com.github.MilkBowl:VaultAPI:1.7")

    // PlaceholderAPI (optional)
    // compileOnly("me.clip:placeholderapi:2.11.5")

    // Gson (JSON processing)
    implementation("com.google.code.gson:gson:2.10.1")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.shadowJar {
    archiveClassifier.set("")
    relocate("com.google.gson", "com.example.dungeon.libs.gson")

    // Fix for Java 21+ compatibility
    exclude("META-INF/*.SF")
    exclude("META-INF/*.DSA")
    exclude("META-INF/*.RSA")
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to version)
    }
}

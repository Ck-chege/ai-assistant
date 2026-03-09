plugins {
    kotlin("jvm") version "2.1.0"
    kotlin("plugin.serialization") version "2.1.0"
    `maven-publish`
}

group = "com.aiassistant"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://packages.jetbrains.team/maven/p/koog/public")
}

dependencies {
    // KOOG — the underlying LLM engine (multi-provider: Anthropic, OpenAI, Gemini, etc.)
    val koogVersion = "0.6.2"
    implementation("ai.koog:koog-agents:$koogVersion")
    implementation("ai.koog:prompt-executor-llms-all:$koogVersion")
    implementation("ai.koog:prompt-executor-anthropic-client:$koogVersion")
    implementation("ai.koog:prompt-executor-openai-client:$koogVersion")
    implementation("ai.koog:agents-features-event-handler:$koogVersion")

    // Coroutines & serialization
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")

    // Logging
    implementation("io.github.oshai:kotlin-logging-jvm:7.0.4")
    implementation("ch.qos.logback:logback-classic:1.5.16")

    // Test
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")
}

kotlin {
    jvmToolchain(21)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}

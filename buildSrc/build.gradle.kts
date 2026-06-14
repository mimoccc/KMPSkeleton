plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
    google()
}

dependencies {
    implementation(gradleApi())
    implementation(gradleKotlinDsl())
}

gradlePlugin {
    plugins {
        register("AiAgentPlugin") {
            id = "AiAgentPlugin"
            displayName = "AiAgentPlugin"
            description = "Runs file-driven AI tasks (runAiAgent) with pluggable providers: ollama, claude-code, mistral."
            implementationClass = "ai.AiAgentPlugin"
        }
    }
}

plugins {
    id("org.springframework.boot")
    id("io.spring.dependency-management")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
}

dependencies {
    // Spring Boot - Core
    api("org.springframework.boot:spring-boot-starter-web")
    api("org.springframework.boot:spring-boot-starter-data-jpa")
    api("org.springframework.boot:spring-boot-starter-data-redis")
    api("org.springframework.boot:spring-boot-starter-security")
    api("org.springframework.boot:spring-boot-starter-mail")
    api("org.springframework.boot:spring-boot-starter-oauth2-client")

    // JWT
    api("io.jsonwebtoken:jjwt-api:0.12.5")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.5")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.5")

    // WebAuthn/Passkeys
    implementation("com.webauthn4j:webauthn4j-core:0.21.7.RELEASE")
    implementation("com.webauthn4j:webauthn4j-metadata:0.21.7.RELEASE")

    // YubiKey
    implementation("com.yubico:yubico-validation-client2:3.1.0")

    // TOTP
    implementation("dev.samstevens.totp:totp:1.7.1")

    // Google OAuth
    implementation("com.google.api-client:google-api-client:2.2.0")
    implementation("com.google.oauth-client:google-oauth-client-jetty:1.34.1")
    implementation("com.google.apis:google-api-services-oauth2:v2-rev20200213-2.0.0")

    // Database
    compileOnly("org.postgresql:postgresql")

    // WebClient for reactive HTTP
    implementation("org.springframework.boot:spring-boot-starter-webflux")

    // Logging
    implementation("io.github.microutils:kotlin-logging-jvm:3.0.5")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor:1.7.3")
}

// Make this a library, not an executable
tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    enabled = false
}

tasks.named<Jar>("jar") {
    enabled = true
}
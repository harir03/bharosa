// Pure Kotlin, no Android: the recipe matcher and the spoken-yes check.
// Kept separate so it is unit-tested on any JVM in seconds.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

// Bytecode for Java 17, built with whatever JDK 17 or newer is installed
// (Android Studio's bundled JDK is fine), so no extra JDK download is needed.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // The pass-rate test reads the request set; rerun it when only the CSV changes.
    inputs.file("../../tests/requests.csv")
}

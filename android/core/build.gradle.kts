// Pure Kotlin, no Android: the recipe matcher and the spoken-yes check.
// Kept separate so it is unit-tested on any JVM in seconds.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

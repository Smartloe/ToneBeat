plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}

tasks.test {
    useJUnit()
}

// The project-wide gate invokes `testDebugUnitTest`; expose an alias so this
// pure-JVM module's tests run in the same command as the Android modules.
tasks.register("testDebugUnitTest") {
    dependsOn(tasks.test)
}

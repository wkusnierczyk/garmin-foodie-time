import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Everything the app decides, with no Android in it, so that every rule of design/DESIGN.md is a
// test that runs in seconds.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        freeCompilerArgs.add("-Xjdk-release=17")
        allWarningsAsErrors = true
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 17
}

dependencies {
    implementation(libs.serialization.json)
    testImplementation(kotlin("test"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
}

// The phone's side without a phone: the app's own server and list, with made-up venues, on this
// computer, for the face in the simulator (docs/phone.md).
tasks.register<JavaExec>("serve") {
    description = "Serves a list of made-up venues at http://127.0.0.1:17590/list."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "foodietime.ServeKt"
}

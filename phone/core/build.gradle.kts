import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

// Everything the app decides, with no Android in it, so that every rule of design/DESIGN.md is a
// test that runs in seconds.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

// The app runs on Android 12, whose Java library lacks some of Java 9's and later, and Android's lint does
// not look for that in a module with no Android in it. Java 8's library it has. The tests run here.
tasks.named<KotlinJvmCompile>("compileKotlin") {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8
        freeCompilerArgs.add("-Xjdk-release=8")
    }
}
tasks.named<KotlinJvmCompile>("compileTestKotlin") {
    compilerOptions.jvmTarget = JvmTarget.JVM_17
}

// No Java sources; these only agree with the Kotlin ones' versions, which Gradle checks.
tasks.named<JavaCompile>("compileJava") { options.release = 8 }
tasks.named<JavaCompile>("compileTestJava") { options.release = 17 }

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

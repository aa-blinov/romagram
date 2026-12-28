import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("dev.romagram.patcher.MainKt")
}

dependencies {
    implementation("com.android.tools.smali:smali-dexlib2:3.0.9")
    testImplementation("junit:junit:4.13.2")
}

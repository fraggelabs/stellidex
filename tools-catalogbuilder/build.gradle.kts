// Utvecklarverktyg (körs på datorn, följer inte med i appen).
// Läser källfilerna i tools-catalogbuilder/data och skriver appens datafiler till app/src/main/assets.
// Kör från Android Studio: Gradle-panelen > tools-catalogbuilder > Tasks > application > run
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11
    }
}

application {
    mainClass = "com.stellidex.tools.CatalogBuilderKt"
}

tasks.named<JavaExec>("run") {
    // Argument: [källmapp] [målmapp för assets]
    args(
        layout.projectDirectory.dir("data").asFile.absolutePath,
        rootProject.layout.projectDirectory.dir("app/src/main/assets").asFile.absolutePath,
    )
}

dependencies {
    implementation(project(":core-catalog"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

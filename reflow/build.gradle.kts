plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

val preview = sourceSets.create("preview") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

configurations.named("previewImplementation") {
    extendsFrom(configurations.implementation.get())
}
configurations.named("previewRuntimeOnly") {
    extendsFrom(configurations.runtimeOnly.get())
}
configurations.named("testImplementation") {
    extendsFrom(configurations.named("previewImplementation").get())
}

sourceSets.named("test") {
    compileClasspath += preview.output
    runtimeClasspath += preview.output
}

dependencies {
    "previewImplementation"(libs.pdfbox)
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    systemProperty("pdfbox.fontcache", layout.buildDirectory.dir("pdfbox-fontcache").get().asFile.absolutePath)
    systemProperty("java.awt.headless", "true")
}

tasks.register<JavaExec>("preview") {
    group = "odu"
    description = "Extract a PDF on the JVM, reflow it, and write an HTML preview."
    classpath = preview.runtimeClasspath
    mainClass.set("odu.preview.PreviewMainKt")
    workingDir = rootProject.projectDir
    systemProperty("pdfbox.fontcache", layout.buildDirectory.dir("pdfbox-fontcache").get().asFile.absolutePath)
    systemProperty("java.awt.headless", "true")
    systemProperty("odu.literata", rootProject.file("app/src/main/res/font").absolutePath)
    val pdf = providers.gradleProperty("pdf")
    val pages = providers.gradleProperty("pages")
    val out = providers.gradleProperty("out")
    doFirst {
        val pdfValue = pdf.orNull?.trim().orEmpty()
        if (pdfValue.isEmpty()) {
            throw GradleException("Pass a PDF path or URL with -Ppdf=/path/or/url")
        }
        args("--pdf", pdfValue)
        pages.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { args("--pages", it) }
        args("--out", out.orNull?.trim()?.takeIf { it.isNotEmpty() } ?: "build/reflow-preview")
    }
}

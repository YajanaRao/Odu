import java.io.File
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val releaseTag = envOrProp("ODU_RELEASE_TAG")
val releaseVersion = releaseVersionOf(releaseTag)
val keystorePassword = envOrProp("ODU_KEYSTORE_PASSWORD")
val releaseKeyAlias = envOrProp("ODU_KEY_ALIAS")
val releaseKeyPassword = envOrProp("ODU_KEY_PASSWORD")
val releaseKeystore = releaseKeystore()
val hasReleaseKey = releaseKeystore != null &&
    !keystorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

if (releaseTag != null && !hasReleaseKey) {
    error(
        "ODU_RELEASE_TAG is set, but the release keystore is incomplete. " +
            "Set ODU_KEYSTORE_BASE64 or ODU_KEYSTORE_FILE, plus ODU_KEYSTORE_PASSWORD, ODU_KEY_ALIAS, and ODU_KEY_PASSWORD.",
    )
}

android {
    namespace = "com.yajana.odu"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.yajana.odu"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersion.code
        versionName = releaseVersion.name
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = releaseKeystore!!
                storePassword = keystorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    ndkVersion = "28.2.13676358"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseKey) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":reflow"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.pdfium.android)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

fun Project.envOrProp(name: String): String? {
    return System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: (findProperty(name) as? String)?.takeIf { it.isNotBlank() }
}

data class ReleaseIdentity(val code: Int, val name: String)

fun releaseVersionOf(tag: String?): ReleaseIdentity {
    if (tag == null) return ReleaseIdentity(code = 1, name = "1.0.0")
    val match = Regex("""^v(\d+)\.(\d+)\.(\d+)$""").matchEntire(tag)
        ?: error("ODU_RELEASE_TAG must look like v1.2.3.")
    val major = match.groupValues[1].toInt()
    val minor = match.groupValues[2].toInt()
    val patch = match.groupValues[3].toInt()
    if (minor > 99 || patch > 99) {
        error("ODU_RELEASE_TAG needs a minor and patch below 100 so versionCode stays monotonic.")
    }
    return ReleaseIdentity(
        code = major * 10_000 + minor * 100 + patch,
        name = "$major.$minor.$patch",
    )
}

fun Project.releaseKeystore(): File? {
    envOrProp("ODU_KEYSTORE_FILE")?.let { path ->
        val candidate = file(path)
        if (!candidate.isFile) error("ODU_KEYSTORE_FILE does not point at a keystore.")
        return candidate
    }
    val encoded = envOrProp("ODU_KEYSTORE_BASE64") ?: return null
    val bytes = try {
        Base64.getMimeDecoder().decode(encoded.trim())
    } catch (_: IllegalArgumentException) {
        error("ODU_KEYSTORE_BASE64 is not valid base64.")
    }
    val decoded = File(System.getProperty("java.io.tmpdir"), "odu-release.keystore")
    decoded.writeBytes(bytes)
    return decoded
}

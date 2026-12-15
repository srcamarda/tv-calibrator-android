import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The app's version lives in gradle.properties (tvcal.version, semantic: major.minor.patch). The version
// code follows from it (0.1.0 -> 100, 1.2.3 -> 10203), so every release installs over the one before.
val appVersion = providers.gradleProperty("tvcal.version").get()
val appVersionCode = appVersion.split(".").map { it.toInt() }.let { (a, b, c) -> a * 10000 + b * 100 + c }
val appFileName = "TV-Cal-Probe-v$appVersion"

// Release signing: keystore.properties at the project root (git-ignored), or the same names as
// environment variables (TVCAL_STORE_FILE, ...), for CI. Without them the release falls back to the
// debug key and the build says so: fine for trying it out, not for publishing.
//   storeFile=C:/Users/you/keys/tvcal-release.jks   (a relative path is from the project root)
//   storePassword=...
//   keyAlias=tvcal
//   keyPassword=...
val releaseKeys: Map<String, String>? = run {
    val names = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    val env = { n: String -> providers.environmentVariable("TVCAL_" + n.replace(Regex("([A-Z])"), "_$1").uppercase()).orNull }
    names.associateWith { props.getProperty(it) ?: env(it) }
        .takeIf { m -> m.values.all { !it.isNullOrBlank() } }
        ?.mapValues { it.value!! }
}

android {
    namespace = "tvcal.probe"
    compileSdk = 37

    defaultConfig {
        applicationId = "br.camarda.tvcal.probe"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersion
    }

    signingConfigs {
        if (releaseKeys != null) create("release") {
            storeFile = rootProject.file(releaseKeys.getValue("storeFile"))
            storePassword = releaseKeys.getValue("storePassword")
            keyAlias = releaseKeys.getValue("keyAlias")
            keyPassword = releaseKeys.getValue("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (releaseKeys != null) "release" else "debug")
        }
    }


    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":calibrationkit"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.lifecycle.runtime.compose)
    testImplementation(libs.junit4)
    testImplementation(libs.org.json) // the real org.json: android.jar's copy is only stubs in JVM tests
    testImplementation(kotlin("test-junit"))
}

// ./gradlew apk: the release build, named for the app and its version, in dist/ (TV-Cal-Probe-v0.1.0.apk).
// Signed with the release key from keystore.properties; without one, with the debug key (and a warning).
tasks.register<Copy>("apk") {
    group = "distribution"
    description = "Builds the release APK as dist/$appFileName.apk"
    dependsOn("assembleRelease")
    doFirst {
        if (releaseKeys == null) logger.warn("No keystore.properties: $appFileName.apk is signed with the debug key, not for publishing.")
    }
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { "$appFileName.apk" }
}

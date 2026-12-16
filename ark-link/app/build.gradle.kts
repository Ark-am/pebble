import java.util.Properties
import com.android.tools.build.bundletool.commands.ValidateBundleCommand

plugins {
    id("com.android.application")
}

val keyFile = rootProject.file(".signing/upload.properties")
android {
    namespace = "com.arkam.companion"
    compileSdk = 36
    buildFeatures { buildConfig = true }
    defaultConfig {
        applicationId = "com.arkam.companion"
        minSdk = 24
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"
    }
    if (keyFile.exists()) {
        val secrets = Properties().apply { keyFile.inputStream().use { load(it) } }
        signingConfigs.create("upload") {
            storeFile = rootProject.file(".signing/upload.p12")
            storePassword = secrets.getProperty("password")
            keyAlias = "upload"
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("io.rebble.pebblekit2:client-java:1.2.0")
    testImplementation("junit:junit:4.13.2")
}

tasks.register("validatePlayBundle") {
    dependsOn("bundleRelease")
    val bundle = layout.buildDirectory.file("outputs/bundle/release/app-release.aab")
    doLast {
        ValidateBundleCommand.builder().setBundlePath(bundle.get().asFile.toPath()).build().execute()
    }
}

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinAndroid)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.greenopal.quickgames.app"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.greenopal.quickgames"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidCompileSdk.get().toInt()
        // Play rejects a versionCode it has seen before: pass -PversionCode=N on each upload.
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "0.1.0"
        buildConfigField(
            "String",
            "EMULATOR_HOST",
            "\"${project.findProperty("emulatorHost") ?: "10.0.2.2"}\""
        )
    }

    // The upload key lives outside the repo. Put these in ~/.gradle/gradle.properties:
    //   quickgamesUploadStoreFile=/absolute/path/to/upload.jks
    //   quickgamesUploadStorePassword=...
    //   quickgamesUploadKeyAlias=upload
    //   quickgamesUploadKeyPassword=...
    // Without them a release build is unsigned and Play will not accept it.
    val uploadStoreFile = project.findProperty("quickgamesUploadStoreFile") as String?
    signingConfigs {
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = file(uploadStoreFile)
                storePassword = project.findProperty("quickgamesUploadStorePassword") as String?
                keyAlias = project.findProperty("quickgamesUploadKeyAlias") as String? ?: "upload"
                keyPassword = project.findProperty("quickgamesUploadKeyPassword") as String?
            }
        }
    }

    buildTypes {
        release {
            // Code shrinking is off for now: kotlinx.serialization and the Firebase SDKs
            // need keep rules that haven't been tested yet.
            isMinifyEnabled = false
            if (uploadStoreFile != null) signingConfig = signingConfigs.getByName("upload")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:engine"))
    implementation(project(":core:firebase"))
    implementation(project(":core:ui"))
    implementation(project(":games:tictactoe"))
    implementation(project(":games:tictactoe-ui"))
    implementation(project(":games:rps"))
    implementation(project(":games:rps-ui"))
    implementation(project(":games:rpg"))
    implementation(project(":games:rpg-ui"))
    implementation(project(":games:homestead"))
    implementation(project(":games:homestead-ui"))
    implementation(project(":games:spiceroad"))
    implementation(project(":games:spiceroad-ui"))
    implementation(project(":games:squad"))
    implementation(project(":games:squad-ui"))
    implementation(libs.androidx.activity.compose)
    // Firebase Auth pulls in Fragment 1.1.0, which mishandles registerForActivityResult.
    implementation(libs.androidx.fragment)
    implementation(libs.firebase.messaging)
}

plugins {
    id("com.android.application")
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    namespace = "com.stride.location"
    compileSdk = 35

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.stride.location"
        minSdk = 26
        targetSdk = 35
        versionCode = flutter.versionCode
        versionName = flutter.versionName

        manifestPlaceholders["BAIDU_MAP_AK"] = "zJlt072Taj8ERj2LehGymm0CEE46hMZr"
    }

    signingConfigs {
        create("strideUnified") {
            storeFile = file("/home/antigravity/Stride/keystore/stride-release.jks")
            storePassword = System.getenv("STRIDE_STORE_PASSWORD") ?: "stride2026"
            keyAlias = System.getenv("STRIDE_KEY_ALIAS") ?: "stride"
            keyPassword = System.getenv("STRIDE_KEY_PASSWORD") ?: "stride2026"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("strideUnified")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("strideUnified")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    packaging {
        jniLibs {
            pickFirsts += listOf("**/libc++_shared.so")
        }
        resources {
            excludes += listOf("META-INF/LICENSE*", "META-INF/NOTICE*")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-service:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.google.code.gson:gson:2.11.0")

    // Baidu Map Android SDK (ships arm64-v8a, armeabi-v7a, x86_64, x86)
    implementation("com.baidu.lbsyun:BaiduMapSDK_Map:9.0.4")
    implementation("com.baidu.lbsyun:BaiduMapSDK_Search:9.0.4")
    implementation("com.baidu.lbsyun:BaiduMapSDK_Location:9.7.0")
    implementation("com.baidu.lbsyun:BaiduMapSDK_Util:9.0.4")

    // Xposed / LSPosed API (compileOnly)
    compileOnly("de.robv.android.xposed:api:82")
}

flutter {
    source = "../.."
}

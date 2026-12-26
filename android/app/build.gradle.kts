import java.util.Properties

plugins {
    id("com.android.application")
    id("dev.flutter.flutter-gradle-plugin")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun readSecret(key: String, fallback: String = ""): String =
    localProps.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: fallback

val strideStorePath = readSecret("STRIDE_STORE_FILE")
val strideStoreFile = if (strideStorePath.isNotBlank()) file(strideStorePath) else null
val hasStrideKeystore = strideStoreFile?.exists() == true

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

        manifestPlaceholders["BAIDU_MAP_AK"] = readSecret("BAIDU_MAP_AK", "YOUR_BAIDU_MAP_AK")
    }

    signingConfigs {
        if (hasStrideKeystore) {
            create("strideUnified") {
                storeFile = strideStoreFile
                storePassword = readSecret("STRIDE_STORE_PASSWORD")
                keyAlias = readSecret("STRIDE_KEY_ALIAS")
                keyPassword = readSecret("STRIDE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasStrideKeystore) {
                signingConfig = signingConfigs.getByName("strideUnified")
            }
        }
        getByName("release") {
            signingConfig = if (hasStrideKeystore) {
                signingConfigs.getByName("strideUnified")
            } else {
                signingConfigs.getByName("debug")
            }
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

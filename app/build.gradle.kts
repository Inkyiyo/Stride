plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.stride.location"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.stride.location"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        manifestPlaceholders["BAIDU_MAP_AK"] = "zJlt072Taj8ERj2LehGymm0CEE46hMZr"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        create("strideUnified") {
            storeFile = file("../keystore/stride-release.jks")
            storePassword = System.getenv("STRIDE_STORE_PASSWORD") ?: "stride2026"
            keyAlias = System.getenv("STRIDE_KEY_ALIAS") ?: "stride"
            keyPassword = System.getenv("STRIDE_KEY_PASSWORD") ?: "stride2026"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("strideUnified")
            isMinifyEnabled = false
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("strideUnified")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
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

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.2.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-service:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Room persistence for saved routes & history
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")

    // JSON serialization
    implementation("com.google.code.gson:gson:2.11.0")

    // Baidu Map Android SDK
    implementation("com.baidu.lbsyun:BaiduMapSDK_Map:9.0.4")
    implementation("com.baidu.lbsyun:BaiduMapSDK_Search:9.0.4")
    implementation("com.baidu.lbsyun:BaiduMapSDK_Location:9.7.0")
    implementation("com.baidu.lbsyun:BaiduMapSDK_Util:9.0.4")

    // Xposed / LSPosed API (compileOnly - provided by LSPosed runtime in ROOT mode)
    compileOnly("de.robv.android.xposed:api:82")

    // Unit testing
    testImplementation("junit:junit:4.13.2")
}

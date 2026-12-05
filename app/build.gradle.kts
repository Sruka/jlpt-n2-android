plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.runatsu.jlptn2practice"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.runatsu.jlptn2practice"
        minSdk = 26
        targetSdk = 34
        // 与 iOS 版同步：1.2.1 / build 9（反馈行简化、提示小字删除、E 组解析重排）。
        versionCode = 9
        versionName = "1.2.1"
    }

    buildTypes {
        release {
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
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // 液态玻璃：Haze 1.5.2（背景模糊 + iOS 质感预设）。
    // 选 1.5.2 而非更新版：它的运行时依赖是 Compose 1.7.3 + stdlib 2.1.0，
    // 与本项目（Compose BOM 2024.09.00、Kotlin 2.0.21）匹配，无需升级工具链；
    // 1.7.x 要 Kotlin 2.2.20 + Compose 1.9.4，2.x 要 Kotlin 2.4 + Compose 1.12。
    implementation("dev.chrisbanes.haze:haze:1.5.2")
    implementation("dev.chrisbanes.haze:haze-materials:1.5.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

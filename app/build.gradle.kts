import java.util.Properties

// release 版の署名の鍵。鍵とパスワードはプロジェクトの外（ホームの .pegrow-signing）に置き、
// tools/make-release-key.ps1 で作る。ない間は、release は署名なしになる
val releaseSigning = File(System.getProperty("user.home"), ".pegrow-signing/signing.properties")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.pegrow.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.pegrow.app"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (releaseSigning.isFile) {
            create("release") {
                val p = Properties().apply { releaseSigning.inputStream().use(::load) }
                storeFile = File(releaseSigning.parentFile, p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        // 試作版は別のアプリとして入る（release 版のデータに触らない）
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // 保存とバックアップの JSON。コンパイラプラグインは使わない
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

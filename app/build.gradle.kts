plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")   // google-services.json 을 읽어 Firebase 에 연결
}

android {
    namespace = "kr.co.comicstore.alert"
    compileSdk = 36

    defaultConfig {
        applicationId = "kr.co.comicstore.alert"
        minSdk = 26          // 안드로이드 8.0 이상
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"

        // 문자 보내기 명령이 진짜 PC 에서 온 건지 확인하는 암호, 결과 보고용 쓰기 전용 열쇠.
        // 둘 다 GitHub 비밀값에서 들어온다 (저장소에는 없음).
        buildConfigField("String", "SMS_SECRET", "\"" + (System.getenv("SMS_SECRET") ?: "") + "\"")
        buildConfigField("String", "SMS_ACK_KEY", "\"" + (System.getenv("SMS_ACK_KEY") ?: "") + "\"")
    }

    // 클라우드에서 빌드할 때마다 같은 키로 서명해야 폰에 덮어 깔 수 있다.
    val ks = System.getenv("SIGN_KEYSTORE")
    val ksPw = System.getenv("SIGN_PASSWORD")
    if (ks != null && ksPw != null && file(ks).exists()) {
        signingConfigs {
            getByName("debug") {
                storeFile = file(ks)
                storePassword = ksPw
                keyAlias = "anyak"
                keyPassword = ksPw
                storeType = "pkcs12"
            }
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
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}

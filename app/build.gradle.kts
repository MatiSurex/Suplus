plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val wersja = "0.13.1"                                          // nowy numer + sekcja w ZMIANY.md = nowe wydanie, automatycznie

fun numer(v: String) = v.split('.').map { it.toInt() }.let { (a, b, c) -> a * 10000 + b * 100 + c }

android {
    namespace = "io.github.lector81.suplus"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.matisurex.suplus"          // inna niz w oryginale: obie aplikacje moga byc na jednym tablecie
        minSdk = 26
        targetSdk = 35
        val v = findProperty("wersjaProbna") as String? ?: wersja   // -PwersjaProbna: plik do proby aktualizacji
        versionCode = numer(v)
        versionName = v
        buildConfigField("String", "REPO", "\"MatiSurex/Suplus\"")
        buildConfigField("String", "PLIK", "\"Suplus.apk\"")    // plik wydania, ktory pobiera aktualizacja
    }

    signingConfigs {
        // Staly klucz wydan przychodzi tylko z sekretu GitHuba APK_KLUCZ (patrz README), nigdy z repozytorium
        System.getenv("KLUCZ_PLIK")?.let { p ->
            create("staly") {
                storeFile = file(p)
                storeType = "pkcs12"
                storePassword = System.getenv("KLUCZ_HASLO")
                keyAlias = System.getenv("KLUCZ_ALIAS")
                keyPassword = System.getenv("KLUCZ_HASLO")
                enableV1Signing = true                       // stary format podpisu: przypuszczalna przyczyna awarii instalatora Dahua, niepotwierdzona
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard.pro")
            signingConfig = signingConfigs.findByName("staly")
        }
        // Wersja do prob: osobna aplikacja "Suplus test", kazda kompilacja daje sie wgrac na poprzednia
        create("proba") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
            signingConfig = signingConfigs.getByName("debug")
            resValue("string", "app_name", "Suplus test")
            buildConfigField("String", "PLIK", "\"Suplus-test.apk\"")
            matchingFallbacks += "release"
        }
        debug { resValue("string", "app_name", "Suplus debug"); applicationIdSuffix = ".debug" }
        release { resValue("string", "app_name", "Suplus Dom") }
    }

    signingConfigs.getByName("debug") {
        // Jawny klucz testowy (haslo "android"), nie sluzy do podpisywania wydan
        storeFile = rootProject.file("narzedzia/testowy.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
        enableV1Signing = true
        enableV2Signing = true
    }

    defaultConfig.ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    packaging.jniLibs.useLegacyPackaging = true               // biblioteki spakowane: APK mniejszy o polowe

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
                it.maxHeapSize = "2g"
                it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
            }
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation("k2-fsa:sherpa-onnx-static-link-onnxruntime:1.13.8@aar")
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.media3:media3-exoplayer:1.8.1")         // kamery na zywo
    implementation("androidx.media3:media3-exoplayer-rtsp:1.8.1")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0") { exclude(group = "org.bouncycastle") }   // harmonogram smieci z PDF; bez obslugi zaszyfrowanych plikow

    testImplementation(platform("androidx.compose:compose-bom:2025.05.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.1")
}

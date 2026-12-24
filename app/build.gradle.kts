plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val numero = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
val abi = (project.findProperty("abi") as String?) ?: "arm64-v8a"     // el simulador de pruebas usa x86_64

android {
    namespace = "ec.jat.traductor"
    compileSdk = 35

    defaultConfig {
        applicationId = "ec.jat.traductor"
        minSdk = 29
        targetSdk = 34
        versionCode = numero
        versionName = "1.0.$numero"
        ndk { abiFilters += abi }
        // solo en la app de pruebas: oye un archivo en lugar del micrófono, porque el simulador no tiene
        buildConfigField("boolean", "PRUEBA", (abi != "arm64-v8a").toString())
    }

    signingConfigs {
        create("jat") {
            storeFile = file("jat.keystore")
            storePassword = "jatdatos"
            keyAlias = "jat"
            keyPassword = "jatdatos"
            storeType = "PKCS12"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("jat")
        }
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } }                 // APK más pequeño para bajar

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("com.google.mlkit:translate:17.0.3")                 // traduce en el celular
    implementation("com.google.mlkit:text-recognition:16.0.1")          // lee letras de una foto, en el celular
    implementation("com.alphacephei:vosk-android:0.3.47@aar")           // oye en el celular (libre, Apache 2.0)
    implementation("net.java.dev.jna:jna:5.13.0@aar")                   // lo necesita Vosk
    testImplementation("junit:junit:4.13.2")
}

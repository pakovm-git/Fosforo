plugins { id("com.android.application") }

android {
    namespace = "dev.pako.bfi"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    ndkVersion = "29.0.14206865"
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    defaultConfig {
        applicationId = "dev.pako.bfi"
        testInstrumentationRunner = "dev.pako.bfi.effects.ShaderCompilerInstrumentation"
        minSdk = 26
        targetSdk = 36
        versionCode = 18
        versionName = "1.0"
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".fosforo2"
            versionNameSuffix = "-gpu-test7"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = true }
}

dependencies {
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    testImplementation("junit:junit:4.13.2")
}

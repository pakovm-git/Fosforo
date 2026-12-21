plugins { id("com.android.application") }

android {
    namespace = "dev.pako.bfi"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "dev.pako.bfi"
        minSdk = 26
        targetSdk = 36
        versionCode = 17
        versionName = "1.0"
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".fosforo2"
            versionNameSuffix = "-gpu-test3"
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

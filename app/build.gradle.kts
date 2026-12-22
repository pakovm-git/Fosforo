plugins { id("com.android.application") }

val developerBranch = providers.gradleProperty("fosforoBranch").orElse(
    providers.exec {
        workingDir(rootDir)
        commandLine("git", "symbolic-ref", "--quiet", "--short", "HEAD")
        isIgnoreExitValue = true
    }.standardOutput.asText.map { it.trim().ifEmpty { "unknown branch" } }
)

android {
    buildFeatures { resValues = true }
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
        versionCode = 21
        versionName = "1.0"
    }
    buildTypes {
        debug {
            // Keep the installed developer slot and its settings across the visible rename.
            applicationIdSuffix = ".fosforo2"
            resValue("string", "build_branch", developerBranch.get())
            versionNameSuffix = "-gpu-test10"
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

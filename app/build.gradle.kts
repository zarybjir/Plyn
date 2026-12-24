plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
val env: Map<String, String> = System.getenv()

android {
    namespace = "cz.plyn.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "cz.plyn.app"
        minSdk = 29
        targetSdk = 34
        versionCode = (env["GITHUB_RUN_NUMBER"] ?: "1").toInt()
        versionName = env["GITHUB_RUN_NUMBER"] ?: "1"
        buildConfigField("String", "REPO", "\"${env["GITHUB_REPOSITORY"] ?: ""}\"")
        buildConfigField("String", "APK_NAME", "\"plyn.apk\"")
        resValue("string", "app_name", "Plyn")
        resValue("color", "brand", "#1557a6")
    }
    buildFeatures { buildConfig = true }
    val keystore = env["KEYSTORE_FILE"]
    if (keystore != null) {
        signingConfigs {
            create("release") {
                storeFile = file(keystore)
                storePassword = env["KEYSTORE_PASSWORD"]
                keyAlias = "plyn"
                keyPassword = env["KEYSTORE_PASSWORD"]
            }
        }
        buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("release") } }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { testImplementation("junit:junit:4.13.2") }

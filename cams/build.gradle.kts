plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
apply(from = "../app.gradle")
android {
    namespace = "cz.plyn.app"
    defaultConfig {
        applicationId = "cz.plyn.cams"
        resValue("string", "app_name", "CAMS (ukázka)")
        resValue("color", "brand", "#0f6b52")
        buildConfigField("String", "APK_NAME", "\"cams.apk\"")
    }
}

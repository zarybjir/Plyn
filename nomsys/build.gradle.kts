plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
apply(from = "../app.gradle")
android {
    namespace = "cz.plyn.app"
    defaultConfig {
        applicationId = "cz.plyn.nomsys"
        resValue("string", "app_name", "NomSys (ukázka)")
        resValue("color", "brand", "#1557a6")
        buildConfigField("String", "APK_NAME", "\"nomsys.apk\"")
    }
}

plugins { id("com.android.application") }

android {
    namespace = "com.hyperstatus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hyperstatus"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    // LSPosed/Xposed API is provided by the framework at runtime.
    compileOnly("de.robv.android.xposed:api:82")
}

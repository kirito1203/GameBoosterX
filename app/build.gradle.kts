plugins { id("com.android.application") }
android {
    namespace = "com.linkcreator.dadosderpg"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.linkcreator.dadosderpg"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0"
    }
    val ks = System.getenv("APP_KEYSTORE")
    if (ks != null) signingConfigs.getByName("debug") {
        storeFile = file(ks); storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android"
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

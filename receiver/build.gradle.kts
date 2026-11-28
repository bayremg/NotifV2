plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.intjic.receiver"
    compileSdk = 34
    defaultConfig { applicationId = "com.intjic.receiver"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets["main"].java.srcDir("../shared")
}

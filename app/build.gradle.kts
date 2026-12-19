plugins { id("com.android.application") version "8.7.3" }
android {
    namespace = "kitty.health"
    compileSdk = 35
    defaultConfig {
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-alpha"
    }
    buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("debug") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

plugins { id("com.android.application") }
android {
    namespace = "com.example.eventmanager"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "com.example.eventmanager.admin"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "com.example.eventmanager.CourseworkInstrumentation"
        buildConfigField("boolean", "ADMIN", "true")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
dependencies { testImplementation("junit:junit:4.13.2") }

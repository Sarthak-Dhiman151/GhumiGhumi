import java.util.Properties

// Single-activity app with an optional developer benchmark.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Supply these public release values in local.properties, not credentials.
val localConfig = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun quoted(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val modelUrl = localConfig.getProperty("model.url", "")
val modelSha256 = localConfig.getProperty("model.sha256", "")
val modelSize = localConfig.getProperty("model.sizeBytes", "0").toLongOrNull() ?: 0L

android {
    namespace = "org.ghumighumi.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.ghumighumi.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 2
        versionName = "0.3.0-alpha01"
        buildConfigField("String", "MODEL_URL", quoted(modelUrl))
        buildConfigField("String", "MODEL_SHA256", quoted(modelSha256))
        buildConfigField("long", "MODEL_SIZE_BYTES", "${modelSize}L")
        ndk { abiFilters += "arm64-v8a" }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(project(":llm"))
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.maplibre.gl:android-sdk:11.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}

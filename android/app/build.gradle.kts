import java.util.Properties
import java.net.URI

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
// Public model metadata may be supplied locally or via CI environment variables.
fun modelValue(key: String, environment: String): String =
    localConfig.getProperty(key) ?: providers.environmentVariable(environment).orNull.orEmpty()
val modelUrl = modelValue("model.url", "GHUMI_MODEL_URL")
val modelSha256 = modelValue("model.sha256", "GHUMI_MODEL_SHA256")
val modelSizeText = modelValue("model.sizeBytes", "GHUMI_MODEL_SIZE_BYTES")
val modelSize = modelSizeText.toLongOrNull() ?: 0L
if (modelUrl.isNotEmpty() || modelSha256.isNotEmpty() || modelSizeText.isNotEmpty()) {
    val validUrl = try {
        URI(modelUrl).let { uri -> uri.scheme == "https" && uri.host == "huggingface.co" &&
            uri.port in listOf(-1, 443) && uri.userInfo == null && uri.query == null && uri.fragment == null &&
            uri.path.matches(Regex("^/[^/]+/[^/]+/resolve/[0-9a-f]{40}/.+\\.gguf$")) }
    } catch (_: Exception) { false }
    require(validUrl && modelSha256.matches(Regex("[0-9a-f]{64}")) && modelSize in 1..800_000_000L) {
        "Incomplete or invalid public model metadata; see docs/LLM_DEPLOYMENT.md"
    }
}

android {
    namespace = "org.ghumighumi.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.ghumighumi.app"
        minSdk = 29
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 8
        versionName = "0.3.0-alpha07"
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
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    implementation(project(":llm"))
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("org.apache.commons:commons-compress:1.27.1")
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

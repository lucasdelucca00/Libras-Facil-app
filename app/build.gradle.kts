plugins { id("com.android.application") }

fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
android {
    namespace = "br.edu.librasfacil.finalapp"
    compileSdk = 37
    defaultConfig {
        applicationId = "br.edu.librasfacil.finalapp"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        buildConfigField("boolean", "DEMO_MODE", "false")
        buildConfigField("String", "API_BASE_URL", quoted(providers.gradleProperty("LIBRAS_API_BASE_URL").get()))
        buildConfigField("String", "API_PATH", quoted(providers.gradleProperty("LIBRAS_API_PATH").get()))
        buildConfigField("String", "API_TEXT_FIELD", quoted(providers.gradleProperty("LIBRAS_API_TEXT_FIELD").orElse("texto").get()))
        buildConfigField("String", "API_FALLBACK_IP", quoted(providers.gradleProperty("LIBRAS_API_FALLBACK_IP").orElse("").get()))
        buildConfigField("int", "MAX_TEXT_CHARS", providers.gradleProperty("LIBRAS_MAX_TEXT_CHARS").get().toInt().also { require(it > 0) }.toString())
    }
    buildTypes {
        create("demo") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            buildConfigField("boolean", "DEMO_MODE", "true")
            versionNameSuffix = "-demo"
        }
    }
    buildFeatures { buildConfig = true; viewBinding = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}

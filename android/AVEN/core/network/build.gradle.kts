import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun configValue(name: String): String =
    (localProperties.getProperty(name) ?: providers.gradleProperty(name).getOrNull() ?: "").trim()

fun buildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val defaultSupabaseUrl = ""
val defaultSupabaseAnonKey = ""
val supabaseUrl = configValue("SUPABASE_URL").ifBlank { defaultSupabaseUrl }
val supabaseAnonKey = configValue("SUPABASE_ANON_KEY").ifBlank { defaultSupabaseAnonKey }

if (configValue("SUPABASE_URL").isBlank() || configValue("SUPABASE_ANON_KEY").isBlank()) {
    logger.warn(
        "Supabase configuration is missing or using placeholder values. Add SUPABASE_URL and SUPABASE_ANON_KEY to " +
            "local.properties (git-ignored) or Gradle properties to connect to a live Supabase instance. Never use a service-role key here."
    )
}

android {
    namespace = "com.aven.core.network"
    compileSdk = 34

    defaultConfig {
        minSdk = 26

        buildConfigField("String", "SUPABASE_URL", buildConfigString(supabaseUrl))
        buildConfigField("String", "SUPABASE_ANON_KEY", buildConfigString(supabaseAnonKey))
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(projects.core.common)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)

    implementation(libs.supabase.gotrue)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.realtime)
    implementation(libs.supabase.storage)
    // OkHttp engine (not CIO): CIO timed out on real-device carrier TLS
    // paths ("Could not reach the server" on sign-in) while ping/DNS and
    // the same host from PC worked. OkHttp uses the platform TLS stack.
    api(libs.ktor.client.okhttp)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
}

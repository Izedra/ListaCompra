import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Servidor de sincronización (Supabase). Se lee de local.properties
// (supabase.url / supabase.key) o de las variables SUPABASE_URL / SUPABASE_KEY.
// Si falta, la app compila igual y funciona sin compartir.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun syncConfig(prop: String, env: String): String =
    localProps.getProperty(prop) ?: System.getenv(env) ?: ""

android {
    namespace = "com.izedra.listacompra"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.izedra.listacompra"
        minSdk = 34
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"

        buildConfigField("String", "SUPABASE_URL", "\"${syncConfig("supabase.url", "SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${syncConfig("supabase.key", "SUPABASE_KEY")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

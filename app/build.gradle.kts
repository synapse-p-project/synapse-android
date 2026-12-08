import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Server address and app key for synapse-backend. Set them in local.properties (not committed):
//   synapse.apiUrl=http://<EC2 address>      (emulator → this PC's backend: http://10.0.2.2:4000)
//   synapse.appKey=<APP_API_KEY in the server .env>
// When either is empty, the app runs without sending anything to the server.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun synapseSetting(name: String): String =
    (localProperties.getProperty(name) ?: providers.gradleProperty(name).orNull).orEmpty().trim()
        .replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.example.synapse"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.synapse"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SYNAPSE_API_URL", "\"${synapseSetting("synapse.apiUrl")}\"")
        buildConfigField("String", "SYNAPSE_APP_KEY", "\"${synapseSetting("synapse.appKey")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

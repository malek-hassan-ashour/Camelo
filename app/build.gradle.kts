import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Release signing comes from environment variables or an untracked keystore.properties
// at the repo root. Nothing secret is ever committed, and debug builds use the
// Android Gradle plugin's own debug keystore, so a clean clone builds with no setup.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun signingValue(envName: String, propertyName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

val releaseKeystorePath = signingValue("CAMELO_KEYSTORE_PATH", "storeFile")
val releaseKeystorePassword = signingValue("CAMELO_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("CAMELO_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("CAMELO_KEY_PASSWORD", "keyPassword")
val releaseSigningReady = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { it != null }

val releaseBuildRequested = gradle.startParameter.taskNames.any { requested ->
    val task = requested.substringAfterLast(':').lowercase()
    task.contains("release") || task.startsWith("bundle")
}

if (releaseBuildRequested && !releaseSigningReady) {
    throw GradleException(
        """
        Release signing is not configured, so this release build cannot be signed.

        Set these as environment variables, or as entries in ${keystorePropertiesFile.path}
        (that file is gitignored - never commit a keystore or a password):

          storeFile      or  CAMELO_KEYSTORE_PATH       absolute path to your .jks / .keystore
          storePassword  or  CAMELO_KEYSTORE_PASSWORD
          keyAlias       or  CAMELO_KEY_ALIAS
          keyPassword    or  CAMELO_KEY_PASSWORD

        Debug builds need none of this: ./gradlew assembleDebug works on a clean clone.
        """.trimIndent(),
    )
}

android {
    namespace = "com.camelo.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.camelo.browser"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseSigningReady) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Signed with the Android Gradle plugin's default debug keystore.
        }
        release {
            isMinifyEnabled = false
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.jsoup)
    implementation(libs.readability4j) {
        exclude(group = "org.jsoup", module = "jsoup")
    }
    implementation(libs.rssparser)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.common)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}

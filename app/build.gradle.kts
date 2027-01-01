import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.gust4av033.appcopilotomoto"
    compileSdk = 36

    val placeSearchWorkerUrl = providers.gradleProperty("placeSearchWorkerUrl")
        .orElse("https://app-copiloto-place-search.copiloto-moto-sv.workers.dev")
        .get()

    defaultConfig {
        applicationId = "com.gust4av033.appcopilotomoto"
        minSdk = 26
        targetSdk = 36
        versionCode = 26
        versionName = "1.2.1-rc5"
        testInstrumentationRunner = "com.gust4av033.appcopilotomoto.ModelCompatibilityInstrumentation"
        buildConfigField("String", "PLACE_SEARCH_ENDPOINT", "\"$placeSearchWorkerUrl\"")
        buildConfigField("String", "PLACE_SEARCH_PROVIDER_MODE", "\"geoapify_worker\"")
        buildConfigField("boolean", "PLACE_SEARCH_CONFIGURATION_EDITABLE", "false")
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
            buildConfigField("int", "MIN_SUPPORTED_SDK", "26")
            buildConfigField("boolean", "IS_PLAYSTORE_BUILD", "false")
            buildConfigField("boolean", "ALLOW_ACCESSIBILITY_WAZE", "true")
            buildConfigField("boolean", "ALLOW_DIRECT_CALL", "true")
        }
        create("playstore") {
            dimension = "distribution"
            // On-device SpeechRecognizer and headset routing require Android 12.
            minSdk = 31
            buildConfigField("int", "MIN_SUPPORTED_SDK", "31")
            buildConfigField("boolean", "IS_PLAYSTORE_BUILD", "true")
            buildConfigField("boolean", "ALLOW_ACCESSIBILITY_WAZE", "false")
            buildConfigField("boolean", "ALLOW_DIRECT_CALL", "false")
        }
    }

    val signingProperties = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use(::load)
    }
    fun signingValue(property: String, environment: String): String? =
        signingProperties.getProperty(property)?.takeIf(String::isNotBlank)
            ?: System.getenv(environment)?.takeIf(String::isNotBlank)
    val signingFile = signingValue("storeFile", "APP_SIGNING_STORE_FILE")
    signingConfigs {
        if (signingFile != null) create("release") {
            storeFile = rootProject.file(signingFile)
            storePassword = signingValue("storePassword", "APP_SIGNING_STORE_PASSWORD")
            keyAlias = signingValue("keyAlias", "APP_SIGNING_KEY_ALIAS")
            keyPassword = signingValue("keyPassword", "APP_SIGNING_KEY_PASSWORD")
        }
    }

    val isolatedMotoPreview = providers.gradleProperty("miMotoPreviewIsolation").orNull == "true"

    buildTypes {
        getByName("debug") {
            buildConfigField("boolean", "SHOW_DIAGNOSTICS_BY_DEFAULT", "true")
        }
        getByName("release") {
            buildConfigField("boolean", "SHOW_DIAGNOSTICS_BY_DEFAULT", "false")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingFile != null) signingConfig = signingConfigs.getByName("release")
        }
        create("fieldTest") {
            initWith(getByName("debug"))
            buildConfigField("boolean", "SHOW_DIAGNOSTICS_BY_DEFAULT", "true")
            buildConfigField("boolean", "PLACE_SEARCH_CONFIGURATION_EDITABLE", "true")
            applicationIdSuffix = if (isolatedMotoPreview) ".pruebas.mimoto" else ".pruebas"
            versionNameSuffix = if (isolatedMotoPreview) "-mimoto3d" else "-campo"
            matchingFallbacks += listOf("debug")
            resValue("string", "app_name", if (isolatedMotoPreview) "APP · Mi Moto 3D" else "APP · Campo F2")
            resValue("string", "media_access_service_label", if (isolatedMotoPreview) "APP · Mi Moto 3D · controles del reproductor" else "APP · Campo F2 · controles del reproductor")
        }
        create("candidate") {
            initWith(getByName("release"))
            applicationIdSuffix = ".candidato"
            versionNameSuffix = "-interno"
            matchingFallbacks += listOf("release")
            resValue("string", "app_name", "APP · Candidato Play")
            resValue("string", "media_access_service_label", "APP · Candidato Play · controles del reproductor")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Device smoke tests target a separate, release-optimized copy and preserve existing installs.
    testBuildType = providers.gradleProperty("testBuildType").orElse("candidate").get().also {
        require(it in setOf("candidate", "fieldTest"))
    }
    testOptions { unitTests.isIncludeAndroidResources = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.maplibre)
    implementation(libs.okhttp)
    implementation(libs.valhalla.mobile)
    add("fieldTestImplementation", "com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    implementation("com.github.msnilsen:openwakeword-android:0.1.2")
    // The wrapper requests 1.17.1, whose 64-bit ELF libraries are only 4 KB aligned.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.23.2")
    debugImplementation(libs.compose.ui.tooling)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation(platform(libs.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}



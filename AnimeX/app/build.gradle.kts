import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val localProps =
    Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }

fun secret(
    env: String,
    prop: String,
): String = (System.getenv(env) ?: localProps.getProperty(prop) ?: "").trim()

val secretSalt = "com.uwu.animex:v1"

fun mask(value: String): String {
    val key = secretSalt.toByteArray(Charsets.UTF_8)
    return value
        .toByteArray(Charsets.UTF_8)
        .mapIndexed { i, b -> "%02x".format((b.toInt() xor key[i % key.size].toInt()) and 0xff) }
        .joinToString("")
}

val isReleaseBuild = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
val hasReleaseKeystore =
    System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() }?.let { file(it).exists() } == true

if (isReleaseBuild && !hasReleaseKeystore && System.getenv("REQUIRE_RELEASE_KEYSTORE") == "true") {
    throw GradleException(
        "REQUIRE_RELEASE_KEYSTORE=true tetapi KEYSTORE_FILE tidak ada. " +
            "Build rilis dibatalkan agar APK debug-signed tidak terbit sebagai rilis resmi.",
    )
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val appName = "AnimeX"
val appVersion = "1.2.3"
val appVersionCode = 43

android {
    namespace = "com.uwu.animex"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.uwu.animex"
        minSdk = 24
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersion

        buildConfigField(
            "String",
            "DEFAULT_ACCOUNT_USER",
            "\"${mask(secret("ANIMEIN_DEFAULT_USER", "animein.default.user"))}\"",
        )
        buildConfigField(
            "String",
            "DEFAULT_ACCOUNT_PASS",
            "\"${mask(secret("ANIMEIN_DEFAULT_PASS", "animein.default.pass"))}\"",
        )

        externalNativeBuild {
            cmake {
                arguments +=
                    listOf(
                        "-DANIMEX_MASKED_SECRET_MY_ANIME_LIST=${mask(secret("MAL_KEY", "mal.key"))}",
                        "-DANIMEX_MASKED_SECRET_ANILIST=${mask(secret("ANILIST_KEY", "anilist.key"))}",
                        "-DANIMEX_MASKED_SECRET_API_GATE=${mask(secret("API_GATE_URL", "api.gate"))}",
                    )
            }
        }

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = System.getenv("KEYSTORE_FILE")?.let { file(it) }
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName(if (hasReleaseKeystore) "release" else "debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    splits {
        abi {
            isEnable = isReleaseBuild
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86_64")
            isUniversalApk = true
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
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

base {
    archivesName.set("$appName-$appVersion")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3:1.6.0-alpha02")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:5.5.1")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.android.gms:play-services-base:18.11.1")
    implementation("com.materialkolor:material-kolor-material3:6.1.0")
    implementation("com.eygraber:compose-placeholder-material3:1.0.12")
    implementation("com.materialkolor:material-kolor-palette:6.1.0")
    implementation("top.yukonga.miuix.kmp:miuix-material:0.9.5-rc01")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.5-rc01")
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc01")
    implementation("top.yukonga.miuix.kmp:miuix-nav:0.9.5-rc01")
    implementation("top.yukonga.miuix.kmp:miuix-squircle:0.9.5-rc01")

    val room = "2.8.5"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    testImplementation("junit:junit:4.13.2")
}

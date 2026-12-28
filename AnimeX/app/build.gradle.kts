import java.security.SecureRandom
import java.util.Base64
import java.util.Properties
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.apollo)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

if (file("google-services.json").exists()) {
    apply(
        plugin = libs.plugins.google.services
            .get()
            .pluginId,
    )
}

val appName = "AnimeX"
val appVersion = "1.2.7"
val appVersionCode = 47
val supportedAbis = listOf("armeabi-v7a", "arm64-v8a", "x86_64")

val localProps =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
    }

val secretSalt = "com.uwu.animex:v1"

fun secret(
    env: String,
    prop: String,
): String = (System.getenv(env) ?: localProps.getProperty(prop) ?: "").trim()

fun mask(value: String): String {
    val key = secretSalt.toByteArray(Charsets.UTF_8)
    return value
        .toByteArray(Charsets.UTF_8)
        .mapIndexed { i, b -> "%02x".format((b.toInt() xor key[i % key.size].toInt()) and 0xff) }
        .joinToString("")
}

fun encryptAdminVault(
    projectId: String,
    saRaw: String,
    code: String,
): String {
    if (projectId.isBlank() || saRaw.isBlank() || code.isBlank()) return ""
    val trimmedSa = saRaw.trim()
    val saJson =
        if (trimmedSa.startsWith("{")) {
            trimmedSa
        } else {
            String(Base64.getMimeDecoder().decode(trimmedSa), Charsets.UTF_8).trim()
        }
    if (!saJson.startsWith("{")) return ""
    val plain = "${projectId.trim()}\n$saJson".toByteArray(Charsets.UTF_8)
    val rng = SecureRandom()
    val salt = ByteArray(16).also(rng::nextBytes)
    val iv = ByteArray(12).also(rng::nextBytes)
    val spec = PBEKeySpec(code.trim().toCharArray(), salt, 120_000, 256)
    val keyBytes =
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
    val encrypted = cipher.doFinal(plain)
    val enc = Base64.getEncoder()
    return "v1:${enc.encodeToString(salt)}:${enc.encodeToString(iv)}:${enc.encodeToString(encrypted)}"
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

android {
    namespace = "com.uwu.animex"
    compileSdk {
        version =
            release(37) {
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
        val adminFcmVault =
            encryptAdminVault(
                projectId = secret("FCM_PROJECT_ID", "fcm.project.id"),
                saRaw = secret("FCM_SERVICE_ACCOUNT_JSON", "fcm.service.account.json"),
                code = secret("ADMIN_NOTIFY_CODE", "admin.notify.code"),
            )
        buildConfigField(
            "String",
            "ADMIN_FCM_VAULT",
            "\"$adminFcmVault\"",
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
            abiFilters += supportedAbis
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
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    splits {
        abi {
            isEnable = isReleaseBuild
            reset()
            include(*supportedAbis.toTypedArray())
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

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

base {
    archivesName.set("$appName-$appVersion")
}

apollo {
    service("anilist") {
        packageName.set("com.uwu.animex.graphql")
        generateKotlinModels.set(true)
        plugin(
            "com.apollographql.cache:normalized-cache-apollo-compiler-plugin:" +
                libs.versions.apolloCache.get(),
        )
        pluginArgument("com.apollographql.cache.packageName", packageName.get())
        mapScalar("Json", "kotlin.Any", "com.apollographql.apollo.api.AnyAdapter")
        mapScalar("CountryCode", "kotlin.String", "com.apollographql.apollo.api.StringAdapter")
        mapScalar("FuzzyDateInt", "kotlin.Int", "com.apollographql.apollo.api.IntAdapter")
    }
    service("animethemes") {
        packageName.set("com.uwu.animex.graphql.animethemes")
        srcDir("src/main/graphql-animethemes")
        generateKotlinModels.set(true)
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.documentfile)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    // Lifecycle & Work
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.work.runtime.ktx)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Kotlinx
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.core)

    // Networking, Image & JSON
    implementation(libs.apollo.runtime)
    implementation(libs.apollo.cache)
    implementation(libs.apollo.cache.sqlite)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.gif)
    implementation(libs.coil.svg)
    implementation(libs.okhttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.gson)

    // Media3
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.session)

    // Firebase & Google Play Services
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.play.services.base)

    // UI & Third-Party
    implementation(libs.material.kolor.material3)
    implementation(libs.material.kolor.palette)
    implementation(libs.compose.placeholder.material3)
    implementation(libs.miuix.material)
    implementation(libs.miuix.blur.android)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.squircle)
    implementation(libs.solar.icons.bold.duotone)
    implementation(libs.solar.icons.line.duotone)

    // Testing
    testImplementation(libs.junit)
}

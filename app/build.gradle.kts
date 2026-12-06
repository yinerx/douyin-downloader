import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(property: String, env: String): String? {
    val fromEnv = System.getenv(env)?.takeIf { it.isNotBlank() }
    if (fromEnv != null) return fromEnv
    return keystoreProperties.getProperty(property)?.takeIf { it.isNotBlank() }
}

android {
    namespace = "com.yiner.videodownloader"
    compileSdk = 35
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = "com.yiner.videodownloader"
        minSdk = 26
        targetSdk = 35
        versionCode = 18
        versionName = "1.3.0"
        val updateUrl = (project.findProperty("updateManifestUrl") as String?)
            ?: "https://github.com/yinerx/douyin-downloader/releases/latest/download/latest.json"
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        create("stable") {
            // The release key is a PKCS12 store. Never leave this unset on the release build type.
            storeType = signingValue("storeType", "KEYSTORE_TYPE") ?: "pkcs12"
            val path = signingValue("storeFile", "KEYSTORE_FILE")
            if (path != null) {
                storeFile = rootProject.file(path)
                storePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // 和正式版 1.3.0 并排安装。release 不加后缀。
            applicationIdSuffix = ".nsh"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stable")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/nshTrust"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.configureEach {
    if (name == "validateSigningRelease") {
        doFirst {
            val stable = android.signingConfigs.getByName("stable")
            val store = stable.storeFile
            val missing = store == null || !store.exists() ||
                stable.storePassword.isNullOrBlank() ||
                stable.keyAlias.isNullOrBlank() ||
                stable.keyPassword.isNullOrBlank()
            if (missing) {
                throw GradleException(
                    "Release builds require the PKCS12 signing key (KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD). They do not fall back to the debug key.",
                )
            }
        }
    }
}

dependencies {
    implementation(project(":parser"))

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation(files(rootProject.file(".nsh-cache/v0.8.1/embed/nsh-dev.aar")))
    releaseImplementation(files(rootProject.file(".nsh-cache/v0.8.1/embed/nsh.aar")))

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}

val nshBin = rootProject.file(".nsh-cache/v0.8.1/nsh/bin/nsh")

tasks.register<Exec>("fetchNsh") {
    commandLine("bash", rootProject.file("scripts/fetch-nsh.sh").absolutePath)
}

tasks.register<Exec>("buildNshBundle") {
    dependsOn("fetchNsh")
    workingDir = rootProject.projectDir
    commandLine(nshBin.absolutePath, "build", "ui/App.tsx", "--release", "--out", "app/src/main/assets/nsh")
}

tasks.register<Exec>("nshTest") {
    dependsOn("fetchNsh")
    workingDir = rootProject.projectDir
    commandLine(nshBin.absolutePath, "test", "ui")
}

tasks.register<Exec>("publishNshPackage") {
    dependsOn("fetchNsh")
    commandLine("bash", rootProject.file("scripts/publish-nsh-spike.sh").absolutePath)
}

tasks.register("pinNshRoot") {
    dependsOn("publishNshPackage")
    doLast {
        val rootPub = rootProject.file(".nsh-cache/v0.8.1/keys/root.pub")
        val out = layout.buildDirectory.dir("generated/nshTrust/nsh-trust").get().asFile
        out.mkdirs()
        rootPub.copyTo(out.resolve("root.pub"), overwrite = true)
    }
}

tasks.named("preBuild").configure {
    dependsOn("buildNshBundle", "pinNshRoot")
}

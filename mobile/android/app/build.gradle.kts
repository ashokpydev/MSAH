import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Development backend for debug builds:
//  - emulator:          http://10.0.2.2:8000 (default)
//  - phone over USB:    `adb reverse tcp:8000 tcp:8000`, -PbackendBaseUrl=http://127.0.0.1:8000
//  - phone over Wi-Fi:  scripts/lan-gateway.ps1, then
//                       -PbackendBaseUrl=https://<LAN IP>:8443 -PbackendCa=dev-ca/lan-root.crt
// Release builds have no backend until a production endpoint is approved.
val developmentBackend: String = providers.gradleProperty("backendBaseUrl")
    .getOrElse("http://10.0.2.2:8000")
val developmentBackendCa: File? = providers.gradleProperty("backendCa").orNull
    ?.let { rootProject.file(it) }
    ?.also { require(it.isFile) { "backendCa file not found: $it" } }

android {
    namespace = "org.example.mobile"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "org.example.mobile"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Two products from one codebase:
    //  - online: every feature; account features use the server, and the user can still
    //    choose Offline mode in Settings.
    //  - offline: no INTERNET permission at all (removed in src/offline/AndroidManifest.xml),
    //    so Android itself blocks network use; account features are absent.
    flavorDimensions += "network"
    productFlavors {
        create("online") {
            dimension = "network"
            isDefault = true
            buildConfigField("boolean", "OFFLINE_ONLY", "false")
        }
        create("offline") {
            dimension = "network"
            applicationIdSuffix = ".offline"
            versionNameSuffix = "-offline"
            buildConfigField("boolean", "OFFLINE_ONLY", "true")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "BACKEND_BASE_URL", "\"$developmentBackend\"")
        }
        release {
            buildConfigField("String", "BACKEND_BASE_URL", "\"\"")
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = false
    }
}

/**
 * Debug-only network security config, generated from the development backend address.
 * Plain HTTP is allowed only to the emulator host and adb-reverse loopback. A LAN backend
 * must use HTTPS; its development CA (if given) is trusted for that one address only.
 * Release builds use src/main's config: no cleartext and system CAs only.
 */
abstract class DevNetworkSecurityConfigTask : DefaultTask() {
    @get:Input
    abstract val backendBaseUrl: Property<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val caFile: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val uri = URI(backendBaseUrl.get())
        val host = uri.host ?: throw GradleException("backendBaseUrl has no host: ${backendBaseUrl.get()}")
        val loopback = setOf("10.0.2.2", "127.0.0.1")
        if (uri.scheme != "https" && host !in loopback) {
            throw GradleException(
                "Plain HTTP is allowed only for 10.0.2.2 (emulator) and 127.0.0.1 (adb reverse). " +
                    "Serve $host over HTTPS with scripts/lan-gateway.ps1.",
            )
        }
        val out = outputDirectory.get().asFile
        out.deleteRecursively()
        File(out, "xml").mkdirs()
        val ca = caFile.files.firstOrNull()
        val trusted = if (ca != null && host !in loopback) {
            File(out, "raw").mkdirs()
            ca.copyTo(File(out, "raw/dev_backend_ca.crt"), overwrite = true)
            """
    <!-- Development LAN gateway: its local CA is trusted for this address only. -->
    <domain-config cleartextTrafficPermitted="false">
        <domain includeSubdomains="false">$host</domain>
        <trust-anchors>
            <certificates src="@raw/dev_backend_ca" />
        </trust-anchors>
    </domain-config>"""
        } else {
            ""
        }
        File(out, "xml/network_security_config.xml").writeText(
            """<?xml version="1.0" encoding="utf-8"?>
<!-- Generated for debug builds by generateDevNetworkSecurityConfig. Do not edit. -->
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />
    <domain-config cleartextTrafficPermitted="true">
        <domain includeSubdomains="false">10.0.2.2</domain>
        <domain includeSubdomains="false">127.0.0.1</domain>
    </domain-config>$trusted
</network-security-config>
""",
        )
    }
}

val devNetworkSecurityConfig = tasks.register<DevNetworkSecurityConfigTask>("generateDevNetworkSecurityConfig") {
    backendBaseUrl.set(developmentBackend)
    developmentBackendCa?.let { caFile.from(it) }
}

androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(
            devNetworkSecurityConfig,
            DevNetworkSecurityConfigTask::outputDirectory,
        )
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    // QR scanning (SRS 5.4): camera via CameraX, decoding with ZXing core (Apache-2.0),
    // entirely on the phone with no telemetry or network use.
    val cameraX = "1.6.2"
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    implementation("com.google.zxing:core:3.5.4")
    // Self-hosted push alerts (Apache-2.0), online version only: works with any UnifiedPush
    // distributor such as ntfy, instead of Firebase Cloud Messaging.
    "onlineImplementation"("org.unifiedpush.android:connector:3.3.6")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    // Matches the kotlinx-coroutines version already resolved through AndroidX (1.9.0).
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

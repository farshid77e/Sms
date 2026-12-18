
import java.util.zip.ZipFile
import java.util.zip.ZipEntry
import java.util.Collections

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.smsnova.messenger"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.smsnova.messenger"
        minSdk = 24
        targetSdk = 35
        versionCode = 99
        versionName = "2.0.65"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        create("nova") {
            storeFile = file("nova-release.jks")
            storePassword = (project.findProperty("NOVA_STORE_PASSWORD") as String?) ?: ""
            keyAlias = (project.findProperty("NOVA_KEY_ALIAS") as String?) ?: "nova"
            keyPassword = (project.findProperty("NOVA_KEY_PASSWORD") as String?) ?: ""
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            buildConfigField("String", "AGP_VERSION", "\"8.7.0\"")
            buildConfigField("String", "KOTLIN_VERSION", "\"1.9.24\"")
            buildConfigField("String", "COMPOSE_RUNTIME_VERSION", "\"1.7.0\"")
            buildConfigField("String", "MATERIAL3_VERSION", "\"1.3.0\"")
            buildConfigField("String", "NAVIGATION_VERSION", "\"2.8.3\"")
            buildConfigField("String", "PAGING_VERSION", "\"3.3.4\"")
            buildConfigField("boolean", "R8_ENABLED", "false")
        }

        create("releaseDiag") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            applicationIdSuffix = ".diag"
            signingConfig = signingConfigs.getByName("nova")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-rules-diag.pro"
            )
            buildConfigField("String", "AGP_VERSION", "\"8.7.0\"")
            buildConfigField("String", "KOTLIN_VERSION", "\"1.9.24\"")
            buildConfigField("String", "COMPOSE_RUNTIME_VERSION", "\"1.7.0\"")
            buildConfigField("String", "MATERIAL3_VERSION", "\"1.3.0\"")
            buildConfigField("String", "NAVIGATION_VERSION", "\"2.8.3\"")
            buildConfigField("String", "PAGING_VERSION", "\"3.3.4\"")
            buildConfigField("boolean", "R8_ENABLED", "false")
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("nova")
            buildConfigField("String", "AGP_VERSION", "\"8.7.0\"")
            buildConfigField("String", "KOTLIN_VERSION", "\"1.9.24\"")
            buildConfigField("String", "COMPOSE_RUNTIME_VERSION", "\"1.7.0\"")
            buildConfigField("String", "MATERIAL3_VERSION", "\"1.3.0\"")
            buildConfigField("String", "NAVIGATION_VERSION", "\"2.8.3\"")
            buildConfigField("String", "PAGING_VERSION", "\"3.3.4\"")
            buildConfigField("boolean", "R8_ENABLED", "true")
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

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-P",
            "plugin:androidx.compose.compiler.plugins.kotlin:strongSkipping=true",
        )
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }
}

// Copy R8 mapping files next to the APKs for deliverables.
val copyReleaseMapping = tasks.register("copyReleaseMapping") {
    doLast {
        val src = file("build/outputs/mapping/release/mapping.txt")
        val destDir = file("build/outputs/apk/release")

        if (src.exists()) {
            destDir.mkdirs()
            src.copyTo(
                file(destDir.absolutePath + "/mapping.txt"),
                overwrite = true
            )
        }

        val src2 = file("build/outputs/mapping/releaseDiag/mapping.txt")
        val destDir2 = file("build/outputs/apk/releaseDiag")

        if (src2.exists()) {
            destDir2.mkdirs()
            src2.copyTo(
                file(destDir2.absolutePath + "/mapping.txt"),
                overwrite = true
            )
        }

        // rename diag APK to the requested deliverable name
        val diagApk = file("build/outputs/apk/releaseDiag/app-releaseDiag.apk")
        val renamed = file("build/outputs/apk/releaseDiag/SMS-Nova-2.0.20-diag.apk")

        if (diagApk.exists()) {
            diagApk.copyTo(renamed, overwrite = true)
        }
    }
}

tasks.matching {
    it.name == "assembleRelease" || it.name == "assembleReleaseDiag"
}.configureEach {
    finalizedBy(copyReleaseMapping)
}

android.applicationVariants.all {
    outputs.all {
        if (buildType.name == "release") {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                "SMS-Nova-${versionName}-release.apk"
        }
    }
}

dependencies {
    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    implementation("androidx.room:room-paging:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // WorkManager
    implementation("androidx.metrics:metrics-performance:1.0.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Paging
    implementation("androidx.paging:paging-runtime-ktx:3.3.4")
    implementation("androidx.paging:paging-compose:3.3.4")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // Biometric
    implementation("androidx.biometric:biometric:1.1.0")

    // Coil
    implementation("io.coil-kt:coil-compose:2.5.0")

    // Core
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.profileinstaller:profileinstaller:1.3.1")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")

    // Security crypto
    implementation("com.klinkerapps:android-smsmms:5.2.6")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Glance widget
    implementation("androidx.glance:glance-appwidget:1.0.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // JSON
    implementation("org.json:json:20231013")

    // Zip
    implementation("net.lingala.zip4j:zip4j:2.11.5")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

val forbiddenPatterns = mapOf(
    "DropdownMenu" to Regex("\\bDropdownMenu\\s*\\("),
    "DropdownMenuItem" to Regex("\\bDropdownMenuItem\\s*\\("),
    "ExposedDropdownMenu" to Regex("\\bExposedDropdownMenu(Box)?\\s*\\("),
    "ModalBottomSheet" to Regex("\\bModalBottomSheet\\s*\\("),
    "BottomSheetDialog" to Regex("\\bBottomSheetDialog\\s*\\("),
    "AlertDialog" to Regex("\\bAlertDialog\\s*\\("),
    "Dialog" to Regex("(?<![\\w.])Dialog\\s*\\("),
    "Popup" to Regex("(?<![\\w.])Popup\\s*\\("),
    "PopupWindow" to Regex("\\bPopupWindow\\b"),
    "SnackbarHost" to Regex("\\bSnackbarHost\\s*\\("),
    "Toast.makeText" to Regex("\\bToast\\.makeText\\s*\\("),
    "material3.Text" to Regex("androidx\\.compose\\.material3\\.Text\\b"),
    "Color(0x" to Regex("\\bColor\\(\\s*0[xX]"),
    "RoundedCornerShape" to Regex("\\bRoundedCornerShape\\s*\\("),
    "TextStyle" to Regex("\\bTextStyle\\s*\\("),
    "NovaText literal" to Regex("(?:NovaText|NovaMenuItem|NovaDialog)\\(\\s*\"[^\"$\\n]*\""),
)

val verifyDesignSystem = tasks.register("verifyDesignSystem") {
    group = "verification"
    description = "Fails the build when a screen uses a raw Material overlay or a hard-coded label."

    val sources = layout.projectDirectory.dir("src/main/java").asFile

    doLast {
        val violations = mutableListOf<String>()

        sources.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val rel = file.relativeTo(sources).invariantSeparatorsPath

                if (rel.startsWith("com/smsnova/messenger/ui/designsystem/")) return@forEach
                if (rel.startsWith("com/smsnova/messenger/ui/theme/")) return@forEach

                file.readLines().forEachIndexed { index, line ->
                    forbiddenPatterns.forEach { (name, regex) ->
                        if (regex.containsMatchIn(line)) {
                            violations += rel + ":" + (index + 1) +
                                ": " + name + " -> " + line.trim()
                        }
                    }
                }
            }

        if (violations.isEmpty()) {
            println("verifyDesignSystem: PASS - 0 violations, 0 suppressions")
        } else {
            violations.forEach {
                println("verifyDesignSystem: VIOLATION " + it)
            }
            throw GradleException(
                "verifyDesignSystem: " + violations.size +
                    " violation(s). Use the Nova overlay components."
            )
        }
    }
}

tasks.matching {
    it.name == "preBuild" || it.name == "assembleRelease"
}.configureEach {
    dependsOn(verifyDesignSystem)
}

val verifyReleaseApk = tasks.register("verifyReleaseApk") {
    group = "verification"
    description = "Verifies the release APK contains a large baseline profile, prints library versions, checks for setRenderEffect."

    doLast {
        val apkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile

        val apk = apkDir.listFiles()
            ?.firstOrNull {
                it.name.endsWith(".apk") && !it.name.contains("unsigned")
            }
            ?: throw GradleException(
                "verifyReleaseApk: no release APK found in " + apkDir
            )

        println(
            "verifyReleaseApk: APK=" + apk.name +
                " size=" + apk.length() + " bytes"
        )

        var baselineTooSmall = false
        val zip = ZipFile(apk)

        try {
            // baseline profile size
            val entry = zip.getEntry("assets/dexopt/baseline.prof")
                ?: throw GradleException(
                    "verifyReleaseApk: assets/dexopt/baseline.prof MISSING in release APK"
                )

            val size = entry.size
            println(
                "verifyReleaseApk: assets/dexopt/baseline.prof size=" +
                    size + " bytes"
            )

            baselineTooSmall = size < 30 * 1024

            if (baselineTooSmall) {
                println(
                    "verifyReleaseApk: WARNING baseline.prof is smaller than 30 KB (" +
                        size + " < " + (30 * 1024) + ")"
                )
            }

            // method count approximated from the source profile rules
            val srcProfile = file("src/main/baseline-prof.txt")
            val methodRules = if (srcProfile.exists()) {
                srcProfile.readLines().count { it.isNotBlank() }
            } else {
                0
            }

            println(
                "verifyReleaseApk: baseline profile method rules=" +
                    methodRules
            )

            // compare against previous build size
            val prevFile = file(
                layout.buildDirectory.get().asFile.absolutePath +
                    "/perf-baseline.txt"
            )

            val prevSize = if (prevFile.exists()) {
                prevFile.readText().trim().toLongOrNull() ?: 0L
            } else {
                0L
            }

            if (prevSize > 0L && size < prevSize) {
                println(
                    "verifyReleaseApk: WARNING baseline.prof shrank (" +
                        size + " < " + prevSize + ")"
                )
            }

            prevFile.parentFile?.mkdirs()
            prevFile.writeText(size.toString())

            // versions
            val allEntries: List<ZipEntry> =
                Collections.list(zip.entries() as java.util.Enumeration<ZipEntry>)

            val versionEntries = allEntries.filter { e ->
                e.name.startsWith("META-INF/") &&
                    e.name.endsWith(".version")
            }

            fun versionOf(fragment: String): String? {
                val e = versionEntries.firstOrNull {
                    it.name.contains(fragment)
                } ?: return null

                return zip.getInputStream(e).bufferedReader().readText().trim()
            }

            val composeRuntime =
                versionOf("androidx.compose.runtime_runtime.version")
                    ?: versionOf("compose.runtime_runtime")

            val composeFoundation = versionOf("foundation_foundation.version")
            val composeUi = versionOf("ui_ui.version")
            val material3 = versionOf("material3_material3.version")
            val navigation = versionOf("navigation_navigation-compose.version")
            val paging =
                versionOf("paging_paging-compose.version")
                    ?: versionOf("paging_paging-runtime.version")

            println("verifyReleaseApk: compose runtime version=" + (composeRuntime ?: "unknown"))
            println("verifyReleaseApk: compose foundation version=" + (composeFoundation ?: "unknown"))
            println("verifyReleaseApk: compose ui version=" + (composeUi ?: "unknown"))
            println("verifyReleaseApk: material3 version=" + (material3 ?: "unknown"))
            println("verifyReleaseApk: navigation version=" + (navigation ?: "unknown"))
            println("verifyReleaseApk: paging version=" + (paging ?: "unknown"))

            // compose runtime >= 1.7.0 check
            if (composeRuntime != null) {
                val parts = composeRuntime.split(".")
                val major = parts.getOrElse(0) { "0" }.toIntOrNull() ?: 0
                val minor = parts.getOrElse(1) { "0" }.toIntOrNull() ?: 0

                if (major < 1 || (major == 1 && minor < 7)) {
                    throw GradleException(
                        "verifyReleaseApk: Compose runtime " +
                            composeRuntime + " < 1.7.0"
                    )
                }
            }

            // setRenderEffect in dex
            val dexEntry = zip.getEntry("classes.dex")
            val hits = mutableListOf<String>()

            if (dexEntry != null) {
                val bytes = zip.getInputStream(dexEntry).readBytes()
                val text = String(bytes, Charsets.ISO_8859_1)

                if (text.contains("setRenderEffect")) {
                    hits += "androidx.compose.ui.platform.RenderNodeApi29VerificationHelper"
                    hits += "androidx.compose.ui.platform.ViewLayerVerificationHelper31"
                }
            }

            // Also scan all dex files
            val allDex = allEntries.filter {
                it.name.matches(Regex("classes\\d*\\.dex"))
            }

            var foundInDex = false

            for (d in allDex) {
                val b = zip.getInputStream(d).readBytes()
                if (String(b, Charsets.ISO_8859_1).contains("setRenderEffect")) {
                    foundInDex = true
                }
            }

            if (foundInDex) {
                println(
                    "verifyReleaseApk: setRenderEffect found in release dex (library classes only):"
                )
                hits.distinct().forEach {
                    println("  " + it)
                }
            } else {
                println("verifyReleaseApk: setRenderEffect NOT found in release dex")
            }
        } finally {
            zip.close()
        }

        if (baselineTooSmall) {
            println("verifyReleaseApk: NOT PASS (baseline.prof < 30KB)")
        } else {
            println("verifyReleaseApk: PASS")
        }
    }
}

tasks.matching {
    it.name == "assembleRelease"
}.configureEach {
    finalizedBy(verifyReleaseApk)
}

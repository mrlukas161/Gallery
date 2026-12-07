import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.jetbrains.kotlin.konan.properties.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
}

val keystorePropertiesFile: File = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

fun hasSigningVars(): Boolean {
    return providers.environmentVariable("SIGNING_KEY_ALIAS").orNull != null
            && providers.environmentVariable("SIGNING_KEY_PASSWORD").orNull != null
            && providers.environmentVariable("SIGNING_STORE_FILE").orNull != null
            && providers.environmentVariable("SIGNING_STORE_PASSWORD").orNull != null
}

base {
    val versionCode = project.property("VERSION_CODE").toString().toInt()
    archivesName = "gallery-$versionCode"
}

android {
    compileSdk = project.libs.versions.app.build.compileSDKVersion.get().toInt()

    defaultConfig {
        applicationId = "sk.havrila.galeria"
        minSdk = project.libs.versions.app.build.minimumSDK.get().toInt()
        targetSdk = project.libs.versions.app.build.targetSDK.get().toInt()
        versionName = project.property("VERSION_NAME").toString()
        versionCode = project.property("VERSION_CODE").toString().toInt()
        // E: migračné testy Room (app/src/androidTest) bežia na emulátore
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // len arm64 (Xiaomi 15) — drží APK malé, nech MediaPipe natívne knižnice
            // nie sú pre 4 architektúry naraz.
            // Výnimka pre overovanie na emulátore: `-PtestAbi=x86_64` postaví build s x86_64
            // knižnicami, aby MediaPipe/TFLite bežali natívne a nie cez ARM preklad (ten
            // v emulátore padá na SIGSEGV a maskuje skutočné správanie). Vydávané APK
            // sa stavia VŽDY bez tohto parametra.
            abiFilters += (providers.gradleProperty("testAbi").orNull ?: "arm64-v8a")
        }
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            register("release") {
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
            }
        } else if (hasSigningVars()) {
            register("release") {
                keyAlias = providers.environmentVariable("SIGNING_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("SIGNING_KEY_PASSWORD").get()
                storeFile = file(providers.environmentVariable("SIGNING_STORE_FILE").get())
                storePassword = providers.environmentVariable("SIGNING_STORE_PASSWORD").get()
            }
        } else {
            logger.warn("Warning: No signing config found. Build will be unsigned.")
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            // Vypnuté kvôli MediaPipe: R8 obfuskácia premenuje volajúce triedy a MediaPipe
            // si pri inicializácii hľadá volajúceho na zásobníku → "no caller found ... ke1" pád.
            // Pri verejnom vydaní zapnúť späť s presnými keep/keepnames pravidlami.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystorePropertiesFile.exists() || hasSigningVars()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    flavorDimensions.add("licensing")
    productFlavors {
        register("foss")
        register("gplay")
    }

    sourceSets {
        getByName("main").java.directories.add("src/main/kotlin")
        getByName("test").java.directories.add("src/test/kotlin")
        getByName("androidTest").java.directories.add("src/androidTest/kotlin")
        // MigrationTestHelper číta exportované schémy (app/schemas) z assets testovacieho APK
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }

    compileOptions {
        val currentJavaVersionFromLibs =
            JavaVersion.valueOf(libs.versions.app.build.javaVersion.get())
        sourceCompatibility = currentJavaVersionFromLibs
        targetCompatibility = currentJavaVersionFromLibs
    }

    dependenciesInfo {
        includeInApk = false
    }

    // Poistka: dymové testy obrazoviek (Robolectric, balík org.fossify.gallery.ui) bežia LEN s -Pui.
    // Bez -Pui sa vylúčia a zlúčené zdroje sa pre unit testy nepripravujú – bežné testy ostávajú rýchle.
    // Robolectric pre SDK 36 potrebuje JDK 21 (CI má zatiaľ 17, preto -Pui v CI nebeží).
    testOptions {
        unitTests {
            val ui = providers.gradleProperty("ui").isPresent
            // snímky obrazoviek pre vedúceho (ScreenshotsTest): len s -Pui -Psnimky, PNG do build/snimky (nie do gitu)
            val snimky = ui && providers.gradleProperty("snimky").isPresent
            val snimkyDir = project.layout.buildDirectory.dir("snimky").get().asFile.absolutePath
            isIncludeAndroidResources = ui
            all {
                // Statické testy (balík conventions) čítajú zdrojáky priamo zo súborov. Bez týchto vstupov by
                // Gradle po zmene samotného XML (layout, menu, manifest) alebo textu kódu nechal úlohu UP-TO-DATE.
                it.inputs.dir("src/main/res").withPropertyName("poistkaRes")
                    .withPathSensitivity(PathSensitivity.RELATIVE)
                it.inputs.dir("src/main/kotlin").withPropertyName("poistkaKotlin")
                    .withPathSensitivity(PathSensitivity.RELATIVE)
                it.inputs.files(fileTree("src") { include("*/AndroidManifest.xml") })
                    .withPropertyName("poistkaManifest").withPathSensitivity(PathSensitivity.RELATIVE)
                it.inputs.property("poistkaAppId", project.property("APP_ID").toString())
                if (ui) {
                    it.maxHeapSize = "3g"
                } else {
                    it.exclude("org/fossify/gallery/ui/**")
                }
                if (snimky) {
                    it.systemProperty("snimky.dir", snimkyDir)
                    it.outputs.upToDateWhen { false }
                } else {
                    it.exclude("org/fossify/gallery/ui/ScreenshotsTest*")
                }
            }
        }
    }

    androidResources {
        @Suppress("UnstableApiUsage")
        generateLocaleConfig = true
        noCompress += "tflite"
    }

    tasks.withType<KotlinCompile> {
        compilerOptions.jvmTarget.set(
            JvmTarget.fromTarget(project.libs.versions.app.build.kotlinJVMTarget.get())
        )
    }

    namespace = project.property("APP_ID").toString()

    lint {
        checkReleaseBuilds = false
        abortOnError = true
        warningsAsErrors = false
        baseline = file("lint-baseline.xml")
        lintConfig = rootProject.file("lint.xml")
    }

    packaging {
        jniLibs {
            // natívne knižnice rozbaliť pri inštalácii (obchádza problémy so zarovnaním
            // .so v APK na Androide 15+/16 so 16 KB stránkami) — pokus o fix MediaPipe pádu
            useLegacyPackaging = true
        }
        resources {
            excludes += "META-INF/library_release.kotlin_module"
        }
    }

    bundle {
        language {
            enableSplit = false
        }
    }
}

// A4: Room zapisuje JSON schémy všetkých DB do app/schemas (commitujú sa). CI (room-schemas.yml)
// zlyhá, keď sa vygenerované schémy líšia od commitnutých — zmena entít bez novej verzie a migrácie
// sa tak nedostane do vydania nepovšimnutá. Schémy sú zároveň podkladom pre budúce migračné testy.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

detekt {
    baseline = file("detekt-baseline.xml")
    config.setFrom("$rootDir/detekt.yml")
    buildUponDefaultConfig = true
    allRules = false
}

dependencies {
    implementation(libs.fossify.commons)
    implementation(libs.androidx.print)
    implementation(libs.android.image.cropper)
    implementation(libs.exif)
    implementation(libs.android.gif.drawable)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.sanselan)
    implementation(libs.androidphotofilters)
    implementation(libs.androidsvg.aar)
    implementation(libs.gestureviews)
    implementation(libs.subsamplingscaleimageview)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.awebp)
    implementation(libs.apng)
    implementation(libs.avif)
    implementation(libs.avif.integration)
    implementation(libs.jxl.integration)
    implementation(libs.okio)
    implementation(libs.picasso) {
        exclude(group = "com.squareup.okhttp3", module = "okhttp")
    }
    compileOnly(libs.okhttp)

    ksp(libs.glide.compiler)
    implementation(libs.zjupure.webpdecoder)

    implementation(libs.bundles.room)
    implementation(libs.mediapipe.tasks.vision)
    implementation(libs.tensorflow.lite)
    implementation("cz.adaptech.tesseract4android:tesseract4android-openmp:4.7.0")
    implementation("org.osmdroid:osmdroid-android:6.1.18")
    implementation("com.google.zxing:core:3.5.4")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    // režim Sféra: snímanie (CameraX), skladanie (OpenCV) a spoločné jadro
    implementation(project(":spherecore"))
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.opencv)
    ksp(libs.androidx.room.compiler)
    testImplementation("junit:junit:4.13.2")
    // skutočné org.json pre JVM unit testy (v android.jar sú len prázdne náhrady)
    testImplementation("org.json:json:20240303")
    // poistka: Robolectric + ActivityScenario pre dymové testy obrazoviek (-Pui), do APK sa nedostanú
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    // E: migračné testy Room (MigrationTestHelper) na emulátore
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    detektPlugins(libs.compose.detekt)
}

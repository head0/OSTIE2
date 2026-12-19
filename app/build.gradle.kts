import org.w3c.dom.Element
import java.time.LocalDate
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/** The output of a git command in the repository, or null when git is absent or the command fails. */
fun git(vararg args: String): String? =
    runCatching {
        val p = ProcessBuilder("git", *args).directory(rootDir).redirectErrorStream(true).start()
        val out =
            p.inputStream
                .bufferedReader()
                .readText()
                .trim()
        out.takeIf { p.waitFor() == 0 }
    }.getOrNull()

android {
    namespace = "ostie.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ostie.app"
        minSdk = 31 // Android 12, floor device = Galaxy S7 on LineageOS 19.1 (D-18)
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-dev"
        // Which build this is, for *About*: the commit, the day, and whether tracked files differed from the commit
        // (as the iPhone's build.txt). "unknown" where git is absent.
        val commit = git("rev-parse", "--short", "HEAD")
        val changed = commit != null && git("diff", "--quiet", "HEAD", "--", ".", ":!ios/OSTIE.xcodeproj") == null
        buildConfigField("String", "COMMIT", "\"${commit ?: "unknown"}\"")
        buildConfigField("String", "BUILD_DAY", "\"${LocalDate.now()}\"")
        buildConfigField("boolean", "CHANGED", "$changed")
    }

    // One fixed test key for every build, so a new test APK installs over the previous one and
    // keeps the user's sessions. Not a secret: it only signs test builds. The release key will be
    // kept outside the repository.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // D-107: the public APK is signed with Hugo's own key, kept outside the repository. Its file and passwords
        // come from the environment only (the release workflow's secrets); never from a file in the repository.
        create("release") {
            System.getenv("OSTIE_KEYSTORE")?.let { storeFile = file(it) }
            storePassword = System.getenv("OSTIE_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("OSTIE_KEY_ALIAS")
            keyPassword = System.getenv("OSTIE_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isDebuggable = false
            isMinifyEnabled = false
            // Phones only, to keep the download light. `-Postie.abis=x86_64` builds one for an emulator.
            ndk {
                abiFilters +=
                    (project.findProperty("ostie.abis") as String? ?: "arm64-v8a,armeabi-v7a").split(",")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Map tiles are already compressed; stored as is, the world map can be read without unpacking.
    androidResources {
        noCompress += "pmtiles"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

/**
 * The app's drawings (U5): the one-colour SVG files of `drawings/`, kept once for both phones, turned into Android
 * vector drawables at each build. The path data is the same text in both formats; the drawable is white and tinted in
 * code. A shape the files do not use (a circle, a group, a transform) stops the build: `DrawingsTest` keeps the rules.
 */
abstract class Drawables : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val svg: DirectoryProperty

    @get:OutputDirectory
    abstract val res: DirectoryProperty

    @TaskAction
    fun write() {
        val out = res.get().dir("drawable").asFile
        out.deleteRecursively()
        out.mkdirs()
        svg.get().asFileTree.matching { include("**/*.svg") }.forEach { file ->
            File(out, file.nameWithoutExtension + ".xml").writeText(vector(file))
        }
    }

    private fun vector(file: File): String {
        val root =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(file)
                .documentElement
        require(root.getAttribute("viewBox") == "0 0 24 24") { "$file: the grid is 24" }
        val paths = root.getElementsByTagName("path")
        val body = StringBuilder()
        for (i in 0 until paths.length) {
            val path = paths.item(i) as Element

            fun value(name: String) = path.getAttribute(name).ifEmpty { root.getAttribute(name) }
            body.append("    <path android:pathData=\"${path.getAttribute("d")}\"")
            if (value("fill") != "none") body.append(" android:fillColor=\"#FFFFFFFF\"")
            if (value("stroke") != "none") {
                body.append(" android:strokeColor=\"#FFFFFFFF\" android:strokeWidth=\"${value("stroke-width")}\"")
                body.append(" android:strokeLineCap=\"round\" android:strokeLineJoin=\"round\"")
            }
            body.append(" />\n")
        }
        return """<?xml version="1.0" encoding="utf-8"?>
<!-- Made at build time from drawings/${file.parentFile.name}/${file.name}: edit the SVG, not this. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
$body</vector>
"""
    }
}

val drawables =
    tasks.register<Drawables>("drawables") {
        svg.set(rootProject.layout.projectDirectory.dir("drawings"))
        res.set(layout.buildDirectory.dir("generated/drawings"))
    }

androidComponents {
    onVariants { variant -> variant.sources.res?.addGeneratedSourceDirectory(drawables, Drawables::res) }
    // D-107: each public APK must install over the previous one, so its versionCode goes up with every commit of
    // main (squash merges, one commit each; the release workflow checks out the whole history). The name says the day.
    onVariants(selector().withBuildType("release")) { variant ->
        val commits = git("rev-list", "--count", "HEAD")?.toIntOrNull() ?: 1
        variant.outputs.forEach {
            it.versionCode.set(commits)
            it.versionName.set("0.1.$commits-${LocalDate.now().toString().replace("-", "")}")
        }
    }
}

/** D-107: no release without Hugo's key, and never the test key of the repository in its place. */
val releaseKey =
    tasks.register("releaseKey") {
        val missing =
            listOf("OSTIE_KEYSTORE", "OSTIE_KEYSTORE_PASSWORD", "OSTIE_KEY_ALIAS", "OSTIE_KEY_PASSWORD")
                .filter { System.getenv(it).isNullOrEmpty() }
        doFirst {
            if (missing.isNotEmpty()) {
                throw GradleException(
                    "The release APK is signed with the release key only (D-107): set ${missing.joinToString()}. " +
                        "The test key of the repository is never used for it.",
                )
            }
        }
    }
tasks.configureEach { if (name == "preReleaseBuild") dependsOn(releaseKey) }

dependencies {
    implementation(project(":core"))
    implementation(libs.maplibre.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.org.json)
}

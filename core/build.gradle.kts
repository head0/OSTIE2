plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)

    jvm()
    // iOS targets make the compiler reject any JVM-only API in common code (D-17).
    // The iPhone app (ios/) links the core as the framework OstieCore (ADR 0008).
    // iosX64: the simulator of an Intel Mac.
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach {
        it.binaries.framework {
            baseName = "OstieCore"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        // The protocol test vectors are checked with the library the Android app will ship (D-32).
        jvmTest.dependencies {
            implementation(libs.tink)
            implementation(libs.protobuf.java)
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // The vectors and the message descriptors are test inputs: a change there reruns the tests.
    val protocolDir = rootProject.file("docs/protocol")
    inputs.dir(protocolDir)
    systemProperty("ostie.protocolDir", protocolDir.path)
    // PasteVectorsTest reads the vectors of ADR 0006.
    inputs.file(rootProject.file("tools/paste/vectors.json")).withPathSensitivity(PathSensitivity.RELATIVE)
    // ObjectsFormatDocTest reads this page: a change to it alone must run the tests again.
    inputs.file(rootProject.file("docs/formats/objects.md")).withPathSensitivity(PathSensitivity.RELATIVE)
}

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

android {
    namespace = "com.synzhui.app"
    compileSdk = 35
    ndkVersion = "27.2.12479018"
    buildFeatures { aidl = true }
    defaultConfig {
        applicationId = "com.synzhui.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 4
        versionName = "1.2.0"
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake { cppFlags += "-std=c++17"; arguments += "-DANDROID_STL=c++_static" }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    externalNativeBuild {
        cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.31.6" }
    }
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.10.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("io.github.reandroid:ARSCLib:1.3.5")
    implementation("com.android.tools.build:apksig:8.7.3")
    testImplementation("junit:junit:4.13.2")
}

val generateBootstrapDex by tasks.registering {
    dependsOn(":bootstrap:compileDebugJavaWithJavac")
    doLast {
        val bootstrapClasses = project(":bootstrap").layout.buildDirectory
            .dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes").get().asFile
        val bootstrapClass = File(bootstrapClasses, "com/synzhui/bootstrap/SynZhuiAppComponentFactory.class")
        check(bootstrapClass.isFile) { "Bootstrap class was not compiled: ${bootstrapClass.absolutePath}" }
        val sdk = android.sdkDirectory
        val d8 = File(sdk, "build-tools/35.0.0/d8")
        val androidJar = File(sdk, "platforms/android-35/android.jar")
        val output = layout.buildDirectory.dir("generated/bootstrapDex").get().asFile
        output.mkdirs()
        project.exec {
            commandLine(d8.absolutePath, "--min-api", "29", "--lib", androidJar.absolutePath,
                "--output", output.absolutePath, bootstrapClass.absolutePath)
        }
        val asset = file("src/main/assets/synzhui_bootstrap.dex")
        asset.parentFile.mkdirs()
        File(output, "classes.dex").copyTo(asset, overwrite = true)
    }
}
tasks.named("preBuild").configure { dependsOn(generateBootstrapDex) }

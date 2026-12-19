plugins {
    id("com.android.application") version "9.1.0"
}

android {
    enableKotlin = false
    namespace = "io.github.athumb24.axis35"
    compileSdk = 35
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.github.athumb24.axis35"
        minSdk = 28
        targetSdk = 34
        versionCode = 5
        versionName = "0.1.4"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // The Phase 1 debug APK is sideloaded and uses the pre-Android 15 window layout.
        disable.add("ExpiredTargetSdkVersion")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

plugins {
    id("com.android.application")
}

android {
    namespace = "com.chriz.droidhtop"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.chriz.droidhtop"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        disable.add("SetTextI18n")
        disable.add("HardcodedText")
        abortOnError = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

plugins {
    alias(libs.plugins.agp.app)
}

android {
    namespace = "io.github.libxposed.example"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("releaseVersionCode").orNull?.toInt() ?: 2
        versionName = providers.gradleProperty("releaseVersionName").orNull ?: "0.1.0-dev"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles("proguard-rules.pro")
            // Deliberately unsigned here. CI signs with apksigner after Gradle exits,
            // so the private key and passwords never enter Gradle or its caches.
        }
    }

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
            excludes += "**"
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

dependencies {
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
    testImplementation("junit:junit:4.13.2")
}

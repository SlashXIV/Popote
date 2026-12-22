plugins {
    id("popote.android.application")
    id("popote.android.compose")
}

// Version publiée : la SEULE ligne à modifier lors d'une release (atelier/ANDROID.md §3).
val popoteVersion = "2.0.0"

android {
    namespace = "com.gabrielifrim.popote"

    defaultConfig {
        // Identifiant et clé des versions MAUI : la 2.0 s'installe par-dessus et garde les recettes.
        applicationId = "onl.nci.popote"
        val (major, minor, patch) = popoteVersion.split(".").map { it.toInt() }
        versionCode = major * 10000 + minor * 100 + patch
        versionName = popoteVersion
    }

    // Signature de publication, jamais dans le dépôt : propriétés popote.signing.* dans
    // ~/.gradle/gradle.properties. Absentes, le release reste non signé (un clone compile).
    fun signing(key: String): String? = providers.gradleProperty("popote.signing.$key").orNull
    val signingValues = listOf("storeFile", "storePassword", "keyAlias", "keyPassword").associateWith { signing(it) }
    val canSign = signingValues.values.all { it != null }
    if (canSign) {
        signingConfigs.create("release") {
            storeFile = file(signingValues.getValue("storeFile")!!)
            storePassword = signingValues.getValue("storePassword")
            keyAlias = signingValues.getValue("keyAlias")
            keyPassword = signingValues.getValue("keyPassword")
        }
    }

    buildTypes {
        release {
            if (canSign) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }
}

dependencies {
    implementation(projects.core.domain)
    implementation(projects.core.data)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
}

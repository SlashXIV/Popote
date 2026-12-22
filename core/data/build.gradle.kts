plugins {
    id("popote.android.library")
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.gabrielifrim.popote.data"
}

// Schéma exporté et versionné : c'est ce qui rend les futures migrations vérifiables.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    api(projects.core.domain)
    // api : la base et ses entités servent aux ViewModels, qui observent des Flow de Room.
    api(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.truth)
}

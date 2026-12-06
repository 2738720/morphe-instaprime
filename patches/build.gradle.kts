group = "app.morphe"

patches {
    about {
        name = "InstaPrime Morphe"
        description = "Patches for InstaPrime V8.1 (451.0.0.53.80)"
        source = "git@github.com:<owner>/morphe-instaprime.git"
        author = "morphe-instaprime contributors"
        contact = "https://github.com/<owner>/morphe-instaprime/issues"
        website = "https://github.com/<owner>/morphe-instaprime"
        license = "GPLv3"
    }
}

dependencies {
    implementation(libs.morphe.patches.library)
    implementation("org.smali:smali:2.5.2")
    implementation("org.smali:baksmali:2.5.2")
}

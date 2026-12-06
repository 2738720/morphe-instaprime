import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    alias(libs.plugins.shadow)
}

group = "app.morphe"

patches {
    about {
        name = "InstaPrime Morphe"
        description = "Patches for InstaPrime V8.1 (451.0.0.53.80)"
        source = "git@github.com:2738720/morphe-instaprime.git"
        author = "morphe-instaprime contributors"
        contact = "https://github.com/2738720/morphe-instaprime/issues"
        website = "https://github.com/2738720/morphe-instaprime"
        license = "GPLv3"
    }
}

// Libraries that only this bundle needs. They are shaded (relocated) into the bundle jar,
// so they cannot clash with the copies the Morphe host already ships.
val bundled: Configuration by configurations.creating

configurations.named("implementation") {
    extendsFrom(bundled)
}

dependencies {
    compileOnly(libs.morphe.patches.library)
    bundled("org.smali:smali:2.5.2")
    bundled("org.smali:baksmali:2.5.2")
    bundled("com.google.guava:guava:27.1-jre")
}

tasks.named<Jar>("jar") {
    enabled = false
}

tasks.named<ShadowJar>("shadowJar") {
    archiveClassifier.set("")
    configurations = listOf(bundled)
    relocate("org.jf", "app.morphe.instaprime.shaded.org.jf")
    relocate("com.google.common", "app.morphe.instaprime.shaded.guava")
}

tasks.named("buildAndroid") {
    dependsOn("shadowJar")
}

// ARSCLib is provided by the Morphe host; bundling it clashes with the host's copy and breaks loading.
configurations.matching { it.name == "runtimeClasspath" || it.name == "compileClasspath" }.configureEach {
    exclude(group = "com.github.REAndroid", module = "arsclib")
}

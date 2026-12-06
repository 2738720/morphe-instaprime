import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    alias(libs.plugins.shadow)
}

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
    implementation("com.google.guava:guava:27.1-jre")
}

// The Morphe host has no usable Guava (no Range), and the build's classpath already has one.
// Ship a relocated Guava inside the bundle jar, and make the shadow jar the bundle's main jar.
tasks.named<Jar>("jar") {
    enabled = false
}

tasks.named<ShadowJar>("shadowJar") {
    archiveClassifier.set("")
    relocate("com.google.common", "app.morphe.instaprime.shaded.guava")
}

tasks.named("buildAndroid") {
    dependsOn("shadowJar")
}

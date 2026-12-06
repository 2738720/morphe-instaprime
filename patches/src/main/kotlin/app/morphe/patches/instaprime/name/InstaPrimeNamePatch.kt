/*
 * Copyright (C) 2026 morphe-instaprime contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.instaprime.name

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

private const val INSTAPRIME_PACKAGE = "com.instaprime.android"
private const val INSTAPRIME_VERSION = "451.0.0.53.80"

@Suppress("unused")
val instaPrimeNamePatch = resourcePatch(
    name = "App name: Instagram",
    description = "Shows the app as \"Instagram\" in the launcher instead of \"InstaPrime\".",
) {
    compatibleWith(
        Compatibility(
            name = "InstaPrime",
            packageName = INSTAPRIME_PACKAGE,
            targets = listOf(AppTarget(version = INSTAPRIME_VERSION)),
        ),
    )

    val useInstagramName by booleanOption(
        key = "useInstagramName",
        default = false,
        title = "Use the name Instagram",
        description = "When on, the launcher label is \"Instagram\".",
        required = false,
    )

    execute {
        if (useInstagramName != true) return@execute

        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as Element
            application.setAttribute("android:label", "Instagram")
        }
    }
}

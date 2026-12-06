/*
 * Copyright (C) 2026 morphe-instaprime contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.instaprime.updatecheck

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.instaprime.core.INSTAPRIME_CORE_VERSION
import app.morphe.patches.instaprime.core.patchCore
import app.morphe.patches.instaprime.core.updateCheckEdits

@Suppress("unused")
val instaPrimeUpdateCheckPatch = resourcePatch(
    name = "Disable update check",
    description = "Stops InstaPrime's update check, so no update dialog or forced update is shown.",
) {
    compatibleWith(
        Compatibility(
            name = "InstaPrime",
            packageName = "com.instaprime.android",
            targets = listOf(AppTarget(version = INSTAPRIME_CORE_VERSION)),
        ),
    )

    val enabled by booleanOption(
        key = "disableUpdateCheck",
        default = true,
        title = "Disable update check",
        description = "No update prompts from InstaPrime.",
        required = false,
    )

    execute {
        if (enabled != true) return@execute
        patchCore(get("assets/fonts/roboto_core_23.ttf", false), 23, updateCheckEdits())
    }
}

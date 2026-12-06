/*
 * Copyright (C) 2026 morphe-instaprime contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.instaprime.analytics

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.instaprime.core.INSTAPRIME_CORE_VERSION
import app.morphe.patches.instaprime.core.analyticsCore0Edits
import app.morphe.patches.instaprime.core.analyticsCore1Edits
import app.morphe.patches.instaprime.core.crashReportEdits
import app.morphe.patches.instaprime.core.patchCore

@Suppress("unused")
val instaPrimeAnalyticsPatch = resourcePatch(
    name = "Disable analytics and trackers",
    description = "Stops Instagram's analytics uploads and InstaPrime's crash reporting. Third-party SDK trackers are NOT covered yet.",
) {
    compatibleWith(
        Compatibility(
            name = "InstaPrime",
            packageName = "com.instaprime.android",
            targets = listOf(AppTarget(version = INSTAPRIME_CORE_VERSION)),
        ),
    )

    val enabled by booleanOption(
        key = "disableAnalytics",
        default = true,
        title = "Disable analytics and trackers",
        description = "Blocks Instagram analytics uploads, scheduled upload, error reporter and InstaPrime crash reports.",
        required = false,
    )

    execute {
        if (enabled != true) return@execute
        patchCore(get("assets/fonts/roboto_core_0.ttf", false), 0, analyticsCore0Edits())
        patchCore(get("assets/fonts/roboto_core_1.ttf", false), 1, analyticsCore1Edits())
        patchCore(get("assets/fonts/roboto_core_23.ttf", false), 23, crashReportEdits())
    }
}

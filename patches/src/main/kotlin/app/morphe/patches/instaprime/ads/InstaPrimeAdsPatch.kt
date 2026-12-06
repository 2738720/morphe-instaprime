/*
 * Copyright (C) 2026 morphe-instaprime contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.instaprime.ads

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.instaprime.core.INSTAPRIME_CORE_VERSION
import app.morphe.patches.instaprime.core.adsEdits
import app.morphe.patches.instaprime.core.patchCore

@Suppress("unused")
val instaPrimeAdsPatch = resourcePatch(
    name = "Disable ads",
    description = "Turns on InstaPrime's ad-free flag and skips the ad SDK initialiser. Third-party ad SDKs may still contact their servers.",
) {
    compatibleWith(
        Compatibility(
            name = "InstaPrime",
            packageName = "com.instaprime.android",
            targets = listOf(AppTarget(version = INSTAPRIME_CORE_VERSION)),
        ),
    )

    val enabled by booleanOption(
        key = "disableAds",
        default = true,
        title = "Disable ads",
        description = "InstaPrime ad-free flag plus skipped ad SDK init. Known limitation: some ad SDK hosts stay reachable.",
        required = false,
    )

    execute {
        if (enabled != true) return@execute
        patchCore(get("assets/fonts/roboto_core_23.ttf", false), 23, adsEdits())
    }
}

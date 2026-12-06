/*
 * Copyright (C) 2026 morphe-instaprime contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.instaprime.premium

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.instaprime.core.INSTAPRIME_CORE_VERSION
import app.morphe.patches.instaprime.core.patchCore
import app.morphe.patches.instaprime.core.premiumEdits

private const val CORE_23 = "assets/fonts/roboto_core_23.ttf"

@Suppress("unused")
val instaPrimePremiumPatch = resourcePatch(
    name = "Unlock Premium",
    description = "Unlocks InstaPrime Premium locally (unlimited, shown as valid until 2099).",
) {
    compatibleWith(
        Compatibility(
            name = "InstaPrime",
            packageName = "com.instaprime.android",
            targets = listOf(AppTarget(version = INSTAPRIME_CORE_VERSION)),
        ),
    )

    val enabled by booleanOption(
        key = "unlockPremium",
        default = true,
        title = "Unlock Premium",
        description = "Local unlimited Premium. Features the InstaPrime server validates stay locked.",
        required = false,
    )

    execute {
        if (enabled != true) return@execute
        patchCore(get(CORE_23, false), 23, premiumEdits())
    }
}

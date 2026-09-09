/*
 * This file is part of Tsunami, a fork of LiquidBounce
 * (https://github.com/CCBlueX/LiquidBounce)
 *
 * Copyright (c) 2026 Tsunami contributors
 *
 * Tsunami is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Tsunami is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Tsunami. If not, see <https://www.gnu.org/licenses/>.
 */
package net.ccbluex.liquidbounce.features.module.modules.render

import net.ccbluex.liquidbounce.features.bundled.LiveModConfig
import net.ccbluex.liquidbounce.features.bundled.ModConfigStore
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.features.module.modules.misc.ModuleBundledMods

private const val MOD_ID = "appleskin"

private val store = ModConfigStore.json("appleskin.json5")

/**
 * Writes the setting twice, on purpose.
 *
 * AppleSkin exposes `ModConfig.INSTANCE` with public fields matching its config keys.
 * The file makes the choice survive a restart; the memory write makes it
 * happen now. Neither is enough alone - a file write waits for the next
 * launch, and a memory write is forgotten at the end of this one.
 */
private fun write(pair: Pair<String, Any>) {
    ModuleBundledMods.applyTo(store, MOD_ID, pair)
        LiveModConfig.set("squeek.appleskin.ModConfig#INSTANCE.${pair.first}", pair.second)
}

/** On unless every readout is already off, so a hand-made choice is not overridden. */
private fun anyReadoutOn(): Boolean =
    (store.readBoolean("showSaturationHudOverlay") ?: true) ||
        (store.readBoolean("showFoodValuesHudOverlay") ?: true) ||
        (store.readBoolean("showFoodValuesInTooltip") ?: true)

/**
 * AppleSkin
 *
 * Saturation over the hunger bar, an exhaustion underlay, and food values on
 * tooltips.
 *
 * The mod is [AppleSkin](https://modrinth.com/mod/appleskin), bundled rather than
 * merged so it stays independently updatable.
 *
 * **It is the one that looks like an optimisation and is not.** It draws three
 * things on screen, so it gets a switch - judge by what reaches the screen, not by
 * a mod's reputation or its config format.
 *
 * **The switch is synthesised**: AppleSkin has no enable flag of its own, it has
 * one per readout, so off writes all eight false and the food HUD goes back to
 * vanilla. On restores the individual choices below.
 *
 * **Changes apply at the next launch.**
 */
object ModuleAppleSkin : ClientModule("AppleSkin", ModuleCategories.RENDER, state = anyReadoutOn()) {


    /** Hunger and saturation numbers on a food item's tooltip, on shift. */
    val foodTooltip: Boolean by boolean("FoodTooltip", store.readBoolean("showFoodValuesInTooltip") ?: true)
        .onChanged { write("showFoodValuesInTooltip" to (enabled && it)) }

    /** The same tooltip without having to hold shift. */
    val foodTooltipAlways: Boolean by boolean(
        "FoodTooltipAlways",
        store.readBoolean("showFoodValuesInTooltipAlways") ?: true
    ).onChanged { write("showFoodValuesInTooltipAlways" to (enabled && it)) }

    /** Saturation drawn over the hunger bar. The headline feature. */
    val saturationOverlay: Boolean by boolean(
        "SaturationOverlay",
        store.readBoolean("showSaturationHudOverlay") ?: true
    ).onChanged { write("showSaturationHudOverlay" to (enabled && it)) }

    /** What the food you are holding would restore, previewed on the bar. */
    val heldFoodPreview: Boolean by boolean(
        "HeldFoodPreview",
        store.readBoolean("showFoodValuesHudOverlay") ?: true
    ).onChanged { write("showFoodValuesHudOverlay" to (enabled && it)) }

    val previewFromOffhand: Boolean by boolean(
        "PreviewFromOffhand",
        store.readBoolean("showFoodValuesHudOverlayWhenOffhand") ?: true
    ).onChanged { write("showFoodValuesHudOverlayWhenOffhand" to (enabled && it)) }

    /** Exhaustion as a bar behind the hunger row - how close the next tick is. */
    val exhaustionUnderlay: Boolean by boolean(
        "ExhaustionUnderlay",
        store.readBoolean("showFoodExhaustionHudUnderlay") ?: true
    ).onChanged { write("showFoodExhaustionHudUnderlay" to (enabled && it)) }

    /** Estimated health the held food would restore, on the health bar. */
    val healthPreview: Boolean by boolean(
        "HealthPreview",
        store.readBoolean("showFoodHealthHudOverlay") ?: true
    ).onChanged { write("showFoodHealthHudOverlay" to (enabled && it)) }

    /** Whether the preview icons shake along with vanilla's own animation. */
    val vanillaAnimations: Boolean by boolean(
        "VanillaAnimations",
        store.readBoolean("showVanillaAnimationsOverlay") ?: true
    ).onChanged { write("showVanillaAnimationsOverlay" to (enabled && it)) }

    /** How visible the flashing preview icons get at their peak. */
    val flashAlpha by float("FlashAlpha", store.readFloat("maxHudOverlayFlashAlpha") ?: 0.65f, 0f..1f)
        .onChanged { write("maxHudOverlayFlashAlpha" to it) }

    /** Re-applies every readout against the master switch. */

    init {
        enabledValue.onChanged { on ->
            listOf(
                "showFoodValuesInTooltip" to (on && foodTooltip),
                "showFoodValuesInTooltipAlways" to (on && foodTooltipAlways),
                "showSaturationHudOverlay" to (on && saturationOverlay),
                "showFoodValuesHudOverlay" to (on && heldFoodPreview),
                "showFoodValuesHudOverlayWhenOffhand" to (on && previewFromOffhand),
                "showFoodExhaustionHudUnderlay" to (on && exhaustionUnderlay),
                "showFoodHealthHudOverlay" to (on && healthPreview),
                "showVanillaAnimationsOverlay" to (on && vanillaAnimations),
            ).forEach(::write)
        }
    }
}

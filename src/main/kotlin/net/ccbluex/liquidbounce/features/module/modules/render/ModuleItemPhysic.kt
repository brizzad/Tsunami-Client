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

private const val MOD_ID = "itemphysic"

private val store = ModConfigStore.json("itemphysic-client.json")

/**
 * Writes the setting twice, on purpose.
 *
 * ItemPhysic's keys are already `rendering.x`, which is the in-memory path under the static CONFIG too.
 * The file makes the choice survive a restart; the memory write makes it
 * happen now. Neither is enough alone - a file write waits for the next
 * launch, and a memory write is forgotten at the end of this one.
 */
private fun write(pair: Pair<String, Any>) {
    ModuleBundledMods.applyTo(store, MOD_ID, pair)
        LiveModConfig.set("team.creative.itemphysic.ItemPhysic#CONFIG.${pair.first}", pair.second)
}

/**
 * Inverted on purpose. ItemPhysic stores `rendering.vanillaRendering`, where
 * *true* means "draw items the vanilla way" - the mod off. Surfacing that flag raw
 * made the switch mean the opposite of what it read.
 */
private fun isOn(): Boolean = !(store.readBoolean("rendering.vanillaRendering") ?: false)

/**
 * ItemPhysic
 *
 * Dropped items lie and tumble on the ground instead of hovering and spinning.
 *
 * The mod is [ItemPhysic](https://modrinth.com/mod/itemphysic), bundled rather than
 * merged for a licence reason rather than a size one: it is LGPL-2.1-*only*, and
 * without the "or later" clause there is no upgrade path into a GPL-3.0 work.
 * Fetching a jar is not combining the code, so bundling is fine where merging is
 * not.
 *
 * The switch writes `vanillaRendering` inverted, so `Enabled` means enabled.
 *
 * **Changes apply at the next launch.**
 */
object ModuleItemPhysic : ClientModule("ItemPhysic", ModuleCategories.RENDER, state = isOn()) {

    /** Upstream's older tumble, kept for people who prefer it. */
    val oldRotation by boolean("OldRotation", store.readBoolean("rendering.oldRotation") ?: false)
        .onChanged { write("rendering.oldRotation" to it) }

    val rotateSpeed by float("RotateSpeed", store.readFloat("rendering.rotateSpeed") ?: 1f, 0f..5f)
        .onChanged { write("rendering.rotateSpeed" to it) }

    val showPickupTooltip by boolean(
        "ShowPickupTooltip",
        store.readBoolean("rendering.showPickupTooltip") ?: true
    ).onChanged { write("rendering.showPickupTooltip" to it) }

    val tooltipOnlyOnGround by boolean(
        "TooltipOnlyOnGround",
        store.readBoolean("rendering.showPickupTooltipOnlyOnGround") ?: false
    ).onChanged { write("rendering.showPickupTooltipOnlyOnGround" to it) }

    val tooltipExtended by boolean(
        "TooltipExtended",
        store.readBoolean("rendering.showPickupTooltipExtended") ?: false
    ).onChanged { write("rendering.showPickupTooltipExtended" to it) }

    val tooltipKeybind by boolean(
        "TooltipNeedsKeybind",
        store.readBoolean("rendering.showPickupTooltipKeybind") ?: false
    ).onChanged { write("rendering.showPickupTooltipKeybind" to it) }

    val disableThrowHud by boolean(
        "DisableThrowHUD",
        store.readBoolean("rendering.disableThrowHUD") ?: false
    ).onChanged { write("rendering.disableThrowHUD" to it) }

    /** Where the pickup tooltip sits. The HUD editor cannot move it - a bundled
     *  jar draws itself outside the HudComponent system - so it is positioned here. */
    val tooltipOffsetX by int(
        "TooltipOffsetX",
        store.readInt("rendering.tooltipOffsetX") ?: 0,
        -200..200
    ).onChanged { write("rendering.tooltipOffsetX" to it) }

    val tooltipOffsetY by int(
        "TooltipOffsetY",
        store.readInt("rendering.tooltipOffsetY") ?: 0,
        -200..200
    ).onChanged { write("rendering.tooltipOffsetY" to it) }

    init {
        enabledValue.onChanged { on -> write("rendering.vanillaRendering" to !on) }
    }
}

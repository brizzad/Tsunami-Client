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

import net.ccbluex.liquidbounce.features.bundled.ModConfigStore
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.features.module.modules.misc.ModuleBundledMods

private const val MOD_ID = "xaerominimap"

private val store = ModConfigStore.equalsSeparated("xaero/minimap/profiles/default.cfg")

private fun write(pair: Pair<String, Any>) = ModuleBundledMods.applyTo(store, MOD_ID, pair)

/**
 * XaerosMinimap
 *
 * Xaero's minimap, with its waypoints and deathpoints.
 *
 * **Off by default, and that is the part worth knowing.** The client already ships
 * a minimap of its own - [net.ccbluex.liquidbounce.integration.theme.component.components.minimap.MinimapHudComponent],
 * with its own chunk renderer and heightmap, wired to
 * [net.ccbluex.liquidbounce.features.module.modules.render.ModuleWaypoints] - and
 * that one is draggable in the HUD editor because it is a real HudComponent.
 * Enabling both draws two minimaps at once. This is here so the choice exists, not
 * because it is the better one.
 *
 * A bundled jar draws itself outside the HudComponent system, so the HUD editor
 * cannot move this one; its position lives in Xaero's own screen.
 *
 * `display_radar` stays off unless asked for: a radar that shows entities you
 * cannot see is the category this fork removed.
 *
 * **Changes apply at the next launch.**
 */
object ModuleXaerosMinimap : ClientModule(
    "XaerosMinimap",
    ModuleCategories.RENDER,
    state = store.readBoolean("display_minimap") ?: true,
) {

    /** See the scope note above. Off by default, deliberately. */
    val displayRadar by boolean("EntityRadar", store.readBoolean("display_radar") ?: false)
        .onChanged { write("display_radar" to it) }

    val minimapUiScale by int("UIScale", store.readInt("minimap_ui_scale") ?: 1, 0..10)
        .onChanged { write("minimap_ui_scale" to it) }

    val arrowScale by float("ArrowScale", store.readFloat("minimap_arrow_scale") ?: 1.5f, 0f..5f)
        .onChanged { write("minimap_arrow_scale" to it) }

    val arrowOpacity by int("ArrowOpacity", store.readInt("minimap_arrow_opacity") ?: 100, 0..100)
        .onChanged { write("minimap_arrow_opacity" to it) }

    val waypointsOnMinimap by boolean(
        "WaypointsOnMinimap",
        store.readBoolean("waypoints_on_minimap") ?: true
    ).onChanged { write("waypoints_on_minimap" to it) }

    val waypointsInWorld by boolean(
        "WaypointsInWorld",
        store.readBoolean("waypoints_in_world") ?: true
    ).onChanged { write("waypoints_in_world" to it) }

    val deathpoints by boolean("Deathpoints", store.readBoolean("deathpoints") ?: true)
        .onChanged { write("deathpoints" to it) }

    val safeMode by boolean("SafeMode", store.readBoolean("minimap_safe_mode") ?: false)
        .onChanged { write("minimap_safe_mode" to it) }

    init {
        enabledValue.onChanged { on -> write("display_minimap" to on) }
    }
}

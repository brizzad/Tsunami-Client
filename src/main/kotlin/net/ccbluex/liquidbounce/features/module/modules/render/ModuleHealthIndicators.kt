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

import com.google.gson.JsonObject
import net.ccbluex.liquidbounce.features.bundled.LiveModConfig
import net.ccbluex.liquidbounce.features.bundled.ModConfigStore
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.features.module.modules.misc.ModuleBundledMods

/**
 * Mod id "healthindicators", read from the jar's `fabric.mod.json`. It matches
 * neither of this project's two slugs for it.
 */
private const val MOD_ID = "healthindicators"

/*
 * Seeded, because this mod writes its config only once something changes in its
 * own screen - so without a seed the very first ClickGUI change would be silently
 * dropped on a fresh install. The three fields and their defaults are the whole of
 * its Config class, read with javap.
 */
private val store = ModConfigStore.json(
    "healthindicators.json",
    JsonObject().apply {
        addProperty("renderingEnabled", true)
        addProperty("heartStackingEnabled", true)
        addProperty("heartOffset", 2)
    }
)

/**
 * Writes the setting to the file, and to the mod's live config.
 *
 * This mod keeps its fields private and exposes public static setters, so the
 * live half is a call rather than a field write. The file makes the choice
 * survive a restart; the setter makes it happen now.
 *
 * The setter names are spelled out at each call rather than looked up from a
 * map, so `verify-live-config.mjs` can see them. A name assembled at run time
 * is a name nothing checks, and a renamed setter would fail silently - the file
 * write still succeeds, so the only symptom is the switch quietly needing a
 * restart again.
 */
private fun write(pair: Pair<String, Any>) {
    ModuleBundledMods.applyTo(store, MOD_ID, pair)

    when (pair.first) {
        "renderingEnabled" ->
            LiveModConfig.call("me.andrew.healthindicators.Config#setRenderingEnabled", pair.second)
        "heartStackingEnabled" ->
            LiveModConfig.call("me.andrew.healthindicators.Config#setHeartStackingEnabled", pair.second)
        "heartOffset" ->
            LiveModConfig.call("me.andrew.healthindicators.Config#setHeartOffset", pair.second)
    }
}

/**
 * HealthIndicators
 *
 * Hearts above a player you can already see.
 *
 * The mod is [Player Health Indicators](https://modrinth.com/mod/player-health-indicators-unofficial),
 * the fork that carries the original past 1.21. Deliberately *not* the
 * `-invisible-support` fork, which exists to show hearts through invisibility -
 * that would be an entity locator, which is out of scope.
 *
 * It shows what the game already told you about a player in view, and cannot
 * report one you could not already see.
 *
 * **Changes apply at the next launch.**
 */
object ModuleHealthIndicators : ClientModule(
    "HealthIndicators",
    ModuleCategories.RENDER,
    state = store.readBoolean("renderingEnabled") ?: true,
) {

    /** Stack the hearts into rows instead of running them off sideways. */
    val heartStacking by boolean(
        "HeartStacking",
        store.readBoolean("heartStackingEnabled") ?: true
    ).onChanged { write("heartStackingEnabled" to it) }

    /** Vertical offset above the nametag. The jar's own default is 2. */
    val heartOffset by int("HeartOffset", store.readInt("heartOffset") ?: 2, 0..10)
        .onChanged { write("heartOffset" to it) }

    init {
        enabledValue.onChanged { on -> write("renderingEnabled" to on) }
    }
}

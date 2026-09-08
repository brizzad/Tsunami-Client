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
package net.ccbluex.liquidbounce.features.module.modules.misc

import net.ccbluex.liquidbounce.features.bundled.ModConfigStore
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories

private const val MOD_ID = "replaymod"

private val store = ModConfigStore.json("replaymod.json")

private fun write(vararg pairs: Pair<String, Any>) =
    ModuleBundledMods.applyTo(store, MOD_ID, *pairs)

private fun recordsAnything(): Boolean =
    (store.readBoolean("recording.recordSingleplayer") ?: true) ||
        (store.readBoolean("recording.recordServer") ?: true)

/**
 * ReplayMod
 *
 * Records what you play so it can be replayed and filmed afterwards.
 *
 * The mod is [Replay Mod](https://modrinth.com/mod/replaymod), bundled rather than
 * merged - it is a large system with its own update cadence.
 *
 * **The switch is synthesised.** Replay Mod has no single enable flag, it has one
 * per recording source, so off stops it recording anything - which is what off
 * means for a recorder. The jar stays loaded either way; removing it is the
 * launcher's mod list.
 *
 * **Changes apply at the next launch.**
 */
object ModuleReplayMod : ClientModule("ReplayMod", ModuleCategories.MISC, state = recordsAnything()) {

    val recordSingleplayer: Boolean by boolean(
        "RecordSingleplayer",
        store.readBoolean("recording.recordSingleplayer") ?: true
    ).onChanged { write("recording.recordSingleplayer" to (enabled && it)) }

    val recordServer: Boolean by boolean(
        "RecordServer",
        store.readBoolean("recording.recordServer") ?: true
    ).onChanged { write("recording.recordServer" to (enabled && it)) }

    val autoStart: Boolean by boolean(
        "AutoStartRecording",
        store.readBoolean("recording.autoStartRecording") ?: true
    ).onChanged { write("recording.autoStartRecording" to (enabled && it)) }

    /** The recording indicator drawn while a replay is being captured. */
    val indicator: Boolean by boolean(
        "Indicator",
        store.readBoolean("recording.indicator") ?: true
    ).onChanged { write("recording.indicator" to it) }

    init {
        enabledValue.onChanged { on ->
            write(
                "recording.recordSingleplayer" to (on && recordSingleplayer),
                "recording.recordServer" to (on && recordServer),
                "recording.autoStartRecording" to (on && autoStart),
            )
        }
    }
}

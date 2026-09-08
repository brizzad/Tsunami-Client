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

/**
 * "voicechat", not the Modrinth slug "simple-voice-chat". `isModLoaded` takes the
 * Fabric mod id and the two differ here - the same mismatch that left the
 * SkinLayers bridge writing nothing for months.
 */
private const val MOD_ID = "voicechat"

private val store = ModConfigStore.properties("voicechat/voicechat-client.properties")

private fun write(pair: Pair<String, Any>) = ModuleBundledMods.applyTo(store, MOD_ID, pair)

/** Inverted: the mod stores `disabled`, so on here is `disabled = false`. */
private fun isOn(): Boolean = !(store.readBoolean("disabled") ?: false)

/**
 * VoiceChat
 *
 * Proximity voice chat on servers that run it.
 *
 * The mod is [Simple Voice Chat](https://modrinth.com/mod/simple-voice-chat),
 * bundled rather than merged - it is the established option and carries its own
 * update cadence.
 *
 * **Only the switch is bridged, deliberately.** The rest of its settings configure
 * a microphone and a push-to-talk key, and half-bridging that is how somebody ends
 * up transmitting when they think they are muted. Its own screen owns those.
 *
 * **Changes apply at the next launch.** The mod reads its config once at startup.
 */
object ModuleVoiceChat : ClientModule("VoiceChat", ModuleCategories.MISC, state = isOn()) {

    init {
        enabledValue.onChanged { on -> write("disabled" to !on) }
    }
}

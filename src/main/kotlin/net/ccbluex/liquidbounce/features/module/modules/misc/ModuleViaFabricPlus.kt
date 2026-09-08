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

private const val MOD_ID = "viafabricplus"

private val store = ModConfigStore.json("viafabricplus/settings.json")

private fun write(pair: Pair<String, Any>) = ModuleBundledMods.applyTo(store, MOD_ID, pair)

/**
 * ViaFabricPlus
 *
 * Protocol translation, which is what lets one 26.2 client join a 1.8 server.
 * It is the reason Tsunami ships one build rather than maintaining several.
 *
 * **This module cannot be switched off, and that is the mod.** ViaFabricPlus has
 * a protocol selector rather than an enable flag, so there is nothing to write.
 * The switch that removes it is the launcher's Recommended-mods list, which takes
 * the jar out rather than quieting it - the stronger toggle anyway. The module is
 * `notActivatable` so the ClickGUI does not offer a switch that would do nothing.
 *
 * Only the booleans are bridged. The file also holds enum-valued strings
 * ("auto", "disabled", "kick"), and enum constants come from the jar rather than
 * from whichever value a config happens to be sitting on. Its `debug` section is
 * developer flags and its `authentication` section configures session
 * verification; neither belongs in a player-facing screen.
 *
 * **Changes apply at the next launch.**
 */
object ModuleViaFabricPlus : ClientModule(
    "ViaFabricPlus",
    ModuleCategories.MISC,
    state = true,
    notActivatable = true,
) {

    /** Remember the version you picked instead of asking every launch. */
    val saveProtocolVersion by boolean(
        "SaveSelectedVersion",
        store.readBoolean("general.save_selected_protocol_version") ?: true
    ).onChanged { write("general.save_selected_protocol_version" to it) }

    val showClassicLoading by boolean(
        "ClassicLoadingProgress",
        store.readBoolean("general.show_classic_loading_progress") ?: true
    ).onChanged { write("general.show_classic_loading_progress" to it) }

    /** Show the version a server advertises in the server list. */
    val showAdvertisedVersion by boolean(
        "ShowServerVersion",
        store.readBoolean("general.show_advertised_server_version") ?: true
    ).onChanged { write("general.show_advertised_server_version" to it) }

    val legacySkins by boolean(
        "SkinsInLegacyVersions",
        store.readBoolean("general.load_skins_and_skulls_in_legacy_versions") ?: true
    ).onChanged { write("general.load_skins_and_skulls_in_legacy_versions" to it) }

    val alphaInventoryActions by boolean(
        "AlphaInventoryActions",
        store.readBoolean("general.emulate_inventory_actions_in_alpha_versions") ?: true
    ).onChanged { write("general.emulate_inventory_actions_in_alpha_versions" to it) }

    val saveScrollPosition by boolean(
        "SaveScrollPosition",
        store.readBoolean("general.save_scroll_position_in_slot_screens") ?: true
    ).onChanged { write("general.save_scroll_position_in_slot_screens" to it) }

    /** Off in the mod's own default, and left that way here. */
    val blockConnections by boolean(
        "ExperimentalBlockConnections",
        store.readBoolean("general.experimental_block_connections") ?: false
    ).onChanged { write("general.experimental_block_connections" to it) }

    val removeBubblePop by boolean(
        "RemoveBubblePopSound",
        store.readBoolean("visual.remove_bubble_pop_sound") ?: false
    ).onChanged { write("visual.remove_bubble_pop_sound" to it) }

    val hideEmptyBubbles by boolean(
        "HideEmptyBubbleIcons",
        store.readBoolean("visual.hide_empty_bubble_icons") ?: false
    ).onChanged { write("visual.hide_empty_bubble_icons" to it) }

    val hideVillagerProfession by boolean(
        "HideVillagerProfession",
        store.readBoolean("visual.hide_villager_profession") ?: false
    ).onChanged { write("visual.hide_villager_profession" to it) }

    val bedrockReplacePort by boolean(
        "BedrockReplaceDefaultPort",
        store.readBoolean("bedrock.replace_default_port") ?: true
    ).onChanged { write("bedrock.replace_default_port" to it) }

    val bedrockExperimental by boolean(
        "BedrockExperimentalFeatures",
        store.readBoolean("bedrock.experimental_features") ?: true
    ).onChanged { write("bedrock.experimental_features" to it) }
}

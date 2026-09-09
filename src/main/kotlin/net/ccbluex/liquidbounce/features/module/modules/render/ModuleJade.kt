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

import net.ccbluex.liquidbounce.config.types.group.ValueGroup
import net.ccbluex.liquidbounce.features.bundled.LiveModConfig
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeBossBar
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeDisplayMode
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeFluidMode
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeIconMode
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeModName
import net.ccbluex.liquidbounce.features.module.modules.misc.JadePerspective
import net.ccbluex.liquidbounce.features.module.modules.misc.JadePetArmor
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeRegistryName
import net.ccbluex.liquidbounce.features.module.modules.misc.JadeTtsMode
import net.ccbluex.liquidbounce.features.module.modules.misc.JADE_ID
import net.ccbluex.liquidbounce.features.module.modules.misc.ModuleBundledMods
import net.ccbluex.liquidbounce.features.module.modules.misc.jadeBool
import net.ccbluex.liquidbounce.features.module.modules.misc.jadeEnum
import net.ccbluex.liquidbounce.features.module.modules.misc.jadeFloat
import net.ccbluex.liquidbounce.features.module.modules.misc.jadeInt
import net.ccbluex.liquidbounce.features.module.modules.misc.jadeStore

/**
 * Jade
 *
 * The tooltip that names whatever you are looking at, with its harvest tool, its
 * progress bars and its entity readouts.
 *
 * The mod is [Jade](https://modrinth.com/mod/jade), bundled rather than merged - it
 * is large, actively maintained and comprehensive.
 *
 * The switch is Jade's own `general.displayTooltip`, so off means the overlay does
 * not draw. Its six sub-groups stay nested here rather than becoming modules of
 * their own: they are Jade's settings, not separate features.
 *
 * **Changes apply at the next launch.**
 */
object ModuleJade : ClientModule(
    "Jade",
    ModuleCategories.RENDER,
    state = jadeBool("general.displayTooltip", true),
) {

    init {
        treeAll(General, Overlay, Content, Blocks, Entities, Accessibility)

        // Jade's own master flag, not a synthesised one: general.displayTooltip
        // false means the overlay does not draw at all. It was already bridged,
        // but as "Tooltip" three levels down under General, where nobody looking
        // to turn Jade off would find it. Same key, same write, asked where the
        // question is.
        enabledValue.onChanged { on ->
            write("general.displayTooltip" to on)

            // Live as well as saved. Jade keeps its config behind getters -
            // Jade.config() then general() - and exposes a real setter, so the
            // overlay stops drawing on the next frame rather than the next launch.
            LiveModConfig.callVia(
                "snownee.jade.Jade#config().general().setDisplayTooltip",
                on,
            )
        }
    }

    private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)

    /** What Jade looks at, and when it shows itself. */
    object General : ValueGroup("General") {
        val blocks by boolean("Blocks", jadeBool("general.displayBlocks", true))
            .onChanged { write("general.displayBlocks" to it) }

        val entities by boolean("Entities", jadeBool("general.displayEntities", true))
            .onChanged { write("general.displayEntities" to it) }

        val bosses by boolean("Bosses", jadeBool("general.displayBosses", true))
            .onChanged { write("general.displayBosses" to it) }

        /** Toggle with the key, hold the key, or a cut-down always-on readout. */
        val displayMode by enumChoice(
            "DisplayMode",
            jadeEnum(JadeDisplayMode.entries, "general.displayMode", JadeDisplayMode.TOGGLE)
        ).onChanged { write("general.displayMode" to it.key) }

        /** Whether looking at a fluid counts as looking at a block. */
        val fluidMode by enumChoice(
            "FluidMode",
            jadeEnum(JadeFluidMode.entries, "general.fluidMode", JadeFluidMode.ANY)
        ).onChanged { write("general.fluidMode" to it.key) }

        /** Trace from the camera or from the eyes - they differ in third person. */
        val perspective by enumChoice(
            "Perspective",
            jadeEnum(JadePerspective.entries, "general.perspectiveMode", JadePerspective.CAMERA)
        ).onChanged { write("general.perspectiveMode" to it.key) }

        /** Extra blocks of reach for the readout only. Interaction is unchanged. */
        val extendedReach by int("ExtendedReach", jadeInt("general.extendedReach", 0), 0..32)
            .onChanged { write("general.extendedReach" to it) }

        val modNameOnItems by boolean(
            "ModNameOnItemTooltips", jadeBool("general.itemModNameTooltip", true)
        ).onChanged { write("general.itemModNameTooltip" to it) }

        /** What gives way when the readout and a boss bar want the same space. */
        val bossBarOverlap by enumChoice(
            "BossBarOverlap",
            jadeEnum(JadeBossBar.entries, "general.bossBarOverlapMode", JadeBossBar.PUSH_DOWN)
        ).onChanged { write("general.bossBarOverlapMode" to it.key) }

        /** Report a disguised block as what it is pretending to be. */
        val builtinCamouflage by boolean(
            "BuiltinCamouflage", jadeBool("general.builtinCamouflage", true)
        ).onChanged { write("general.builtinCamouflage" to it) }

        val hideWhileTabList by boolean(
            "HideWhileTabList", jadeBool("general.hideFromTabList", true)
        ).onChanged { write("general.hideFromTabList" to it) }

        val hideInScreens by boolean("HideInScreens", jadeBool("general.hideFromGUIs", true))
            .onChanged { write("general.hideFromGUIs" to it) }

        private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)
    }

    /** Where the readout sits, and how it is drawn. */
    object Overlay : ValueGroup("Overlay") {
        /** Fraction across the screen, 0 left to 1 right. */
        val posX by float("PositionX", jadeFloat("overlay.overlayPosX", 0.5f), 0f..1f)
            .onChanged { write("overlay.overlayPosX" to it) }

        /** Fraction down the screen, 0 top to 1 bottom. */
        val posY by float("PositionY", jadeFloat("overlay.overlayPosY", 1f), 0f..1f)
            .onChanged { write("overlay.overlayPosY" to it) }

        /** Which point of the box the position refers to. */
        val anchorX by float("AnchorX", jadeFloat("overlay.overlayAnchorX", 0.5f), 0f..1f)
            .onChanged { write("overlay.overlayAnchorX" to it) }

        val anchorY by float("AnchorY", jadeFloat("overlay.overlayAnchorY", 0f), 0f..1f)
            .onChanged { write("overlay.overlayAnchorY" to it) }

        val scale by float("Scale", jadeFloat("overlay.overlayScale", 1f), 0.25f..2f)
            .onChanged { write("overlay.overlayScale" to it) }

        /** Shrink rather than overflow once the box passes this share of the screen. */
        val autoScaleThreshold by float(
            "AutoScaleThreshold", jadeFloat("overlay.autoScaleThreshold", 0.4f), 0f..1f
        ).onChanged { write("overlay.autoScaleThreshold" to it) }

        val backgroundAlpha by float("BackgroundAlpha", jadeFloat("overlay.alpha", 0.7f), 0f..1f)
            .onChanged { write("overlay.alpha" to it) }

        val icon by enumChoice(
            "Icon", jadeEnum(JadeIconMode.entries, "overlay.iconMode", JadeIconMode.TOP)
        ).onChanged { write("overlay.iconMode" to it.key) }

        val animation by boolean("Animation", jadeBool("overlay.animation", true))
            .onChanged { write("overlay.animation" to it) }

        /** Seconds the readout lingers after you look away. 0 hides it at once. */
        val disappearingDelay by float(
            "DisappearingDelay", jadeFloat("overlay.disappearingDelay", 0f), 0f..5f
        ).onChanged { write("overlay.disappearingDelay" to it) }

        private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)
    }

    /** Jade's own lines: what is named, and what identifying detail comes with it. */
    object Content : ValueGroup("Content") {
        val objectName by boolean("ObjectName", jadeBool("plugin.jade.object_name", true))
            .onChanged { write("plugin.jade.object_name" to it) }

        val modName by enumChoice(
            "ModName", jadeEnum(JadeModName.entries, "plugin.jade.mod_name", JadeModName.ON)
        ).onChanged { write("plugin.jade.mod_name" to it.key) }

        val modNameTranslated by boolean(
            "ModNameTranslated", jadeBool("plugin.jade.mod_name\\.translated", true)
        ).onChanged { write("plugin.jade.mod_name\\.translated" to it) }

        /** The registry id, e.g. `minecraft:oak_log`. */
        val registryName by enumChoice(
            "RegistryName",
            jadeEnum(JadeRegistryName.entries, "plugin.jade.registry_name", JadeRegistryName.OFF)
        ).onChanged { write("plugin.jade.registry_name" to it.key) }

        val registryNameSpecialIds by boolean(
            "RegistryNameSpecialIds", jadeBool("plugin.jade.registry_name\\.special", false)
        ).onChanged { write("plugin.jade.registry_name\\.special" to it) }

        val coordinates by boolean("Coordinates", jadeBool("plugin.jade.coordinates", false))
            .onChanged { write("plugin.jade.coordinates" to it) }

        /** Coordinates relative to you rather than absolute. */
        val coordinatesRelative by boolean(
            "CoordinatesRelative", jadeBool("plugin.jade.coordinates\\.rel", false)
        ).onChanged { write("plugin.jade.coordinates\\.rel" to it) }

        val distance by boolean("Distance", jadeBool("plugin.jade.distance", false))
            .onChanged { write("plugin.jade.distance" to it) }

        val blockStates by boolean("BlockStates", jadeBool("plugin.jade.block_states", false))
            .onChanged { write("plugin.jade.block_states" to it) }

        val blockProperties by boolean(
            "BlockProperties", jadeBool("plugin.jade.block_properties", false)
        ).onChanged { write("plugin.jade.block_properties" to it) }

        val blockFace by boolean("BlockFace", jadeBool("plugin.jade.block_face", false))
            .onChanged { write("plugin.jade.block_face" to it) }

        val lootTable by boolean("LootTable", jadeBool("plugin.jade.loot_table", false))
            .onChanged { write("plugin.jade.loot_table" to it) }

        private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)
    }

    /** What Jade reports about blocks. */
    object Blocks : ValueGroup("Blocks") {
        val harvestTool by boolean("HarvestTool", jadeBool("plugin.minecraft.harvest_tool", true))
            .onChanged { write("plugin.minecraft.harvest_tool" to it) }

        val showEffectiveTool by boolean(
            "ShowEffectiveTool", jadeBool("plugin.minecraft.harvest_tool\\.effective_tool", true)
        ).onChanged { write("plugin.minecraft.harvest_tool\\.effective_tool" to it) }

        val showUnbreakable by boolean(
            "ShowUnbreakable", jadeBool("plugin.minecraft.harvest_tool\\.show_unbreakable", false)
        ).onChanged { write("plugin.minecraft.harvest_tool\\.show_unbreakable" to it) }

        val harvestInCreative by boolean(
            "HarvestInCreative", jadeBool("plugin.minecraft.harvest_tool\\.creative", false)
        ).onChanged { write("plugin.minecraft.harvest_tool\\.creative" to it) }

        val harvestOnNewLine by boolean(
            "HarvestOnNewLine", jadeBool("plugin.minecraft.harvest_tool\\.new_line", false)
        ).onChanged { write("plugin.minecraft.harvest_tool\\.new_line" to it) }

        val breakingProgress by boolean(
            "BreakingProgress", jadeBool("plugin.minecraft.breaking_progress", true)
        ).onChanged { write("plugin.minecraft.breaking_progress" to it) }

        val cropProgress by boolean("CropProgress", jadeBool("plugin.minecraft.crop_progress", true))
            .onChanged { write("plugin.minecraft.crop_progress" to it) }

        val itemStorage by boolean("ItemStorage", jadeBool("plugin.minecraft.item_storage", true))
            .onChanged { write("plugin.minecraft.item_storage" to it) }

        val itemsPerLine by int(
            "ItemsPerLine", jadeInt("plugin.minecraft.item_storage\\.items_per_line", 9), 1..18
        ).onChanged { write("plugin.minecraft.item_storage\\.items_per_line" to it) }

        val fluidStorage by boolean("FluidStorage", jadeBool("plugin.minecraft.fluid_storage", true))
            .onChanged { write("plugin.minecraft.fluid_storage" to it) }

        val energyStorage by boolean("EnergyStorage", jadeBool("plugin.minecraft.energy_storage", true))
            .onChanged { write("plugin.minecraft.energy_storage" to it) }

        val redstone by boolean("Redstone", jadeBool("plugin.minecraft.redstone", true))
            .onChanged { write("plugin.minecraft.redstone" to it) }

        val mobSpawner by boolean("MobSpawner", jadeBool("plugin.minecraft.mob_spawner", true))
            .onChanged { write("plugin.minecraft.mob_spawner" to it) }

        val brewingStand by boolean("BrewingStand", jadeBool("plugin.minecraft.brewing_stand", true))
            .onChanged { write("plugin.minecraft.brewing_stand" to it) }

        val furnace by boolean("Furnace", jadeBool("plugin.minecraft.furnace", true))
            .onChanged { write("plugin.minecraft.furnace" to it) }

        val jukebox by boolean("Jukebox", jadeBool("plugin.minecraft.jukebox", true))
            .onChanged { write("plugin.minecraft.jukebox" to it) }

        val noteBlock by boolean("NoteBlock", jadeBool("plugin.minecraft.note_block", true))
            .onChanged { write("plugin.minecraft.note_block" to it) }

        val beehive by boolean("Beehive", jadeBool("plugin.minecraft.beehive", true))
            .onChanged { write("plugin.minecraft.beehive" to it) }

        val lectern by boolean("Lectern", jadeBool("plugin.minecraft.lectern", true))
            .onChanged { write("plugin.minecraft.lectern" to it) }

        val commandBlock by boolean("CommandBlock", jadeBool("plugin.minecraft.command_block", true))
            .onChanged { write("plugin.minecraft.command_block" to it) }

        /** Whether a TNT block is stable, and what would set it off. */
        val tntStability by boolean("TntStability", jadeBool("plugin.minecraft.tnt_stability", true))
            .onChanged { write("plugin.minecraft.tnt_stability" to it) }

        val waxed by boolean("Waxed", jadeBool("plugin.minecraft.waxed", true))
            .onChanged { write("plugin.minecraft.waxed" to it) }

        val playerHead by boolean("PlayerHead", jadeBool("plugin.minecraft.player_head", true))
            .onChanged { write("plugin.minecraft.player_head" to it) }

        val enchantmentPower by boolean(
            "EnchantmentPower", jadeBool("plugin.minecraft.enchantment_power", true)
        ).onChanged { write("plugin.minecraft.enchantment_power" to it) }

        private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)
    }

    /** What Jade reports about entities. */
    object Entities : ValueGroup("Entities") {
        val health by boolean("Health", jadeBool("plugin.minecraft.entity_health", true))
            .onChanged { write("plugin.minecraft.entity_health" to it) }

        /** Print `12/20` instead of drawing twenty hearts. */
        val healthAsNumbers by boolean(
            "HealthAsNumbers", jadeBool("plugin.minecraft.entity_health\\.show_fractions", false)
        ).onChanged { write("plugin.minecraft.entity_health\\.show_fractions" to it) }

        /** Above this much health, switch to a number rather than a wall of icons. */
        val healthIconLimit by int(
            "HealthIconLimit", jadeInt("plugin.minecraft.entity_health\\.max_for_render", 40), 0..100
        ).onChanged { write("plugin.minecraft.entity_health\\.max_for_render" to it) }

        val healthIconsPerLine by int(
            "HealthIconsPerLine", jadeInt("plugin.minecraft.entity_health\\.icons_per_line", 10), 1..40
        ).onChanged { write("plugin.minecraft.entity_health\\.icons_per_line" to it) }

        val armor by boolean("Armor", jadeBool("plugin.minecraft.entity_armor", true))
            .onChanged { write("plugin.minecraft.entity_armor" to it) }

        val armorIconLimit by int(
            "ArmorIconLimit", jadeInt("plugin.minecraft.entity_armor\\.max_for_render", 20), 0..100
        ).onChanged { write("plugin.minecraft.entity_armor\\.max_for_render" to it) }

        val potionEffects by boolean("PotionEffects", jadeBool("plugin.minecraft.potion_effects", true))
            .onChanged { write("plugin.minecraft.potion_effects" to it) }

        val potionEffectLimit by int(
            "PotionEffectLimit", jadeInt("plugin.minecraft.potion_effects\\.limit", 7), 1..16
        ).onChanged { write("plugin.minecraft.potion_effects\\.limit" to it) }

        val mobGrowth by boolean("MobGrowth", jadeBool("plugin.minecraft.mob_growth", true))
            .onChanged { write("plugin.minecraft.mob_growth" to it) }

        val mobBreeding by boolean("MobBreeding", jadeBool("plugin.minecraft.mob_breeding", true))
            .onChanged { write("plugin.minecraft.mob_breeding" to it) }

        val animalOwner by boolean("AnimalOwner", jadeBool("plugin.minecraft.animal_owner", true))
            .onChanged { write("plugin.minecraft.animal_owner" to it) }

        val petArmor by enumChoice(
            "PetArmor",
            jadeEnum(JadePetArmor.entries, "plugin.minecraft.pet_armor", JadePetArmor.SHOW_DAMAGEABLE)
        ).onChanged { write("plugin.minecraft.pet_armor" to it.key) }

        val villagerProfession by boolean(
            "VillagerProfession", jadeBool("plugin.minecraft.villager_profession", true)
        ).onChanged { write("plugin.minecraft.villager_profession" to it) }

        /** How far along a zombie villager's cure is. */
        val zombieVillager by boolean(
            "ZombieVillager", jadeBool("plugin.minecraft.zombie_villager", true)
        ).onChanged { write("plugin.minecraft.zombie_villager" to it) }

        val horseStats by boolean("HorseStats", jadeBool("plugin.minecraft.horse_stats", true))
            .onChanged { write("plugin.minecraft.horse_stats" to it) }

        /** What a sheared or milked mob will give next, and when. */
        val nextDrop by boolean("NextDrop", jadeBool("plugin.minecraft.next_entity_drop", true))
            .onChanged { write("plugin.minecraft.next_entity_drop" to it) }

        val itemFrame by boolean("ItemFrame", jadeBool("plugin.minecraft.item_frame", true))
            .onChanged { write("plugin.minecraft.item_frame" to it) }

        val armorStand by boolean("ArmorStand", jadeBool("plugin.minecraft.armor_stand", true))
            .onChanged { write("plugin.minecraft.armor_stand" to it) }

        val painting by boolean("Painting", jadeBool("plugin.minecraft.painting", true))
            .onChanged { write("plugin.minecraft.painting" to it) }

        private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)
    }

    /** Jade's accessibility options, including its screen reader. */
    object Accessibility : ValueGroup("Accessibility") {
        val textToSpeech by boolean(
            "TextToSpeech", jadeBool("accessibility.enableTextToSpeech", false)
        ).onChanged { write("accessibility.enableTextToSpeech" to it) }

        val textToSpeechMode by enumChoice(
            "TextToSpeechMode",
            jadeEnum(JadeTtsMode.entries, "accessibility.ttsMode", JadeTtsMode.TOGGLE)
        ).onChanged { write("accessibility.ttsMode" to it.key) }

        val narrateKeys by boolean("NarrateKeys", jadeBool("accessibility.narrateKeys", false))
            .onChanged { write("accessibility.narrateKeys" to it) }

        /** Mirror the readout for a left-handed layout. */
        val flipMainHand by boolean("FlipMainHand", jadeBool("accessibility.flipMainHand", false))
            .onChanged { write("accessibility.flipMainHand" to it) }

        val textBackgroundOpacity by float(
            "TextBackgroundOpacity", jadeFloat("accessibility.textBackgroundOpacity", 0f), 0f..1f
        ).onChanged { write("accessibility.textBackgroundOpacity" to it) }

        private fun write(vararg pairs: Pair<String, Any>) = ModuleBundledMods.applyTo(jadeStore, JADE_ID, *pairs)
    }
}

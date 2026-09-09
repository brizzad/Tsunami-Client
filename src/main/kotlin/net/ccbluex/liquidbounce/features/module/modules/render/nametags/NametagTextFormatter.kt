/*
 * This file is part of LiquidBounce (https://github.com/CCBlueX/LiquidBounce)
 *
 * Copyright (c) 2015 - 2026 CCBlueX
 *
 * LiquidBounce is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LiquidBounce is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LiquidBounce. If not, see <https://www.gnu.org/licenses/>.
 */
package net.ccbluex.liquidbounce.features.module.modules.render.nametags

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet
import net.ccbluex.liquidbounce.config.types.group.ValueGroup
import net.ccbluex.liquidbounce.config.types.list.Tagged
import net.ccbluex.liquidbounce.utils.text.asPlainText
import net.ccbluex.liquidbounce.features.tsunamiservice.EmblemHolders
import net.ccbluex.liquidbounce.utils.text.joinToText
import net.ccbluex.liquidbounce.utils.client.player
import net.ccbluex.liquidbounce.utils.text.textOf
import net.ccbluex.liquidbounce.utils.combat.EntityTaggingManager
import net.ccbluex.liquidbounce.utils.entity.ping
import net.ccbluex.liquidbounce.utils.entity.shortName
import net.ccbluex.liquidbounce.utils.text.PlainText
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.GameType
import kotlin.math.roundToInt

internal object NametagTextFormatter : ValueGroup("Text") {

    private val COUNT_STYLE = Style.EMPTY.applyFormats(ChatFormatting.AQUA, ChatFormatting.BOLD)

    private val BOT_STYLE = Style.EMPTY.applyFormats(ChatFormatting.RED, ChatFormatting.BOLD)

    /**
     * The emblem drawn beside a Tsunami user's name.
     *
     * A wave, in the client's own accent blue. Text rather than a texture so it
     * inherits the nametag's scaling, shadow and background for free - a sprite
     * here would need its own placement pass and would still be wrong at the
     * first font size nobody tested.
     */
    private val EMBLEM_TEXT = "\u3030".asPlainText(
        Style.EMPTY.withColor(TextColor.fromRgb(0x1FA8FF))
    )

    private val BABY_TEXT = "Baby ".asPlainText()

    private val BOT_TEXT = "Bot".asPlainText(BOT_STYLE)

    private val leftBracket = "[".asPlainText(ChatFormatting.GRAY)
    private val rightBracket = "]".asPlainText(ChatFormatting.GRAY)

    private val parts by multiEnumChoice(
        "Parts",
        ObjectLinkedOpenHashSet(Part.entries),
        canBeNone = false
    )

    private enum class Part(override val tag: String) : Tagged {
        DISTANCE("Distance") {
            override fun apply(entity: Entity): Component? {
                if (entity === player) return null

                val playerDistanceRounded = player.distanceTo(entity).roundToInt()
                return "${playerDistanceRounded}m".asPlainText(ChatFormatting.GRAY)
            }
        },

        PING("Ping") {
            override fun apply(entity: Entity): Component? {
                if (entity !is Player) return null

                val playerPing = entity.ping

                val coloringBasedOnPing = when {
                    playerPing > 200 -> ChatFormatting.RED
                    playerPing > 100 -> ChatFormatting.YELLOW
                    else -> ChatFormatting.GREEN
                }

                return textOf(
                    leftBracket,
                    "${playerPing}ms".asPlainText(coloringBasedOnPing),
                    rightBracket,
                )
            }
        },

        /**
         * Marks other people running Tsunami, the way Lunar badges its own.
         *
         * The set of holders is downloaded once and answered locally, so wearing
         * this costs nobody a report of who they play with - see [EmblemHolders]
         * for why that direction was chosen over a per-player lookup.
         *
         * Draws nothing until that set has arrived, which today is always: no
         * service is deployed, so [EmblemHolders.loaded] stays false and this
         * part is silently absent rather than wrong.
         */
        TSUNAMI("Tsunami") {
            override fun apply(entity: Entity): Component? {
                if (entity !is Player || !EmblemHolders.loaded) {
                    return null
                }
                return EMBLEM_TEXT.takeIf { EmblemHolders.contains(entity.uuid) }
            }
        },

        NAME("Name") {
            override fun apply(entity: Entity): Component {
                val isBaby = entity is LivingEntity && entity.isBaby

                // Optimized entity.getDisplayName()
                val displayName = entity.team?.getFormattedName(entity.name) ?: entity.name

                val coloredName = entity.nameColor?.let { nameColor ->
                    displayName.copy().withColor(nameColor)
                } ?: displayName

                return when {
                    isBaby -> textOf(BABY_TEXT, coloredName)
                    else -> coloredName
                }
            }
        },

        GAME_MODE("GameMode") {
            override fun apply(entity: Entity): Component? {
                if (entity !is Player) return null

                val gameMode = entity.gameMode() ?: return null

                val gameModeColor = when (gameMode) {
                    GameType.SURVIVAL -> ChatFormatting.GREEN
                    GameType.CREATIVE -> ChatFormatting.RED
                    GameType.ADVENTURE -> ChatFormatting.YELLOW
                    GameType.SPECTATOR -> ChatFormatting.GRAY
                }

                return textOf(
                    leftBracket,
                    gameMode.shortName().asPlainText(gameModeColor),
                    rightBracket,
                )
            }
        },

        BOT_MARK("BotMark") {
            override fun apply(entity: Entity): Component? {
                return if (entity.isBot) BOT_TEXT else null
            }
        };

        abstract fun apply(entity: Entity): Component?
    }

    fun format(entity: Entity): Component {
        return parts.mapNotNull { it.apply(entity) }.joinToText(PlainText.SPACE)
    }

}

private val Entity.isBot get() = false

private val Entity.nameColor: TextColor?
    get() = when {
        isBot -> ChatFormatting.DARK_AQUA.toTextColor()
        isShiftKeyDown -> ChatFormatting.DARK_RED.toTextColor()
        else -> EntityTaggingManager.getTag(this).color?.toTextColor()
    }

private fun ChatFormatting.toTextColor(): TextColor {
    return TextColor.fromLegacyFormat(this)!!
}

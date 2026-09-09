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
package net.ccbluex.liquidbounce.features.command.commands.client

import net.ccbluex.liquidbounce.features.command.Command
import net.ccbluex.liquidbounce.features.command.CommandManager
import net.ccbluex.liquidbounce.features.command.builder.CommandBuilder
import net.ccbluex.liquidbounce.features.command.builder.ParameterBuilder
import net.ccbluex.liquidbounce.features.profiles.ProfileManager
import net.ccbluex.liquidbounce.utils.client.MessageMetadata
import net.ccbluex.liquidbounce.utils.client.chat
import net.ccbluex.liquidbounce.utils.client.clickablePath
import net.ccbluex.liquidbounce.utils.client.highlight
import net.ccbluex.liquidbounce.utils.client.markAsError
import net.ccbluex.liquidbounce.utils.client.onClick
import net.ccbluex.liquidbounce.utils.client.onHover
import net.ccbluex.liquidbounce.utils.client.regular
import net.ccbluex.liquidbounce.utils.client.variable
import net.ccbluex.liquidbounce.utils.text.asPlainText
import net.ccbluex.liquidbounce.utils.text.plus
import net.ccbluex.liquidbounce.utils.text.textOf
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.HoverEvent
import net.minecraft.util.Util

/**
 * `.profile` - the command half of the profile system.
 *
 * The GUI (ClickGUI → Profiles) is where anybody will actually do this, and it
 * is the surface that has to be discoverable. This exists because typing
 * `.profile load pvp` between rounds is faster than opening a menu, and because
 * every other feature in this client has a command surface.
 *
 * Both sit on [ProfileManager] and neither owns any logic.
 */
object CommandProfile : Command.Factory {

    private val metadata = MessageMetadata(id = "CProfile#info")

    override fun createCommand(): Command = CommandBuilder
        .begin("profile")
        .alias("profiles")
        .hub()
        .subcommand(listSubcommand())
        .subcommand(saveSubcommand())
        .subcommand(loadSubcommand())
        .subcommand(deleteSubcommand())
        .subcommand(folderSubcommand())
        .build()

    /**
     * Autocompletes from the folder rather than from a cached list: a profile a
     * friend just sent you should be loadable the moment it lands, without
     * restarting the game to notice it.
     */
    private fun nameParameter(required: Boolean) = ParameterBuilder
        .begin<String>("name")
        .verifiedBy(ParameterBuilder.STRING_VALIDATOR)
        .autocompletedFrom { ProfileManager.list().map { it.name } }
        .apply { if (required) required() else optional() }
        .build()

    private fun listSubcommand() = CommandBuilder
        .begin("list")
        .handler {
            val profiles = ProfileManager.list()

            if (profiles.isEmpty()) {
                chat(regular("No profiles yet. Save one with "), variable(usage("save <name>")), metadata = metadata)
                return@handler
            }

            chat(highlight("${profiles.size} profile(s):"), metadata = metadata)

            for (profile in profiles) {
                if (!profile.readable) {
                    chat(
                        markAsError("⬥ ${profile.name} - ${profile.error}"),
                        metadata = metadata,
                    )
                    continue
                }

                val hover = textOf(
                    "Click to load ".asPlainText(ChatFormatting.GRAY),
                    profile.name.asPlainText(ChatFormatting.AQUA),
                    "\n".asPlainText(),
                    "${profile.enabledModules.size} of ${profile.moduleCount} modules on"
                        .asPlainText(ChatFormatting.GRAY),
                )

                chat(
                    "⬥ ".asPlainText(ChatFormatting.BLUE),
                    variable(profile.name)
                        .onClick(ClickEvent.SuggestCommand(usage("load ${profile.name}")))
                        .onHover(HoverEvent.ShowText(hover)),
                    regular(if (profile.name == ProfileManager.active) " (active)" else ""),
                    regular(" - ${profile.enabledModules.size} on"),
                    regular(profile.savedAt?.let { ", saved $it" } ?: ""),
                    metadata = metadata,
                )
            }
        }
        .build()

    /**
     * Overwrites without a confirmation flag, unlike `.localconfig save`.
     *
     * Saving over the profile you are working on is the common case, not the
     * dangerous one - and the dangerous one is covered, because the name is
     * autocompleted from what exists, so typing a name that is already taken is
     * usually deliberate.
     */
    private fun saveSubcommand() = CommandBuilder
        .begin("save")
        .alias("create")
        .parameter(nameParameter(required = true))
        .handler {
            val name = args[0] as String

            runCatching { ProfileManager.save(name) }
                .onSuccess { profile ->
                    chat(
                        regular("Saved "), variable(profile.name),
                        regular(" - ${profile.enabledModules.size} module(s) on."),
                        metadata = metadata,
                    )
                }
                .onFailure { chat(markAsError(it.message ?: "Could not save."), metadata = metadata) }
        }
        .build()

    private fun loadSubcommand() = CommandBuilder
        .begin("load")
        .alias("use")
        .parameter(nameParameter(required = true))
        .handler {
            val name = args[0] as String

            runCatching { ProfileManager.load(name) }
                .onSuccess { profile ->
                    chat(
                        regular("Loaded "), variable(profile.name),
                        regular(" - ${profile.enabledModules.size} module(s) on."),
                        metadata = metadata,
                    )
                }
                .onFailure { chat(markAsError(it.message ?: "Could not load."), metadata = metadata) }
        }
        .build()

    private fun deleteSubcommand() = CommandBuilder
        .begin("delete")
        .alias("remove")
        .parameter(nameParameter(required = true))
        .handler {
            val name = args[0] as String

            runCatching { ProfileManager.delete(name) }
                .onSuccess { chat(regular("Deleted "), variable(name), regular("."), metadata = metadata) }
                .onFailure { chat(markAsError(it.message ?: "Could not delete."), metadata = metadata) }
        }
        .build()

    /**
     * The share button. Sending a profile is copying a file out of here, and
     * installing one is copying a file into here - so the folder is the whole
     * import/export story and it only has to be reachable.
     */
    private fun folderSubcommand() = CommandBuilder
        .begin("folder")
        .alias("browse")
        .handler {
            Util.getPlatform().openFile(ProfileManager.folder)
            chat(
                regular("Profiles live in "), clickablePath(ProfileManager.folder),
                metadata = metadata,
            )
        }
        .build()

    private fun usage(rest: String) = "${CommandManager.GlobalSettings.prefix}profile $rest"
}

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
package net.ccbluex.liquidbounce.features.command.commands.client

import net.ccbluex.liquidbounce.features.command.Command
import net.ccbluex.liquidbounce.features.command.builder.CommandBuilder
import net.ccbluex.liquidbounce.features.command.builder.ParameterBuilder
import net.ccbluex.liquidbounce.features.tsunamiservice.PackInstaller
import net.ccbluex.liquidbounce.features.tsunamiservice.TsunamiService
import net.ccbluex.liquidbounce.utils.client.MessageMetadata
import net.ccbluex.liquidbounce.utils.client.chat
import net.ccbluex.liquidbounce.utils.client.markAsError
import net.ccbluex.liquidbounce.utils.client.regular
import net.ccbluex.liquidbounce.utils.client.variable
import kotlin.concurrent.thread

/**
 * The Phase 2 pack browser, as a command surface.
 *
 * Deliberately not a ClickGUI screen yet: Phase 2 exists to prove the pipe -
 * browse, download, verify, install - and a command does that without a Svelte
 * build. The UI is the obvious next piece of work, and it can sit on exactly
 * these calls.
 *
 * There is no submit and no upload subcommand, and there should not be one until
 * Phase 3 is off hold.
 */
object CommandPacks : Command.Factory {

    private val metadata = MessageMetadata(id = "CPacks#info")

    override fun createCommand(): Command = CommandBuilder
        .begin("packs")
        .hub()
        .subcommand(loginSubcommand())
        .subcommand(whoamiSubcommand())
        .subcommand(listSubcommand())
        .subcommand(installSubcommand())
        .subcommand(installedSubcommand())
        .build()

    /**
     * Runs the Mojang handshake. Off-thread because it makes two network calls
     * and the render thread must not wait on Mojang.
     */
    private fun loginSubcommand() = CommandBuilder
        .begin("login")
        .handler {
            chat(regular("Verifying with Mojang…"), metadata = metadata)
            thread(name = "tsunami-service-login") {
                runCatching { TsunamiService.login() }
                    .onSuccess {
                        chat(
                            regular("Signed in as "), variable(it.username),
                            regular(" ("), variable(it.role), regular(")"),
                            metadata = metadata,
                        )
                    }
                    .onFailure {
                        chat(markAsError("Sign-in failed: ${it.message}"), metadata = metadata)
                    }
            }
        }
        .build()

    private fun whoamiSubcommand() = CommandBuilder
        .begin("whoami")
        .handler {
            val account = TsunamiService.account
            if (account == null) {
                chat(regular("Not signed in. Use "), variable(".packs login"), metadata = metadata)
            } else {
                chat(
                    regular("Signed in as "), variable(account.username),
                    regular(" / "), variable(account.uuid),
                    regular(" ("), variable(account.role), regular(")"),
                    metadata = metadata,
                )
            }
        }
        .build()

    private fun listSubcommand() = CommandBuilder
        .begin("list")
        .parameter(
            ParameterBuilder.begin<String>("query")
                .verifiedBy(ParameterBuilder.STRING_VALIDATOR)
                .optional()
                .build()
        )
        .handler {
            val query = args.getOrNull(0) as? String
            thread(name = "tsunami-service-list") {
                runCatching { TsunamiService.packs(query) }
                    .onSuccess { packs ->
                        if (packs.isEmpty()) {
                            chat(regular("No packs matched."), metadata = metadata)
                            return@onSuccess
                        }
                        chat(regular("${packs.size} pack(s):"), metadata = metadata)
                        for (pack in packs) {
                            val version = pack.latest
                            val installed = version != null &&
                                PackInstaller.isInstalled(pack.slug, version.version)
                            chat(
                                regular("  "),
                                variable(pack.slug),
                                regular("  ${version?.version ?: "-"}  "),
                                regular(pack.summary),
                                if (installed) variable("  [installed]") else regular(""),
                                metadata = metadata,
                            )
                        }
                    }
                    .onFailure {
                        chat(markAsError("Could not reach the service: ${it.message}"), metadata = metadata)
                    }
            }
        }
        .build()

    private fun installSubcommand() = CommandBuilder
        .begin("install")
        .parameter(
            ParameterBuilder.begin<String>("slug")
                .verifiedBy(ParameterBuilder.STRING_VALIDATOR)
                .required()
                .build()
        )
        .handler {
            val slug = args[0] as String
            thread(name = "tsunami-service-install") {
                runCatching {
                    val pack = TsunamiService.pack(slug)
                    val version = pack.latest
                        ?: throw TsunamiService.ServiceException("$slug has no versions")
                    chat(
                        regular("Downloading "), variable("${pack.title} ${version.version}"),
                        regular(" (${version.sizeBytes} bytes)…"),
                        metadata = metadata,
                    )
                    PackInstaller.install(pack, version) to version
                }
                    .onSuccess { (file, version) ->
                        chat(
                            regular("Installed "), variable(file.name),
                            regular(" — digest verified ("), variable(version.sha256.take(12) + "…"),
                            regular("). Select it in Options → Resource Packs."),
                            metadata = metadata,
                        )
                    }
                    .onFailure {
                        chat(markAsError("Install failed: ${it.message}"), metadata = metadata)
                    }
            }
        }
        .build()

    private fun installedSubcommand() = CommandBuilder
        .begin("installed")
        .handler {
            val files = PackInstaller.resourcePackDir
                .listFiles { f -> f.isFile && f.name.startsWith("tsunami-") }
                ?.sortedBy { it.name }
                .orEmpty()

            if (files.isEmpty()) {
                chat(regular("No Tsunami packs installed."), metadata = metadata)
            } else {
                chat(regular("${files.size} installed:"), metadata = metadata)
                files.forEach {
                    chat(regular("  "), variable(it.name), regular("  ${it.length()} bytes"), metadata = metadata)
                }
            }
        }
        .build()
}

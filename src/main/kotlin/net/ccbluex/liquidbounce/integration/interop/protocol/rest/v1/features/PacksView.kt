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
package net.ccbluex.liquidbounce.integration.interop.protocol.rest.v1.features

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.withContext
import net.ccbluex.liquidbounce.features.tsunamiservice.PackInstaller
import net.ccbluex.liquidbounce.features.tsunamiservice.PackLibrary
import net.ccbluex.liquidbounce.features.tsunamiservice.TsunamiService
import net.ccbluex.liquidbounce.utils.kotlin.MinecraftDispatcher
import java.io.File

/**
 * What the pack browser is shown, separated from how it asks.
 *
 * Split out of `PacksFunctions.kt` because the two answer different questions -
 * that file decides what a request is allowed to do, this one decides what a
 * pack looks like once it has been merged with the disk. Keeping the merge here
 * also keeps it in one place: every route that returns pack state goes through
 * these.
 */

internal fun TsunamiService.AccountView.toJson() = JsonObject().apply {
    addProperty("uuid", uuid)
    addProperty("username", username)
    addProperty("role", role)
    addProperty("status", status)
}

internal fun TsunamiService.PackVersionView.toJson() = JsonObject().apply {
    addProperty("version", version)
    addProperty("sha256", sha256)
    addProperty("sizeBytes", sizeBytes)
    addProperty("mcVersions", mcVersions)
}

/**
 * One pack, merged with what is actually on this machine.
 *
 * The catalogue says what exists and the disk says what you have; a browser that
 * shows only the first is a list, not a library. `installedVersion` is
 * deliberately the *version* rather than a boolean, so a pack that has moved on
 * since you installed it can say so.
 */
internal fun TsunamiService.PackView.toJson(states: Map<String, PackLibrary.State>) = JsonObject().apply {
    addProperty("slug", slug)
    addProperty("title", title)
    addProperty("summary", summary)
    addProperty("author", author)

    val versionArray = JsonArray(versions.size)
    versions.forEach { versionArray.add(it.toJson()) }
    add("versions", versionArray)
    addProperty("latest", latest?.version)

    val installed = versions.lastOrNull { PackInstaller.isInstalled(slug, it.version) }
    addProperty("installedVersion", installed?.version)

    val file = installed?.let { PackInstaller.installedFile(slug, it.version) }
    addProperty("installedFile", file?.name)

    val state = file?.let { states[it.name] }
    addProperty("applied", state?.applied ?: false)
    addProperty("compatibility", state?.compatibility?.name)
}

internal fun installedFiles(): List<File> =
    PackInstaller.resourcePackDir
        .listFiles { file -> file.isFile && file.name.startsWith("tsunami-") && file.extension == "zip" }
        ?.sortedBy { it.name }
        .orEmpty()

/**
 * Reads the game's opinion of every installed Tsunami pack in one hop.
 *
 * One trip to the render thread rather than one per pack: this runs on every
 * refresh of the browser, and a per-pack hop would put the responsiveness of the
 * whole list at the mercy of how many packs someone has.
 */
internal suspend fun packStates(): Map<String, PackLibrary.State> = withContext(MinecraftDispatcher) {
    PackLibrary.reload()
    installedFiles().associate { it.name to PackLibrary.stateOf(it) }
}

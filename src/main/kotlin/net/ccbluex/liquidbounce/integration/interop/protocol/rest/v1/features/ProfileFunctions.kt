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
package net.ccbluex.liquidbounce.integration.interop.protocol.rest.v1.features

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.ccbluex.liquidbounce.features.profiles.ProfileManager
import net.ccbluex.liquidbounce.integration.interop.badRequest
import net.ccbluex.liquidbounce.utils.kotlin.MinecraftDispatcher
import net.minecraft.util.Util

/**
 * The Profiles view's half of the interop API.
 *
 * A thin proxy over [ProfileManager], the same way `PacksFunctions` is a thin
 * proxy over the pack installer. Two rules it keeps:
 *
 * * **Reads go to [Dispatchers.IO], writes that touch the client go to
 *   [MinecraftDispatcher].** Loading a profile enables and disables modules,
 *   which fires their `onToggled` - that has to happen on the render thread or
 *   it races with whatever the game is drawing.
 * * **The name is validated by [ProfileManager.fileOf], not here.** Any name
 *   that arrives over HTTP is untrusted, and there is exactly one place that
 *   decides what a profile name may be. Duplicating that check would be two
 *   places to get it wrong.
 */

private data class NameRequest(val name: String)

private fun ProfileManager.Profile.toJson() = JsonObject().apply {
    addProperty("name", name)
    addProperty("author", author)
    addProperty("clientVersion", clientVersion)
    addProperty("savedAt", savedAt)
    addProperty("moduleCount", moduleCount)
    addProperty("enabledCount", enabledModules.size)
    addProperty("sizeBytes", sizeBytes)
    addProperty("error", error)
    add("enabledModules", JsonArray(enabledModules.size).apply { enabledModules.forEach(::add) })
}

// GET /api/v1/client/profiles
private fun Route.getProfiles() = get {
    val profiles = withContext(Dispatchers.IO) { ProfileManager.list() }

    call.respond(JsonObject().apply {
        addProperty("active", ProfileManager.active)
        addProperty("folder", ProfileManager.folder.absolutePath)
        add("profiles", JsonArray(profiles.size).apply { profiles.forEach { add(it.toJson()) } })
    })
}

// POST /api/v1/client/profiles/save
private fun Route.postSave() = post("/save") {
    val name = call.receive<NameRequest>().name

    /*
     * On the render thread, because serializing the module tree reads values
     * that a running module may be writing. It is a few milliseconds of work on
     * a tree that is already in memory - the file write is the slow part, and
     * that is the OS's problem, not a frame's.
     */
    val profile = runCatching {
        withContext(MinecraftDispatcher) { ProfileManager.save(name) }
    }.getOrElse { call.badRequest(it.message ?: "could not save") }

    call.respond(profile.toJson())
}

// POST /api/v1/client/profiles/load
private fun Route.postLoad() = post("/load") {
    val name = call.receive<NameRequest>().name

    val profile = runCatching {
        withContext(MinecraftDispatcher) { ProfileManager.load(name) }
    }.getOrElse { call.badRequest(it.message ?: "could not load") }

    call.respond(profile.toJson())
}

// POST /api/v1/client/profiles/delete
private fun Route.postDelete() = post("/delete") {
    val name = call.receive<NameRequest>().name

    runCatching {
        withContext(Dispatchers.IO) { ProfileManager.delete(name) }
    }.getOrElse { call.badRequest(it.message ?: "could not delete") }

    call.respond(HttpStatusCode.NoContent)
}

/**
 * Opens the profiles folder in the system file manager.
 *
 * This is the whole of import and export. A profile arrives as a file from
 * Discord and leaves as a file to Discord, so the useful thing a button can do
 * is put the player in front of the folder - which is also the one thing a page
 * inside the game cannot do for itself.
 */
// POST /api/v1/client/profiles/folder
private fun Route.postFolder() = post("/folder") {
    withContext(MinecraftDispatcher) { Util.getPlatform().openFile(ProfileManager.folder) }
    call.respond(HttpStatusCode.NoContent)
}

internal fun Route.profileRoutes() = route("/profiles") {
    getProfiles()
    postSave()
    postLoad()
    postDelete()
    postFolder()
}

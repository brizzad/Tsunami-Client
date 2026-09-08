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
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.ccbluex.liquidbounce.features.tsunamiservice.PackInstaller
import net.ccbluex.liquidbounce.features.tsunamiservice.PackLibrary
import net.ccbluex.liquidbounce.features.tsunamiservice.TsunamiService
import net.ccbluex.liquidbounce.integration.interop.badRequest
import net.ccbluex.liquidbounce.integration.interop.serviceUnavailable
import net.ccbluex.liquidbounce.utils.kotlin.MinecraftDispatcher
import java.io.File

/**
 * The pack browser's half of the interop API.
 *
 * This is a *proxy*, and deliberately a thin one: the theme runs in a browser
 * that has no business holding a session token or reaching the service directly,
 * so every call goes through the client, which already knows how to sign in and
 * how to verify a download. [TsunamiService] and [PackInstaller] do the work;
 * nothing here re-implements any of it.
 *
 * Three rules this file keeps:
 *
 * * **Nothing blocks the render thread.** Service calls run on [Dispatchers.IO];
 *   the few lines that must touch Minecraft's pack repository hop to
 *   [MinecraftDispatcher] and hop straight back.
 * * **A pack already on disk is identified by its file name, and that name is
 *   validated as an identity rather than resolved as a path.** See [installedPack].
 * * **There is no submit and no upload route**, and there must not be one until
 *   Phase 3 is off hold. A GUI is exactly where one would get added to make a
 *   demo look complete.
 */

private data class InstallRequest(val slug: String, val version: String)

private data class FileRequest(val file: String)

private data class ApplyRequest(val file: String, val applied: Boolean)

/**
 * Resolves a file name the browser sent back to us.
 *
 * The interop server listens on localhost and any page in the embedded browser
 * can reach it, so a name that arrives over HTTP is untrusted input even though
 * the only page that should be sending one is ours. Anything that could name a
 * file outside `resourcepacks/`, or a file we did not install, is refused
 * outright rather than normalised - there is no legitimate request this rejects.
 */
private suspend fun ApplicationCall.installedPack(name: String): File {
    if (name != File(name).name || !name.startsWith("tsunami-") || !name.endsWith(".zip")) {
        badRequest("not a Tsunami pack file: $name")
    }

    val file = File(PackInstaller.resourcePackDir, name)
    if (!file.isFile) {
        badRequest("$name is not installed")
    }

    return file
}

// GET /api/v1/client/packs
private fun Route.getPacks() = get {
    val states = packStates()
    val response = JsonObject()

    response.addProperty("baseUrl", TsunamiService.baseUrl)
    response.add("account", TsunamiService.account?.toJson())

    /*
     * A service that is down must not empty the browser. The catalogue half
     * fails with a reason the UI can show, and the installed half is read from
     * disk and answers regardless - so the packs you already have stay visible
     * and stay toggleable while the service is unreachable.
     */
    val packs = runCatching { withContext(Dispatchers.IO) { TsunamiService.packs() } }

    response.addProperty("reachable", packs.isSuccess)
    response.addProperty("error", packs.exceptionOrNull()?.message)

    val catalogue = packs.getOrDefault(emptyList())
    val packArray = JsonArray(catalogue.size)
    catalogue.forEach { packArray.add(it.toJson(states)) }
    response.add("packs", packArray)

    /*
     * Files in resourcepacks/ that the catalogue does not account for - a pack
     * withdrawn upstream, or one left over from an older version. They are
     * listed so they can be turned off and deleted; without this they are
     * invisible here and unexplained in the vanilla screen.
     */
    val known = catalogue.flatMap { pack ->
        pack.versions.map { PackInstaller.installedFile(pack.slug, it.version).name }
    }.toSet()

    val orphanArray = JsonArray()
    for (file in installedFiles()) {
        if (file.name in known) {
            continue
        }

        orphanArray.add(JsonObject().apply {
            addProperty("file", file.name)
            addProperty("sizeBytes", file.length())
            addProperty("applied", states[file.name]?.applied ?: false)
            addProperty("compatibility", states[file.name]?.compatibility?.name)
        })
    }
    response.add("orphans", orphanArray)

    call.respond(response)
}

// POST /api/v1/client/packs/login
private fun Route.postLogin() = post("/login") {
    val account = runCatching { withContext(Dispatchers.IO) { TsunamiService.login() } }
        .getOrElse { call.serviceUnavailable(it.message ?: "sign-in failed") }

    call.respond(account.toJson())
}

// POST /api/v1/client/packs/logout
private fun Route.postLogout() = post("/logout") {
    TsunamiService.logout()
    call.respond(HttpStatusCode.NoContent)
}

// POST /api/v1/client/packs/install
private fun Route.postInstall() = post("/install") {
    val request = call.receive<InstallRequest>()

    val installed = runCatching {
        withContext(Dispatchers.IO) {
            val pack = TsunamiService.pack(request.slug)
            val version = pack.versions.firstOrNull { it.version == request.version }
                ?: throw TsunamiService.ServiceException("${request.slug} has no version ${request.version}")

            PackInstaller.install(pack, version)
        }
    }.getOrElse { call.badRequest(it.message ?: "install failed") }

    /*
     * Installed is not the same as visible. Rescanning here is what makes the
     * pack appear in the vanilla resource pack screen too, without the player
     * having to open and close it to shake the folder.
     */
    val state = withContext(MinecraftDispatcher) {
        PackLibrary.reload()
        PackLibrary.stateOf(installed)
    }

    call.respond(JsonObject().apply {
        addProperty("file", installed.name)
        addProperty("sizeBytes", installed.length())
        addProperty("applied", state.applied)
        addProperty("compatibility", state.compatibility.name)
    })
}

// POST /api/v1/client/packs/uninstall
private fun Route.postUninstall() = post("/uninstall") {
    val file = call.installedPack(call.receive<FileRequest>().file)

    // Deselect before deleting, or options.txt keeps a line pointing at a file
    // that is no longer there and the game complains on the next start.
    withContext(MinecraftDispatcher) { PackLibrary.forget(file) }

    if (!file.delete()) {
        call.badRequest("could not delete ${file.name}")
    }

    withContext(MinecraftDispatcher) { PackLibrary.reload() }
    call.respond(HttpStatusCode.NoContent)
}

// POST /api/v1/client/packs/apply
private fun Route.postApply() = post("/apply") {
    val request = call.receive<ApplyRequest>()
    val file = call.installedPack(request.file)

    val state = withContext(MinecraftDispatcher) {
        PackLibrary.setApplied(file, request.applied)
        PackLibrary.stateOf(file)
    }

    call.respond(JsonObject().apply {
        addProperty("applied", state.applied)
        addProperty("compatibility", state.compatibility.name)
    })
}

internal fun Route.packRoutes() = route("/packs") {
    getPacks()
    postLogin()
    postLogout()
    postInstall()
    postUninstall()
    postApply()
}

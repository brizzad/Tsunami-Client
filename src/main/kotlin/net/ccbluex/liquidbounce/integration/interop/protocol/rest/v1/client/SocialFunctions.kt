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
package net.ccbluex.liquidbounce.integration.interop.protocol.rest.v1.client

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.withContext
import net.ccbluex.liquidbounce.api.core.formatAvatarUrl
import net.ccbluex.liquidbounce.config.ConfigSystem
import net.ccbluex.liquidbounce.features.misc.FriendManager
import net.ccbluex.liquidbounce.features.tsunamiservice.EmblemHolders
import net.ccbluex.liquidbounce.integration.interop.badRequest
import net.ccbluex.liquidbounce.utils.kotlin.MinecraftDispatcher

/**
 * The Social screen's half of the interop API.
 *
 * ## What "social" means here, and what it does not
 *
 * A friends list, held on this machine. [FriendManager] is a set of names with
 * optional aliases, saved to `Tsunami/friends.json`; marking somebody a friend
 * is what stops the client tagging them as a target and, with `CancelAttack`,
 * what stops you hitting them.
 *
 * **Nothing here is a network feature.** There is no presence, no request to
 * accept, no server that knows who your friends are - adding a name tells
 * nobody. That is a deliberate limit rather than a missing piece:
 * `docs/backend-assessment.md` says a real social graph needs authenticated
 * identity and a service to hold it, and neither exists. Do not add a route that
 * publishes this list.
 *
 * The one thing that does come from the service is the emblem set, and it comes
 * the safe way round - the whole set is downloaded and matched locally, so
 * asking "is this person a Tsunami user" never leaves the machine. See
 * [EmblemHolders].
 */

private data class FriendRequest(val name: String, val alias: String? = null)

/**
 * Where to draw this friend's head from.
 *
 * By name, with no UUID, because a friend is only ever a name here - and the
 * skin endpoint is the one place that knows how to turn a name into a real
 * account. Deriving an offline UUID here instead would hand it the wrong answer
 * confidently, and every friend would show a default skin.
 */
private fun avatarFor(name: String) = formatAvatarUrl(null, name)

private fun FriendManager.Friend.toJson() = JsonObject().apply {
    addProperty("name", name)
    addProperty("alias", alias)
    addProperty("avatar", avatarFor(name))
}

// GET /api/v1/client/social
private fun Route.getSocial() = get {
    val friends = FriendManager.friends.toList()

    call.respond(JsonObject().apply {
        add("friends", JsonArray(friends.size).apply { friends.forEach { add(it.toJson()) } })

        /*
         * Reported rather than assumed. "No emblem holders" and "no service to
         * ask" look identical on screen otherwise, and the second is the normal
         * case today because nothing is deployed.
         */
        addProperty("emblemLoaded", EmblemHolders.loaded)
        addProperty("emblemCount", EmblemHolders.size)
    })
}

// POST /api/v1/client/social/add
private fun Route.postAdd() = post("/add") {
    val request = call.receive<FriendRequest>()
    val name = request.name.trim()

    if (name.isEmpty()) {
        call.badRequest("A friend needs a name.")
    }

    val friend = FriendManager.Friend(name, request.alias?.trim()?.takeIf { it.isNotEmpty() })

    if (!FriendManager.friends.add(friend)) {
        call.badRequest("$name is already a friend.")
    }

    store()
    call.respond(friend.toJson())
}

// POST /api/v1/client/social/alias
private fun Route.postAlias() = post("/alias") {
    val request = call.receive<FriendRequest>()
    val friend = FriendManager.friends.find { it.name.equals(request.name, true) }
        ?: call.badRequest("${request.name} is not a friend.")

    friend.alias = request.alias?.trim()?.takeIf { it.isNotEmpty() }
    store()
    call.respond(friend.toJson())
}

// POST /api/v1/client/social/remove
private fun Route.postRemove() = post("/remove") {
    val request = call.receive<FriendRequest>()
    val friend = FriendManager.friends.find { it.name.equals(request.name, true) }
        ?: call.badRequest("${request.name} is not a friend.")

    FriendManager.friends.remove(friend)
    store()
    call.respond(HttpStatusCode.NoContent)
}

/**
 * Writes the list out now.
 *
 * Without this a friend added here survives only until a clean shutdown, and
 * the whole point of the screen is that adding somebody sticks.
 */
private suspend fun store() = withContext(MinecraftDispatcher) {
    ConfigSystem.store(FriendManager)
}

internal fun Route.socialRoutes() = route("/social") {
    getSocial()
    postAdd()
    postAlias()
    postRemove()
}

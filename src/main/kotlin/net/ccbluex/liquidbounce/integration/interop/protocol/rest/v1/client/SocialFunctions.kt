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
@file:Suppress("TooManyFunctions")

package net.ccbluex.liquidbounce.integration.interop.protocol.rest.v1.client

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.request.receiveStream
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.ccbluex.liquidbounce.api.core.formatAvatarUrl
import net.ccbluex.liquidbounce.config.ConfigSystem
import net.ccbluex.liquidbounce.features.misc.FriendManager
import net.ccbluex.liquidbounce.features.tsunamiservice.SocialApi
import net.ccbluex.liquidbounce.features.tsunamiservice.SocialLive
import net.ccbluex.liquidbounce.features.tsunamiservice.TsunamiService
import net.ccbluex.liquidbounce.integration.interop.badRequest
import net.ccbluex.liquidbounce.integration.interop.serviceUnavailable
import net.ccbluex.liquidbounce.utils.kotlin.MinecraftDispatcher
import java.util.UUID

/**
 * The Social screen's half of the interop API.
 *
 * ## Two lists, and they are not the same thing
 *
 * **Local friends** are [FriendManager]: a set of names on this machine that the
 * client will not treat as targets. They need no account and no network, they
 * work offline, and they are the older feature.
 *
 * **Tsunami friends** are accounts on the service, reached through [SocialApi],
 * and they are the ones you can message. Adding one is a request the other
 * person accepts.
 *
 * They are deliberately kept apart rather than merged. A local friend may be
 * somebody who has never heard of Tsunami, and a Tsunami friend you have not
 * marked locally should still be targetable if that is what you want. The GUI
 * shows both and says which is which.
 *
 * ## The proxy rules, same as the pack browser
 *
 * The page never holds a service token and never talks to the service directly.
 * Everything here runs the network call on [Dispatchers.IO], and the one thing
 * that touches the client's own config hops to [MinecraftDispatcher].
 *
 * An attachment is proxied through this server rather than handed over as a URL,
 * for the same reason: the service requires a bearer token to serve one, and the
 * page must not have that token.
 */

private val gson = Gson()

private data class NameRequest(val name: String)
private data class UuidRequest(val uuid: String)
private data class SendRequest(val body: String)
private data class ImageRequest(val attachmentId: String, val caption: String? = null)
private data class PackShareRequest(val slug: String, val version: String)

/** Local friends carry no UUID, so their head is resolved by name. */
private fun FriendManager.Friend.toJson() = JsonObject().apply {
    addProperty("name", name)
    addProperty("alias", alias)
    addProperty("avatar", formatAvatarUrl(null, name))
}

private fun SocialApi.Person.toJson() = JsonObject().apply {
    addProperty("uuid", uuid)
    addProperty("username", username)
    addProperty("online", online)
    addProperty("avatar", formatAvatarUrl(runCatching { UUID.fromString(uuid) }.getOrNull(), username))
}

private fun SocialApi.Message.toJson() = JsonObject().apply {
    addProperty("id", id)
    addProperty("mine", mine)
    addProperty("kind", kind)
    addProperty("body", body)
    addProperty("packSlug", packSlug)
    addProperty("packVersion", packVersion)
    addProperty("packAvailable", packAvailable)
    addProperty("sentAt", sentAt)

    // Rewritten to this server. The page fetches it from us; we fetch it from
    // the service with the token it must never see.
    addProperty("image", attachmentId?.let { "/api/v1/client/social/image/$it" })
}

private fun SocialApi.Friend.toJson() = JsonObject().apply {
    add("person", person.toJson())
    addProperty("since", since)
    addProperty("unread", unread)
    add("lastMessage", lastMessage?.toJson())
}

private fun SocialApi.PendingRequest.toJson() = JsonObject().apply {
    add("person", person.toJson())
    addProperty("direction", direction)
    addProperty("sentAt", sentAt)
}

private fun <T> JsonArray.fill(items: List<T>, map: (T) -> JsonObject) = apply {
    items.forEach { add(map(it)) }
}

// GET /api/v1/client/social
private fun Route.getSocial() = get {
    val localFriends = FriendManager.friends.toList()

    val response = JsonObject().apply {
        add("local", JsonArray(localFriends.size).fill(localFriends) { it.toJson() })
        addProperty("signedIn", TsunamiService.isAuthenticated)
        addProperty("username", TsunamiService.account?.username)
        addProperty("live", SocialLive.connected)
        addProperty("revision", SocialLive.revision.get())
        addProperty("baseUrl", TsunamiService.baseUrl)
    }

    if (!TsunamiService.isAuthenticated) {
        // Not an error. Signed out is the normal state, and the page shows a
        // sign-in prompt rather than an empty friends list that looks broken.
        response.addProperty("reachable", false)
        call.respond(response)
        return@get
    }

    val graph = runCatching { withContext(Dispatchers.IO) { SocialApi.graph() } }

    response.addProperty("reachable", graph.isSuccess)
    response.addProperty("error", graph.exceptionOrNull()?.message)

    val value = graph.getOrNull() ?: SocialApi.Graph()
    response.add("friends", JsonArray(value.friends.size).fill(value.friends) { it.toJson() })
    response.add("incoming", JsonArray(value.incoming.size).fill(value.incoming) { it.toJson() })
    response.add("outgoing", JsonArray(value.outgoing.size).fill(value.outgoing) { it.toJson() })
    response.add("blocked", JsonArray(value.blocked.size).fill(value.blocked) { it.toJson() })

    call.respond(response)
}

/** Cheap enough to poll: the page asks this on a timer and reads fully only when it moves. */
// GET /api/v1/client/social/revision
private fun Route.getRevision() = get("/revision") {
    call.respond(JsonObject().apply {
        addProperty("revision", SocialLive.revision.get())
        addProperty("live", SocialLive.connected)
    })
}

// POST /api/v1/client/social/signin
private fun Route.postSignIn() = post("/signin") {
    val account = runCatching { withContext(Dispatchers.IO) { TsunamiService.login() } }
        .getOrElse { call.serviceUnavailable(it.message ?: "sign-in failed") }

    SocialLive.start()
    call.respond(JsonObject().apply {
        addProperty("uuid", account.uuid)
        addProperty("username", account.username)
    })
}

// ---- Tsunami friends ------------------------------------------------------

private fun Route.postRequest() = post("/request") {
    val name = call.receive<NameRequest>().name.trim()
    if (name.isEmpty()) {
        call.badRequest("who do you want to add?")
    }

    runCatching { withContext(Dispatchers.IO) { SocialApi.requestFriend(name) } }
        .getOrElse { call.badRequest(it.message ?: "could not send that request") }

    call.respond(HttpStatusCode.NoContent)
}

private fun Route.postAccept() = post("/accept") {
    val uuid = call.receive<UuidRequest>().uuid
    runCatching { withContext(Dispatchers.IO) { SocialApi.accept(uuid) } }
        .getOrElse { call.badRequest(it.message ?: "could not accept") }
    call.respond(HttpStatusCode.NoContent)
}

private fun Route.postRemove() = post("/remove") {
    val uuid = call.receive<UuidRequest>().uuid
    runCatching { withContext(Dispatchers.IO) { SocialApi.removeFriend(uuid) } }
        .getOrElse { call.badRequest(it.message ?: "could not remove") }
    call.respond(HttpStatusCode.NoContent)
}

private fun Route.postBlock() = post("/block") {
    val uuid = call.receive<UuidRequest>().uuid
    runCatching { withContext(Dispatchers.IO) { SocialApi.block(uuid) } }
        .getOrElse { call.badRequest(it.message ?: "could not block") }
    call.respond(HttpStatusCode.NoContent)
}

private fun Route.postUnblock() = post("/unblock") {
    val uuid = call.receive<UuidRequest>().uuid
    runCatching { withContext(Dispatchers.IO) { SocialApi.unblock(uuid) } }
        .getOrElse { call.badRequest(it.message ?: "could not unblock") }
    call.respond(HttpStatusCode.NoContent)
}

// ---- conversations --------------------------------------------------------

private fun Route.getMessages() = get("/messages/{uuid}") {
    val uuid = call.parameters["uuid"] ?: call.badRequest("missing uuid")

    val messages = runCatching { withContext(Dispatchers.IO) { SocialApi.history(uuid) } }
        .getOrElse { call.serviceUnavailable(it.message ?: "could not read that conversation") }

    call.respond(JsonObject().apply {
        add("messages", JsonArray(messages.size).fill(messages) { it.toJson() })
    })
}

private fun Route.postMessage() = post("/messages/{uuid}") {
    val uuid = call.parameters["uuid"] ?: call.badRequest("missing uuid")
    val body = call.receive<SendRequest>().body

    val message = runCatching { withContext(Dispatchers.IO) { SocialApi.sendText(uuid, body) } }
        .getOrElse { call.badRequest(it.message ?: "could not send") }

    call.respond(message.toJson())
}

private fun Route.postImageMessage() = post("/messages/{uuid}/image") {
    val uuid = call.parameters["uuid"] ?: call.badRequest("missing uuid")
    val request = call.receive<ImageRequest>()

    val message = runCatching {
        withContext(Dispatchers.IO) { SocialApi.sendImage(uuid, request.attachmentId, request.caption) }
    }.getOrElse { call.badRequest(it.message ?: "could not send") }

    call.respond(message.toJson())
}

private fun Route.postPackMessage() = post("/messages/{uuid}/pack") {
    val uuid = call.parameters["uuid"] ?: call.badRequest("missing uuid")
    val request = call.receive<PackShareRequest>()

    val message = runCatching {
        withContext(Dispatchers.IO) { SocialApi.sendPack(uuid, request.slug, request.version) }
    }.getOrElse { call.badRequest(it.message ?: "could not share that pack") }

    call.respond(message.toJson())
}

/**
 * Uploads an image the page picked, raw.
 *
 * The page reads the file itself - it is a browser, it has a file picker - and
 * posts the bytes here. Nothing is validated on this side: the service sniffs
 * the magic bytes and is the only opinion that counts, so a second guess here
 * would be a second place to disagree.
 */
private fun Route.postUpload() = post("/upload") {
    val bytes = call.receiveStream().use { it.readBytes() }

    val attachment = runCatching { withContext(Dispatchers.IO) { SocialApi.upload(bytes) } }
        .getOrElse { call.badRequest(it.message ?: "could not upload that image") }

    call.respond(JsonObject().apply {
        addProperty("id", attachment.id)
        addProperty("mime", attachment.mime)
        addProperty("sizeBytes", attachment.sizeBytes)
        addProperty("width", attachment.width)
        addProperty("height", attachment.height)
    })
}

/** Fetches an attachment on the page's behalf, so the page needs no token. */
private fun Route.getImage() = get("/image/{id}") {
    val id = call.parameters["id"] ?: call.badRequest("missing id")

    val bytes = runCatching { withContext(Dispatchers.IO) { SocialApi.attachment(id) } }
        .getOrElse { call.serviceUnavailable(it.message ?: "could not fetch that image") }

    call.respondBytes(bytes, ContentType.Image.PNG)
}

// ---- local friends, unchanged ---------------------------------------------

private fun Route.postLocalAdd() = post("/local/add") {
    val name = call.receive<NameRequest>().name.trim()
    if (name.isEmpty()) {
        call.badRequest("A friend needs a name.")
    }

    val friend = FriendManager.Friend(name, null)
    if (!FriendManager.friends.add(friend)) {
        call.badRequest("$name is already a local friend.")
    }

    storeFriends()
    call.respond(friend.toJson())
}

private fun Route.postLocalRemove() = post("/local/remove") {
    val name = call.receive<NameRequest>().name
    val friend = FriendManager.friends.find { it.name.equals(name, true) }
        ?: call.badRequest("$name is not a local friend.")

    FriendManager.friends.remove(friend)
    storeFriends()
    call.respond(HttpStatusCode.NoContent)
}

private suspend fun storeFriends() = withContext(MinecraftDispatcher) {
    ConfigSystem.store(FriendManager)
}

internal fun Route.socialRoutes() = route("/social") {
    getSocial()
    getRevision()
    postSignIn()

    postRequest()
    postAccept()
    postRemove()
    postBlock()
    postUnblock()

    getMessages()
    postMessage()
    postImageMessage()
    postPackMessage()
    postUpload()
    getImage()

    postLocalAdd()
    postLocalRemove()
}

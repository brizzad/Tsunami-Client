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
package net.ccbluex.liquidbounce.features.tsunamiservice

import com.google.gson.Gson
import net.ccbluex.liquidbounce.api.core.HttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The client's half of the service's social API.
 *
 * A thin typed wrapper: every method is one request, the shapes mirror the
 * service's view classes field for field, and nothing here caches - the Social
 * screen re-reads instead, which is what stops it disagreeing with the server.
 *
 * **Every call needs a signed-in account**, because every route does. The
 * service will not tell an anonymous caller anything about anybody.
 */
@Suppress("TooManyFunctions")
object SocialApi {

    private val gson = Gson()

    // ---- wire shapes, mirroring the service --------------------------------

    data class Person(
        val uuid: String = "",
        val username: String = "",
        val online: Boolean = false,
    )

    data class Message(
        val id: Long = 0,
        val from: String = "",
        val mine: Boolean = false,
        /** "text", "image" or "pack". */
        val kind: String = "text",
        val body: String? = null,
        val attachmentId: String? = null,
        /** Service-relative; the client proxies it rather than exposing a token. */
        val attachmentUrl: String? = null,
        val packSlug: String? = null,
        val packVersion: String? = null,
        /** Null unless this is a pack; false once the pack has been withdrawn. */
        val packAvailable: Boolean? = null,
        val sentAt: String = "",
    )

    data class Friend(
        val person: Person = Person(),
        val since: String? = null,
        val unread: Int = 0,
        val lastMessage: Message? = null,
    )

    data class PendingRequest(
        val person: Person = Person(),
        val direction: String = "incoming",
        val sentAt: String = "",
    )

    data class Graph(
        val friends: List<Friend> = emptyList(),
        val incoming: List<PendingRequest> = emptyList(),
        val outgoing: List<PendingRequest> = emptyList(),
        val blocked: List<Person> = emptyList(),
    )

    data class Attachment(
        val id: String = "",
        val mime: String = "",
        val sizeBytes: Long = 0,
        val width: Int? = null,
        val height: Int? = null,
    )

    private data class History(val messages: List<Message> = emptyList())

    // ---- reads --------------------------------------------------------------

    fun graph(): Graph = gson.fromJson(get("/v1/social"), Graph::class.java)

    fun history(other: String, after: Long? = null): List<Message> {
        val query = after?.let { "?after=$it" } ?: ""
        return gson.fromJson(get("/v1/social/messages/$other$query"), History::class.java).messages
    }

    fun attachment(id: String): ByteArray = bytes("/v1/social/attachments/$id")

    // ---- writes -------------------------------------------------------------

    fun requestFriend(username: String) {
        post("/v1/social/requests", gson.toJson(mapOf("username" to username)))
    }

    fun accept(uuid: String) {
        post("/v1/social/requests/$uuid/accept", "{}")
    }

    /** Declines, cancels or unfriends - the service treats all three as one row. */
    fun removeFriend(uuid: String) {
        delete("/v1/social/friends/$uuid")
    }

    fun block(uuid: String) {
        post("/v1/social/block/$uuid", "{}")
    }

    fun unblock(uuid: String) {
        delete("/v1/social/block/$uuid")
    }

    fun sendText(other: String, body: String): Message =
        gson.fromJson(post("/v1/social/messages/$other", gson.toJson(mapOf("body" to body))), Message::class.java)

    fun sendImage(other: String, attachmentId: String, caption: String?): Message = gson.fromJson(
        post(
            "/v1/social/messages/$other/image",
            gson.toJson(buildMap {
                put("attachmentId", attachmentId)
                caption?.let { put("caption", it) }
            })
        ),
        Message::class.java
    )

    fun sendPack(other: String, slug: String, version: String): Message = gson.fromJson(
        post("/v1/social/messages/$other/pack", gson.toJson(mapOf("slug" to slug, "version" to version))),
        Message::class.java
    )

    /**
     * Uploads an image, raw. The service decides what it is from the bytes, so
     * the content type sent here is a hint and nothing rests on it.
     */
    fun upload(bytes: ByteArray): Attachment {
        val request = authorised("/v1/social/attachments")
            .post(bytes.toRequestBody("application/octet-stream".toMediaType()))
            .build()

        return gson.fromJson(execute(request), Attachment::class.java)
    }

    // ---- plumbing -----------------------------------------------------------

    private fun authorised(path: String) = Request.Builder()
        .url(TsunamiService.baseUrl + path)
        .apply { TsunamiService.token?.let { header("Authorization", "Bearer $it") } }

    private fun get(path: String) = execute(authorised(path).build())

    private fun post(path: String, json: String) = execute(
        authorised(path).post(json.toRequestBody("application/json".toMediaType())).build()
    )

    private fun delete(path: String) = execute(authorised(path).delete().build())

    private fun execute(request: Request): String {
        HttpClient.client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw TsunamiService.ServiceException(errorOf(body, response.code))
            }
            return body
        }
    }

    private fun bytes(path: String): ByteArray {
        HttpClient.client.newCall(authorised(path).build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw TsunamiService.ServiceException("HTTP ${response.code}")
            }
            return response.body?.bytes() ?: throw TsunamiService.ServiceException("empty body")
        }
    }

    /** The service answers `{"error": "..."}`; the message is written to be shown. */
    private fun errorOf(body: String, code: Int): String = runCatching {
        gson.fromJson(body, Map::class.java)["error"] as? String
    }.getOrNull() ?: "HTTP $code"
}

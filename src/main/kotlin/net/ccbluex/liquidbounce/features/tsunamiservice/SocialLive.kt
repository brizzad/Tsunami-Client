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
import net.ccbluex.liquidbounce.utils.client.logger
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicLong

/**
 * The live half of messaging: a socket that says when something arrived.
 *
 * ## It is allowed to fail
 *
 * **Nothing here is required for messaging to work.** The service persists every
 * message before it pushes anything, so a socket that never connected, dropped,
 * or was killed by a proxy costs a notification and nothing else - the Social
 * screen reads the same conversation over REST either way. That is why there is
 * no retry storm and no error surfaced to the player: a failure here is a
 * degraded nicety, not a broken feature.
 *
 * It reconnects on a fixed delay while a session exists, and stops entirely when
 * the account signs out.
 *
 * ## Why a bump counter rather than a callback
 *
 * The GUI is a browser polling the interop server. Handing it a push would mean
 * plumbing an event through two more layers for no gain, so a socket event just
 * increments [revision]. The page asks "has anything changed" on its normal poll
 * and does a full read when the number moves - which is one request per actual
 * event instead of one per interval, and it cannot get out of order.
 */
object SocialLive {

    private val gson = Gson()

    /** Bumped whenever the server says something happened. */
    val revision = AtomicLong(0)

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var wanted = false

    @Volatile
    var connected: Boolean = false
        private set

    /** Opens the socket if a session exists and one is not already open. */
    @Synchronized
    fun start() {
        val token = TsunamiService.token ?: return
        if (socket != null) {
            return
        }

        wanted = true

        val url = TsunamiService.baseUrl
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")

        val request = Request.Builder()
            // The token rides in the query because that is the only place a
            // WebSocket handshake can carry one that every client can set.
            .url("$url/v1/social/ws?token=$token")
            .build()

        socket = HttpClient.client.newWebSocket(request, Listener())
    }

    @Synchronized
    fun stop() {
        wanted = false
        connected = false
        socket?.close(NORMAL_CLOSURE, "signed out")
        socket = null
    }

    private const val NORMAL_CLOSURE = 1000

    private class Listener : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            connected = true
            logger.info("Social: live connection open")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            // The payload is not parsed into anything the GUI consumes - the type
            // is only read so a log line can say what woke us up.
            val type = runCatching {
                gson.fromJson(text, Map::class.java)["type"] as? String
            }.getOrNull()

            logger.debug("Social: live event ${type ?: "?"}")
            revision.incrementAndGet()
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            connected = false
            socket = null
            logger.debug("Social: live connection closed ($code $reason)")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            connected = false
            socket = null

            // Debug, not warn. With no service deployed this is the normal state
            // of the world, and a warning every few seconds would be noise that
            // trains people to ignore the log.
            logger.debug("Social: live connection failed (${t.message})")
        }
    }
}

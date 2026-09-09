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
package net.ccbluex.liquidbounce.features.tsunamiservice

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import net.ccbluex.liquidbounce.api.core.HttpClient
import net.ccbluex.liquidbounce.api.thirdparty.mojang.model.JoinServerRequest
import net.ccbluex.liquidbounce.utils.client.logger
import net.ccbluex.liquidbounce.utils.client.mc
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Client half of the Tsunami backend service.
 *
 * The service is deliberately *not* on the launch path - the game starts, and
 * the static build catalogue is fetched, whether or not any of this works. See
 * `docs/backend-service-scope.md` in the launcher repo.
 *
 * ## The handshake
 *
 * Identity is a Mojang UUID, proved by the same mechanism a real server uses:
 *
 * 1. ask the service for a `serverId`
 * 2. tell Mojang we joined a server with that id ([JoinServerRequest])
 * 3. ask the service to verify, which makes it ask Mojang `hasJoined`
 *
 * Step 2 uses the session-server binding that was already in this codebase and
 * unused. Nothing here talks to Mojang's session server except through it.
 *
 * **An offline account cannot do this**, by construction: `CrackedAccount`
 * has no access token to present, so Mojang has nothing to confirm. That is the
 * documented decision, not a bug - see §0 of the scoping doc.
 */
object TsunamiService {

    private val gson = Gson()

    /**
     * Where the service lives when nothing overrides it.
     *
     * **This is the one line to change when the service is deployed.** It is
     * still localhost because no host exists yet - a pack browser pointed at a
     * domain that does not answer is worse than one that is honestly local, and
     * the failure it produces ("service unavailable") says nothing about which
     * of the two is wrong.
     *
     * It must be `https` once it is a real host. The token is a bearer
     * credential and travels on every request.
     */
    private const val DEFAULT_SERVICE = "http://127.0.0.1:8080"

    /**
     * Where the service lives. [DEFAULT_SERVICE] unless overridden with
     * `-Dtsunami.service=https://...`, which is how a dev build talks to a local
     * service while the published jar talks to the deployed one.
     *
     * Unlike the *session* host this is meant to be configurable - it addresses
     * our own service, and pointing it elsewhere gains an attacker nothing they
     * could not get by running their own client.
     */
    val baseUrl: String
        get() = System.getProperty("tsunami.service") ?: DEFAULT_SERVICE

    /** Session token, held in memory only. Not persisted yet - see the report. */
    var token: String? = null
        private set

    var account: AccountView? = null
        private set

    val isAuthenticated: Boolean get() = token != null

    data class ChallengeResponse(
        @SerializedName("serverId") val serverId: String,
        @SerializedName("expiresAt") val expiresAt: String,
    )

    data class AccountView(
        @SerializedName("uuid") val uuid: String,
        @SerializedName("username") val username: String,
        @SerializedName("role") val role: String,
        @SerializedName("status") val status: String,
    )

    data class VerifyResponse(
        @SerializedName("token") val token: String,
        @SerializedName("expiresAt") val expiresAt: String,
        @SerializedName("account") val account: AccountView,
    )

    data class PackVersionView(
        @SerializedName("version") val version: String,
        @SerializedName("sha256") val sha256: String,
        @SerializedName("sizeBytes") val sizeBytes: Long,
        @SerializedName("mcVersions") val mcVersions: String,
        @SerializedName("download") val download: String,
    )

    data class PackView(
        @SerializedName("slug") val slug: String,
        @SerializedName("title") val title: String,
        @SerializedName("summary") val summary: String,
        @SerializedName("author") val author: String,
        @SerializedName("versions") val versions: List<PackVersionView>,
    ) {
        val latest: PackVersionView? get() = versions.lastOrNull()
    }

    class ServiceException(message: String) : Exception(message)

    /**
     * Runs the whole handshake and stores the resulting token.
     *
     * Blocking: every caller is already off the render thread (a command handler
     * or an explicit thread), and the alternative is threading coroutines through
     * a surface that does not otherwise use them.
     */
    fun login(): AccountView {
        val credentials = mojangCredentials()

        // 1. challenge
        val challenge = gson.fromJson(
            post("/v1/auth/challenge", "{}"),
            ChallengeResponse::class.java
        )

        // 2. tell Mojang we joined, using the binding already in this codebase
        joinMojangServer(credentials, challenge.serverId)

        // 3. verify
        val body = gson.toJson(
            mapOf("username" to credentials.username, "serverId" to challenge.serverId)
        )
        val verified = gson.fromJson(post("/v1/auth/verify", body), VerifyResponse::class.java)

        token = verified.token
        account = verified.account
        logger.info(
            "[TsunamiService] signed in as ${verified.account.username} (${verified.account.uuid})"
        )
        // Off the caller's thread, and best-effort: a missing emblem is cosmetic,
        // so a failure here must never surface as a failed sign-in.
        EmblemHolders.refresh()

        return verified.account
    }

    private data class Credentials(
        val username: String,
        val profileId: String,
        val accessToken: String,
    )

    /**
     * What Mojang needs from us, or a clear reason why this account cannot
     * provide it. An offline account fails here rather than deeper in.
     */
    private fun mojangCredentials(): Credentials {
        val user = mc.user ?: throw ServiceException("not signed in to Minecraft")
        val profileId = user.profileId
        val accessToken = user.accessToken.takeIf { it.isNotBlank() && it != "-" }

        // CrackedAccount.acquireAccessToken() returns "-", so an offline account
        // fails here with a reason rather than deeper in with a Mojang error code.
        if (profileId == null || accessToken == null) {
            throw ServiceException(
                "an offline account cannot be verified - Mojang has nothing to confirm"
            )
        }

        return Credentials(user.name, profileId.toString().replace("-", ""), accessToken)
    }

    private fun joinMojangServer(credentials: Credentials, serverId: String) {
        val joined = runCatching {
            kotlinx.coroutines.runBlocking {
                HttpClient.mojangApiClient.sessionServerApi.joinServer(
                    JoinServerRequest(
                        accessToken = credentials.accessToken,
                        selectedProfile = credentials.profileId,
                        serverId = serverId,
                    )
                )
            }
        }.getOrElse { throw ServiceException("could not reach Mojang: ${it.message}") }

        if (!joined.isSuccessful) {
            throw ServiceException(
                "Mojang refused the join (${joined.code()}) - is this a real, signed-in account?"
            )
        }
    }

    fun logout() {
        token = null
        account = null
        // A holder set outliving the session that fetched it would keep badging
        // people after sign-out, from data this client is no longer entitled to.
        EmblemHolders.clear()
        // Same reasoning: the socket is authenticated with the token that has
        // just stopped existing, and a live connection outliving the session
        // would keep delivering messages to somebody who signed out.
        SocialLive.stop()
    }

    fun packs(query: String? = null): List<PackView> {
        val suffix = query?.takeIf { it.isNotBlank() }
            ?.let { "?q=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
        val json = get("/v1/packs$suffix")
        return gson.fromJson(json, Array<PackView>::class.java).toList()
    }

    /**
     * Every account that gets the emblem.
     *
     * One list, cached by [EmblemHolders], rather than a per-player lookup - the
     * client must never report who it is standing next to. See that class.
     */
    fun emblemHolders(): Set<java.util.UUID> {
        val json = get("/v1/emblem/holders")
        val response = gson.fromJson(json, EmblemHoldersResponse::class.java)
        return response.uuids.mapNotNullTo(HashSet()) {
            runCatching { java.util.UUID.fromString(it) }.getOrNull()
        }
    }

    private data class EmblemHoldersResponse(
        @SerializedName("uuids") val uuids: List<String> = emptyList(),
    )

    fun pack(slug: String): PackView =
        gson.fromJson(get("/v1/packs/$slug"), PackView::class.java)

    /** Raw bytes of a pack version, straight from the service. */
    fun download(path: String): ByteArray {
        val request = Request.Builder().url(baseUrl + path).apply {
            token?.let { header("Authorization", "Bearer $it") }
        }.build()

        HttpClient.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ServiceException("download failed: HTTP ${response.code}")
            }
            return response.body?.bytes() ?: throw ServiceException("empty download")
        }
    }

    private fun get(path: String): String {
        val request = Request.Builder().url(baseUrl + path).apply {
            token?.let { header("Authorization", "Bearer $it") }
        }.build()

        HttpClient.client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ServiceException(errorOf(body, response.code))
            }
            return body
        }
    }

    private fun post(path: String, json: String): String {
        val request = Request.Builder()
            .url(baseUrl + path)
            .post(json.toRequestBody("application/json".toMediaType()))
            .apply { token?.let { header("Authorization", "Bearer $it") } }
            .build()

        HttpClient.client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ServiceException(errorOf(body, response.code))
            }
            return body
        }
    }

    /** The service answers errors as `{"error": "..."}`; fall back to the status code. */
    private fun errorOf(body: String, code: Int): String = runCatching {
        gson.fromJson(body, Map::class.java)["error"] as? String
    }.getOrNull() ?: "HTTP $code"
}

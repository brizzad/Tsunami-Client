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

package net.ccbluex.liquidbounce.integration.interop.protocol.rest.v1.game

import com.mojang.authlib.GameProfile
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.ccbluex.liquidbounce.integration.interop.badRequest
import net.ccbluex.liquidbounce.integration.interop.internalServerError
import net.ccbluex.liquidbounce.integration.interop.protocol.rest.v1.respondResource
import net.ccbluex.liquidbounce.integration.interop.serviceUnavailable
import net.ccbluex.liquidbounce.render.atlas.AtlasLookup
import net.ccbluex.liquidbounce.render.atlas.ItemImageAtlas
import net.ccbluex.liquidbounce.utils.client.mc
import net.ccbluex.liquidbounce.utils.kotlin.MinecraftDispatcher
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.core.UUIDUtil
import net.minecraft.resources.Identifier
import java.io.ByteArrayOutputStream
import java.nio.channels.Channels
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.jvm.optionals.getOrNull

// GET /api/v1/client/resource
private fun Route.getResource() = get {
    val identifier = call.queryParameters["id"]
        ?: call.badRequest("Missing identifier parameter")
    val minecraftIdentifier = Identifier.tryParse(identifier)
        ?: call.badRequest("Invalid identifier $identifier")
    val resource = mc.resourceManager.getResourceOrThrow(minecraftIdentifier)

    call.respondResource(resource, ContentType.Image.PNG)
}

// GET /api/v1/client/resource/itemTexture
private fun Route.getItemTexture() = get("/itemTexture") {
    val identifier = call.queryParameters["id"]
        ?: call.badRequest("Missing identifier parameter")
    val minecraftIdentifier = Identifier.tryParse(identifier)
        ?: call.badRequest("Invalid identifier $identifier")

    when (val result = ItemImageAtlas.getItemImage(minecraftIdentifier)) {
        is AtlasLookup.Found -> call.respondBytes(result.bytes, ContentType.Image.PNG)
        AtlasLookup.Missing -> call.badRequest("Item image not found")
        AtlasLookup.NotReady -> {
            call.response.header(HttpHeaders.RetryAfter, 5)
            call.serviceUnavailable("Item atlas not available yet")
        }
    }
}

// GET /api/v1/client/resource/effectTexture
private fun Route.getEffectTexture() = get("/effectTexture") {
    val identifier = call.queryParameters["id"]
        ?: call.badRequest("Missing identifier parameter")
    val minecraftIdentifier = Identifier.tryParse(identifier)
        ?: call.badRequest("Invalid identifier $identifier")

    val textureId = Identifier.withDefaultNamespace("textures/mob_effect/${minecraftIdentifier.path}.png")

    val resource = mc.resourceManager.getResource(textureId).getOrNull()
        ?: call.badRequest("Mob effect texture of $minecraftIdentifier not found")

    call.respondResource(resource, ContentType.Image.PNG)
}

/**
 * How long to wait for Mojang before answering with the default skin.
 *
 * [SkinManager] caches, so this is paid once per profile per session. Answering
 * Steve immediately instead would be permanent: nothing asks a second time.
 */
private const val SKIN_LOOKUP_SECONDS = 6L

/**
 * The skin for a UUID, or null when there is not one to be had.
 *
 * **Two steps, and the first is the one that is easy to miss.** `SkinManager`
 * does not go and find a profile - it reads the texture property already on the
 * `GameProfile` it is handed, so a profile built from a bare UUID resolves to the
 * default skin every time and nothing anywhere says why. `fetchProfile` is what
 * asks Mojang for that property.
 *
 * Both steps are allowed to fail: an offline account has no profile to fetch,
 * and a machine with no network has no Mojang. Either way the caller draws the
 * default skin, which is what the game itself would draw.
 */
private suspend fun resolveByName(name: String): UUID? = withContext(Dispatchers.IO) {
    runCatching {
        mc.services().profileResolver().fetchByName(name).getOrNull()?.id
    }.getOrNull()
}

private suspend fun skinOf(uuid: UUID, name: String) = withContext(Dispatchers.IO) {
    val profile = runCatching {
        mc.services().sessionService().fetchProfile(uuid, false)?.profile()
    }.getOrNull() ?: GameProfile(uuid, name)

    runCatching {
        mc.skinManager.get(profile).get(SKIN_LOOKUP_SECONDS, TimeUnit.SECONDS).getOrNull()
    }.getOrNull()
}

/**
 * The player's skin sheet, for any UUID, in a world or in the menus.
 *
 * The theme crops a head out of this with CSS - see `TargetHud` and the account
 * header - so there is one endpoint rather than a skin one and a head one.
 *
 * **It used to read `world.players()`, which is why the menus had no avatars at
 * all.** `world` throws when there is no level, so every request from the title
 * or multiplayer screen was a 500. [SkinManager] answers in both places, and
 * falls back to the same default skin the game would draw.
 */
// GET /api/v1/client/resource/skin
private fun Route.getSkin() = get("/skin") {
    val name = call.queryParameters["name"].orEmpty()
    val requested = call.queryParameters["uuid"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }

    if (requested == null && name.isBlank()) {
        call.badRequest("Need a uuid or a name")
    }

    /*
     * A name on its own is asked of Mojang, because the alternative is wrong in
     * a way that looks right: the offline UUID derived from a name is not the
     * account's real UUID, so every friend in the Social list would draw a
     * default skin and nothing would say why.
     *
     * The offline UUID is still the fallback - it is the correct answer for an
     * account that has no Mojang profile, and it is what the game itself uses.
     */
    val uuid = requested
        ?: resolveByName(name)
        ?: UUIDUtil.createOfflineProfile(name).id

    val skinTextures = skinOf(uuid, name) ?: DefaultPlayerSkin.get(uuid)

    val bodyTexturePath = skinTextures.body.texturePath()

    /*
     * On the render thread, and it has to be.
     *
     * `getTexture` is not a lookup - for a skin that was just downloaded it
     * *uploads* the texture, which is a GL call, and calling it from a Ktor
     * worker crashes with "Uploading texture". In game this never showed,
     * because the renderer had already uploaded every skin on screen and this
     * was only ever a cache hit; from the menus it failed every time.
     *
     * The PNG is encoded here too. Handing the NativeImage back out and encoding
     * it later would be handing out a pointer to memory the render thread owns.
     */
    val png = withContext(MinecraftDispatcher) {
        when (val texture = mc.textureManager.getTexture(bodyTexturePath)) {
            is DynamicTexture -> texture.pixels?.let { image ->
                ByteArrayOutputStream().use { out ->
                    image.writeToChannel(Channels.newChannel(out))
                    out.toByteArray()
                }
            }

            else -> mc.resourceManager.getResource(bodyTexturePath).getOrNull()
                ?.open()?.use { it.readBytes() }
        }
    } ?: call.internalServerError("No skin texture for $uuid")

    call.respondBytes(png, ContentType.Image.PNG)
}

internal fun Route.textureRoutes() = route("/resource") {
    getResource()
    getItemTexture()
    getEffectTexture()
    getSkin()
}

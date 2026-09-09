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

import net.ccbluex.liquidbounce.utils.client.logger
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Who else is running Tsunami, cached locally.
 *
 * ## The shape matters more than the feature
 *
 * The obvious way to badge other players is to ask the service "is this UUID one
 * of yours" as they come into view. That would mean reporting who you are
 * standing next to, continuously, to a server - a presence feed and a social
 * graph acquired by accident, and exactly what this project positions against.
 *
 * So the set comes down instead. One authenticated request returns every holder,
 * it is cached here, and the question is answered locally for the rest of the
 * session. The service never learns who you play with, because it is never told.
 *
 * ## What it does when there is no service
 *
 * Nothing, quietly. [contains] answers false for everybody until a fetch has
 * succeeded, so the emblem simply does not draw - which is the correct behaviour
 * when the client cannot know, and the current behaviour for everybody, because
 * no service is deployed yet.
 *
 * It also needs a signed-in session: the holder list is every person who uses
 * this client, and handing that to anybody who asks would publish a user base.
 */
object EmblemHolders {

    @Volatile
    private var holders: Set<UUID> = emptySet()

    private val fetching = AtomicBoolean(false)

    /** True once a fetch has succeeded, so callers can tell empty from unknown. */
    @Volatile
    var loaded: Boolean = false
        private set

    val size: Int get() = holders.size

    fun contains(uuid: UUID): Boolean = uuid in holders

    /**
     * Fetches the set, off the render thread, at most one call at a time.
     *
     * Failure is not retried on a timer and not reported to the player: a missing
     * emblem is a cosmetic absence, and a client that pesters about it is worse
     * than one that quietly does without.
     */
    fun refresh() {
        if (!TsunamiService.isAuthenticated) {
            return
        }
        if (!fetching.compareAndSet(false, true)) {
            return
        }

        thread(name = "tsunami-emblem-holders", isDaemon = true) {
            try {
                val fetched = TsunamiService.emblemHolders()
                holders = fetched
                loaded = true
                logger.info("Emblem: ${fetched.size} holder(s) cached")
            } catch (e: Exception) {
                logger.debug("Emblem: could not fetch holders (${e.message})")
            } finally {
                fetching.set(false)
            }
        }
    }

    /** Dropped on sign-out, so a stale set does not outlive the session that fetched it. */
    fun clear() {
        holders = emptySet()
        loaded = false
    }
}

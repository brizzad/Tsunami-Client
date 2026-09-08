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

import net.ccbluex.liquidbounce.utils.client.logger
import net.ccbluex.liquidbounce.utils.client.mc
import java.io.File

/**
 * The bridge between a file in `resourcepacks/` and Minecraft's own view of it.
 *
 * [PackInstaller] puts a verified zip on disk; that is not the same as the game
 * knowing about it, and it is a long way from the pack being *on*. Vanilla only
 * rescans the folder when the resource pack screen opens, so a pack installed
 * from the browser would sit there invisibly until the player went looking for
 * it in a menu they were not told to open. This closes that gap.
 *
 * **Everything here touches Minecraft state and must run on the render thread.**
 * Callers hop with `withContext(MinecraftDispatcher)`; nothing in this file does
 * it for them, because doing it twice is worse than doing it once at the edge.
 */
object PackLibrary {

    /**
     * What the game thinks of a pack we installed.
     *
     * `MISSING` is not a Minecraft state - it means the repository has no entry
     * for that file, which after a [reload] means the game rejected it. Keeping
     * it distinct from `UNKNOWN` matters: one is "this pack declares a format we
     * cannot place", the other is "this file is not a pack at all".
     */
    enum class Compatibility { COMPATIBLE, TOO_OLD, TOO_NEW, UNKNOWN, MISSING }

    data class State(
        val applied: Boolean,
        val compatibility: Compatibility,
    )

    /**
     * Rescans `resourcepacks/`.
     *
     * Called before every read, because the interesting moment is always right
     * after an install or a delete, and a stale repository would report the
     * state from before the thing the player just did.
     */
    fun reload() = mc.resourcePackRepository.reload()

    /**
     * The repository's id for a file we installed, or null if it has none.
     *
     * Matched on the file name rather than assembled from it. The folder source
     * prefixes ids (`file/<name>` today), and a prefix that changes between
     * Minecraft versions would silently turn every apply into a no-op - which is
     * exactly the kind of break that looks like "the button does nothing".
     */
    fun idOf(file: File): String? =
        mc.resourcePackRepository.availableIds.firstOrNull { it.endsWith(file.name) }

    fun stateOf(file: File): State {
        val id = idOf(file) ?: return State(applied = false, compatibility = Compatibility.MISSING)
        val pack = mc.resourcePackRepository.getPack(id)
            ?: return State(applied = false, compatibility = Compatibility.MISSING)

        val compatibility = when (pack.compatibility.name) {
            "TOO_OLD" -> Compatibility.TOO_OLD
            "TOO_NEW" -> Compatibility.TOO_NEW
            "COMPATIBLE" -> Compatibility.COMPATIBLE
            else -> Compatibility.UNKNOWN
        }

        return State(
            applied = id in mc.resourcePackRepository.selectedIds,
            compatibility = compatibility,
        )
    }

    /**
     * Turns a pack on or off, the way the vanilla screen does.
     *
     * `updateResourcePacks` is what writes the selection back to options.txt, so
     * the choice survives a restart; `reloadResourcePacks` is what makes it
     * visible. Skipping either leaves the player with a pack that is on until
     * they quit, or on but not drawn.
     *
     * @return whether the repository accepted the change
     */
    fun setApplied(file: File, applied: Boolean): Boolean {
        reload()

        val id = idOf(file) ?: return false
        val repository = mc.resourcePackRepository

        val changed = if (applied) repository.addPack(id) else repository.removePack(id)
        if (!changed) {
            return id in repository.selectedIds == applied
        }

        mc.options.updateResourcePacks(repository)
        mc.reloadResourcePacks()
        logger.info("[TsunamiService] ${if (applied) "applied" else "removed"} $id")
        return true
    }

    /**
     * Drops a pack from the selection without touching the file.
     *
     * Uninstalling an applied pack otherwise leaves a dangling entry in
     * options.txt that the game complains about on the next start.
     */
    fun forget(file: File) {
        val id = idOf(file) ?: return
        val repository = mc.resourcePackRepository

        if (repository.removePack(id)) {
            mc.options.updateResourcePacks(repository)
            mc.reloadResourcePacks()
        }
    }
}

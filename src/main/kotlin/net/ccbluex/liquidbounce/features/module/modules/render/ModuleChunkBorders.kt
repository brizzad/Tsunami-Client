/*
 * This file is part of Tsunami, a fork of LiquidBounce
 * (https://github.com/CCBlueX/LiquidBounce)
 *
 * Copyright (c) 2015 - 2026 CCBlueX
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
package net.ccbluex.liquidbounce.features.module.modules.render

import net.ccbluex.liquidbounce.event.EventListener
import net.ccbluex.liquidbounce.event.events.GameTickEvent
import net.ccbluex.liquidbounce.event.handler
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.utils.client.inGame
import net.minecraft.client.gui.components.debug.DebugScreenEntries
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus

/**
 * ChunkBorders
 *
 * Shows where the chunk you are standing in begins and ends.
 *
 * Chunk boundaries decide a lot that is otherwise invisible: where mob spawning
 * caps apply, how far a farm's simulation reaches, where a redstone contraption
 * stops being loaded.
 *
 * **This is a switch for vanilla's own chunk borders, not a second drawing of
 * them.** It used to render its own lines from the player's coordinates, which
 * meant two implementations of the same picture and a module that could disagree
 * with what F3+G had done. Vanilla's version is better - it marks the section
 * grid and the cell borders, follows the real world height rather than a span
 * setting, and costs this client nothing to maintain.
 *
 * The settings went with the drawing. There is nothing left to configure that
 * vanilla does not already decide.
 *
 * ## Staying in step with F3+G
 *
 * The same setting now has two switches - this module and vanilla's keybind - so
 * the interesting part is that they cannot disagree. [ChunkBorderSync] polls each
 * tick and copies vanilla's state onto the module, and [onEnabled]/[onDisabled]
 * write the module's state back. [syncing] breaks the loop: a change this module
 * made must not be read back as though the player had made it.
 *
 * **Who wins depends on when.** Entering a world pushes the *module's* state onto
 * vanilla, because the module travels in a profile and vanilla's debug profile
 * does not - a shared profile has to behave the same on someone else's machine.
 * After that, within the session, **vanilla wins**, which is what keeps the
 * ClickGUI honest: the switch shows what is actually on screen, whichever way it
 * was set. The two sides persist separately - `modules.json` and vanilla's
 * `debug-profile.json` - so that first push is what stops them drifting apart
 * across a restart.
 *
 * **"On" means any status but [DebugScreenEntryStatus.NEVER]**, deliberately, not
 * `isCurrentlyEnabled`. F3+G sets [DebugScreenEntryStatus.IN_OVERLAY] when the
 * debug overlay is up and [DebugScreenEntryStatus.ALWAYS_ON] when it is not, so
 * reading "is it drawing right now" would switch the module off every time the
 * player closed F3. Turning the module on therefore leaves an existing
 * `IN_OVERLAY` alone rather than promoting it - that was the player's choice.
 */
object ModuleChunkBorders : ClientModule("ChunkBorders", ModuleCategories.RENDER) {

    private val entry get() = DebugScreenEntries.CHUNK_BORDERS

    /**
     * Set while this module is writing its own state into the other side, so the
     * write is not immediately read back as a change the player made.
     */
    private var syncing = false

    override fun onRegistration() {
        // The sync has to run while the module is *off* - that is the whole point,
        // it is how F3+G switching borders on reaches the ClickGUI - and a module's
        // own handlers only fire while it is running. Touching the object here
        // registers its handler with the event manager.
        ChunkBorderSync.arm()
    }

    /** Vanilla's own view of whether these are switched on at all. */
    internal val vanillaEnabled: Boolean
        get() = mc.debugEntries.getStatus(entry) != DebugScreenEntryStatus.NEVER

    override fun onEnabled() = writeToVanilla(true)

    override fun onDisabled() = writeToVanilla(false)

    private fun writeToVanilla(on: Boolean) {
        if (syncing) {
            return
        }

        val entries = mc.debugEntries
        val current = entries.getStatus(entry)

        if (on) {
            // Already on in some form. IN_OVERLAY is a deliberate choice made with
            // F3+G and promoting it to ALWAYS_ON would quietly overrule it.
            if (current != DebugScreenEntryStatus.NEVER) {
                return
            }
            entries.setStatus(entry, DebugScreenEntryStatus.ALWAYS_ON)
        } else {
            if (current == DebugScreenEntryStatus.NEVER) {
                return
            }
            entries.setStatus(entry, DebugScreenEntryStatus.NEVER)
        }

        // setStatus rebuilds the renderer list and saves the debug profile itself,
        // so there is nothing further to poke.
    }

    /**
     * Pushes this module's state onto vanilla, used once when a world is entered.
     *
     * The module is the authority at that moment rather than vanilla, because the
     * module's state travels in a profile and vanilla's does not - so a shared
     * profile has to behave the same on someone else's machine. Within the session
     * either side may drive; see [follow].
     */
    internal fun pushOnJoin() = writeToVanilla(enabled)

    /** Copies vanilla's state onto this module, without writing it back again. */
    internal fun follow(on: Boolean) {
        if (syncing || enabled == on) {
            return
        }

        syncing = true
        try {
            enabled = on
        } finally {
            syncing = false
        }
    }

}

/**
 * Watches vanilla's chunk-border setting on behalf of [ModuleChunkBorders].
 *
 * A separate [EventListener] rather than a handler on the module, because a
 * module's handlers are gated on it running and this one has to notice the player
 * switching borders *on* while the module is off.
 *
 * A poll rather than a mixin on `DebugScreenEntryList.setStatus`: the startup
 * load does not go through `setStatus` at all - `load()` puts straight into the
 * map - so a mixin there would miss exactly the case where the two sides come
 * back from disk disagreeing. A boolean compare twenty times a second is cheaper
 * than the injection would be to maintain.
 */
private object ChunkBorderSync : EventListener {

    /** Whether the previous tick was in a world, so entering one can be spotted. */
    private var wasInGame = false

    @Suppress("unused")
    private val tickHandler = handler<GameTickEvent> {
        if (!inGame) {
            // ClientModule.onToggled returns early outside a world, so a toggle made
            // at the title screen never reaches vanilla. Following vanilla here would
            // read that as the player changing their mind and undo the toggle in front
            // of them. Leave both sides alone until there is a world.
            wasInGame = false
            return@handler
        }

        if (!wasInGame) {
            wasInGame = true
            ModuleChunkBorders.pushOnJoin()
            return@handler
        }

        ModuleChunkBorders.follow(ModuleChunkBorders.vanillaEnabled)
    }

    /** Forces this object to initialise, which is what registers [tickHandler]. */
    fun arm() = Unit

}

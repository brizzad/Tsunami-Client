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
package net.ccbluex.liquidbounce.features.bundled

import net.ccbluex.liquidbounce.utils.client.logger

/**
 * Changes a bundled mod's setting in memory, so the switch takes effect now
 * rather than at the next launch.
 *
 * ## Why this exists
 *
 * [ModConfigStore] writes a mod's config *file*. The mod read that file once at
 * startup and is working from a copy in memory, so a file write is a promise
 * about the next launch and nothing more. That is the whole reason every bundled
 * mod used to say "applies next restart", and a switch that needs a restart is a
 * switch nobody believes in.
 *
 * These mods keep their settings in an object that their renderer reads every
 * frame. Setting the field on that object is immediate.
 *
 * ## Why reflection, and why that is acceptable here
 *
 * The mods are `runtimeOnly` dependencies - present at run time, absent at compile
 * time - so there is no type to import. Reflection is the only way to reach them
 * without making Tsunami depend on their APIs at compile time, which would tie
 * every build to an exact version of each.
 *
 * It is also *not* a licence problem, which merging their source would be: this
 * reads and writes fields at run time, it does not copy or redistribute their
 * code. That distinction is the whole reason Jade (CC-BY-NC-SA) and 3D Skin
 * Layers (a custom protective licence) can be driven live at all.
 *
 * ## What it does when it fails
 *
 * Nothing loud. A mod that is not installed, or that renamed a field in an
 * update, makes [set] and [call] return false and log at debug. The file write
 * still happened, so the setting still applies next launch - the live half
 * degrades to the old behaviour rather than breaking the switch.
 *
 * **A silent miss is the danger here**, exactly as it is for config keys, so
 * every path this class is asked for is checked by `verify-live-config.mjs`
 * against the real jars.
 */
object LiveModConfig {

    /**
     * Sets a field reached by a dotted path from a static root.
     *
     * `"team.creative.itemphysic.ItemPhysic#CONFIG.rendering.vanillaRendering"`
     * means: the static field `CONFIG` on `ItemPhysic`, then `.rendering`, then
     * set `.vanillaRendering`. The `#` separates the class from the path so a
     * class with dots in its name stays unambiguous.
     */
    fun set(path: String, value: Any): Boolean = runCatching {
        val (className, fieldPath) = split(path) ?: return false
        val parts = fieldPath.split('.')

        var owner: Any? = resolveRoot(className, parts.first()) ?: return false

        // Walk to the object that actually holds the final field.
        for (name in parts.drop(1).dropLast(1)) {
            owner = fieldOf(owner!!::class.java, name).apply { isAccessible = true }.get(owner)
                ?: return false
        }

        if (parts.size == 1) {
            // The static field itself is the target.
            val cls = Class.forName(className)
            fieldOf(cls, parts.first()).apply { isAccessible = true }.set(null, value)
            return true
        }

        val target = fieldOf(owner!!::class.java, parts.last()).apply { isAccessible = true }
        target.set(owner, value)
        true
    }.getOrElse {
        logger.debug("LiveModConfig: could not set $path (${it.message})")
        false
    }

    /**
     * Calls a static setter, for mods that keep their fields private and expose
     * one - `"me.andrew.healthindicators.Config#setRenderingEnabled"`.
     */
    fun call(path: String, value: Any): Boolean = runCatching {
        val (className, methodName) = split(path) ?: return false
        val cls = Class.forName(className)
        val method = cls.declaredMethods.firstOrNull {
            it.name == methodName && it.parameterCount == 1
        } ?: return false

        method.isAccessible = true
        method.invoke(null, value)
        true
    }.getOrElse {
        logger.debug("LiveModConfig: could not call $path (${it.message})")
        false
    }

    /**
     * Calls a chain of no-argument accessors and then a one-argument setter -
     * `"snownee.jade.Jade#config().general().setDisplayTooltip"`, which is how a
     * mod that hides its config behind getters is reached.
     */
    fun callVia(path: String, value: Any): Boolean = runCatching {
        val (className, chain) = split(path) ?: return false
        val steps = chain.split('.')

        var owner: Any? = null
        var cls: Class<*> = Class.forName(className)

        for (step in steps.dropLast(1)) {
            val name = step.removeSuffix("()")
            val method = cls.methods.firstOrNull { it.name == name && it.parameterCount == 0 }
                ?: return false
            method.isAccessible = true
            owner = method.invoke(owner)
            cls = owner?.javaClass ?: return false
        }

        val setter = cls.methods.firstOrNull {
            it.name == steps.last() && it.parameterCount == 1
        } ?: return false
        setter.isAccessible = true
        setter.invoke(owner, value)
        true
    }.getOrElse {
        logger.debug("LiveModConfig: could not call $path (${it.message})")
        false
    }

    private fun split(path: String): Pair<String, String>? {
        val at = path.indexOf('#')
        if (at <= 0 || at == path.length - 1) {
            logger.debug("LiveModConfig: \"$path\" has no Class#member split")
            return null
        }
        return path.take(at) to path.substring(at + 1)
    }

    /** The static field a path starts from, or null when the mod is absent. */
    private fun resolveRoot(className: String, first: String): Any? {
        val cls = runCatching { Class.forName(className) }.getOrNull() ?: return null
        return fieldOf(cls, first).apply { isAccessible = true }.get(null)
    }

    /** Walks up the hierarchy: tr7zw keeps `config` on a versionless base class. */
    private fun fieldOf(start: Class<*>, name: String): java.lang.reflect.Field {
        var cls: Class<*>? = start
        while (cls != null) {
            runCatching { return cls!!.getDeclaredField(name) }
            cls = cls.superclass
        }
        throw NoSuchFieldException("$name on ${start.name}")
    }
}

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
package net.ccbluex.liquidbounce.features.module.modules.render

import net.ccbluex.liquidbounce.features.bundled.LiveModConfig
import net.ccbluex.liquidbounce.features.bundled.ModConfigStore
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.features.module.modules.misc.ModuleBundledMods

/*
 * File-level, not members: `state` is passed to the superclass constructor, so
 * anything it reads has to exist before the object's own properties do. Kotlin
 * initialises top-level properties when the file loads, which is why the store
 * and the initial read live out here. `ModuleBundledMods` uses the same shape
 * for its `jade*` helpers, for the same reason.
 */

/**
 * `skinlayers3d`, not `3dskinlayers`: the Modrinth slug and the Fabric mod id are
 * reversed for this one. That was wrong from the day the bridge was written, and
 * silently - the key resolved, the ClickGUI stored and redisplayed the value, and
 * `isModLoaded` quietly refused the write, so every setting did nothing.
 */
private const val MOD_ID = "skinlayers3d"

private val store = ModConfigStore.json("skinlayers.json")

/**
 * Writes the setting twice, on purpose.
 *
 * tr7zw keeps a public static `config` on the versionless ModBase, with public fields named exactly as the config keys.
 * The file makes the choice survive a restart; the memory write makes it
 * happen now. Neither is enough alone.
 */
private fun write(vararg pairs: Pair<String, Any>) {
    ModuleBundledMods.applyTo(store, MOD_ID, *pairs)
        // Live, so the switch does not wait for a restart. Field names on tr7zw's
        // config object are the same strings as the config keys, which is why one
        // map serves both.
        pairs.forEach { (key, value) ->
            LiveModConfig.set("dev.tr7zw.skinlayers.versionless.ModBase#config.$key", value)
        }
}

/**
 * Off only when the mod's own config already has every layer off, so somebody who
 * turned them all off by hand is not overridden on the next start.
 */
private fun anyLayerOn(): Boolean =
    (store.readBoolean("enableHat") ?: true) ||
        (store.readBoolean("enableJacket") ?: true) ||
        (store.readBoolean("enableLeftSleeve") ?: true) ||
        (store.readBoolean("enableLeftPants") ?: true)

/**
 * SkinLayers
 *
 * Draws the hat, jacket, sleeve and trouser layers of a skin with real depth
 * instead of flat against the model.
 *
 * The mod is [3D Skin Layers](https://modrinth.com/mod/3dskinlayers), bundled as
 * its own jar rather than merged - it is a layered rendering system and safer kept
 * separate. This class is only the part that puts it in the ClickGUI, the same
 * division [ModuleBetterHitreg] draws between merged logic and its module.
 *
 * ## Why this is a module rather than a group
 *
 * It was a `ValueGroup` inside `BundledMods`, which meant reaching it took
 * Misc -> BundledMods -> expand -> right-click "SkinLayers" -> Enabled. From the
 * player's side a bundled mod is a feature like any other, so it gets a row in the
 * module list with a switch on it, exactly like a native module does.
 *
 * ## The switch is synthesised
 *
 * 3D Skin Layers has no enable flag of its own - it has one flag per body part -
 * so switching this off writes all seven false and every layer falls back to the
 * flat vanilla rendering. Switching it back on restores the per-part choices below
 * rather than turning everything on blindly.
 *
 * **Changes apply at the next launch.** The mod reads its config once at startup;
 * `applyTo` says so on every write rather than implying otherwise.
 */
object ModuleSkinLayers : ClientModule("SkinLayers", ModuleCategories.RENDER, state = anyLayerOn()) {

    /*
     * Explicit types throughout: each lambda reads a sibling setting, and without
     * the annotation Kotlin's inference chases the delegate through the lambda that
     * depends on it and reports "Type checking has run into a recursive problem".
     */

    val hat: Boolean by boolean("Hat", store.readBoolean("enableHat") ?: true)
        .onChanged { write("enableHat" to (enabled && it)) }

    val jacket: Boolean by boolean("Jacket", store.readBoolean("enableJacket") ?: true)
        .onChanged { write("enableJacket" to (enabled && it)) }

    val sleeves: Boolean by boolean("Sleeves", store.readBoolean("enableLeftSleeve") ?: true)
        .onChanged {
            write("enableLeftSleeve" to (enabled && it), "enableRightSleeve" to (enabled && it))
        }

    val pants: Boolean by boolean("Pants", store.readBoolean("enableLeftPants") ?: true)
        .onChanged {
            write("enableLeftPants" to (enabled && it), "enableRightPants" to (enabled && it))
        }

    /** Player heads on blocks and in inventories get the same treatment. */
    val skulls: Boolean by boolean("Skulls", store.readBoolean("enableSkulls") ?: true)
        .onChanged { write("enableSkulls" to (enabled && it)) }

    /** Beyond this, layers fall back to the flat vanilla rendering. */
    val renderDistance by int("RenderDistance", store.readInt("renderDistanceLOD") ?: 24, 4..64)
        .onChanged { write("renderDistanceLOD" to it) }

    /**
     * The module's own switch drives all seven layer flags.
     *
     * Hooked in `init` rather than by overriding `onEnabledValueRegistration`:
     * that hook is open on `ToggleableValueGroup` but `ClientModule` finalises
     * it, to append its own `enabledEffect` listener and to keep render-category
     * modules out of the config. `onChanged` appends to `changedListeners`, so
     * adding one here sits alongside that rather than replacing it.
     *
     * `enabledEffect()` is not the hook either - it fires only on enable, and
     * switching a mod *off* is the half that matters most here.
     */
    init {
        enabledValue.onChanged { on ->
            write(
                "enableHat" to (on && hat),
                "enableJacket" to (on && jacket),
                "enableLeftSleeve" to (on && sleeves),
                "enableRightSleeve" to (on && sleeves),
                "enableLeftPants" to (on && pants),
                "enableRightPants" to (on && pants),
                "enableSkulls" to (on && skulls),
            )
        }
    }
}

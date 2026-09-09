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
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_ACTIVE_COLOR
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_CUSTOM_ACTIVE
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_CUSTOM_DISABLED
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_CUSTOM_ENABLED
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_CUSTOM_RISING
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_DISABLED_COLOR
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_ENABLED_COLOR
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_GRAYSCALE
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_INTERPOLATE
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_RISING_COLOR
import net.ccbluex.liquidbounce.features.module.modules.misc.SHIELD_SELF_ONLY
import net.ccbluex.liquidbounce.features.module.modules.misc.shieldColor
import net.ccbluex.liquidbounce.features.module.modules.misc.shieldStore
import net.ccbluex.liquidbounce.features.module.modules.misc.shieldWrite
import net.ccbluex.liquidbounce.features.module.modules.misc.walksyColor
import net.ccbluex.liquidbounce.render.engine.type.Color4b

/**
 * ShieldStatuses
 *
 * Tints a shield by what it is doing - raised, blocking, or axed and on cooldown.
 *
 * The mod is [Shield Statuses](https://modrinth.com/mod/shield-statuses), bundled
 * with its WalksyLib dependency. It has a real enable flag of its own, so this
 * switch is the mod's own rather than a synthesised one.
 *
 * It shows the state of a shield you can already see, and reports nothing the
 * game did not already draw.
 *
 * **Changes apply at the next launch.**
 */
object ModuleShieldStatuses : ClientModule(
    "ShieldStatuses",
    ModuleCategories.RENDER,
    state = shieldStore.readBoolean("General/Global Options/Mod Enabled") ?: true,
) {


    /** Tint only your own shield, not everybody else's. */
    val selfStateOnly by boolean(
        "SelfStateOnly",
        shieldStore.readBoolean(SHIELD_SELF_ONLY) ?: false
    ).onChanged { shieldWrite(SHIELD_SELF_ONLY to it) }

    /** Fade between the state colours instead of switching at once. */
    val interpolate by boolean(
        "InterpolateColor",
        shieldStore.readBoolean(SHIELD_INTERPOLATE) ?: false
    ).onChanged { shieldWrite(SHIELD_INTERPOLATE to it) }

    val grayscaleTexture by boolean(
        "GrayscaleTexture",
        shieldStore.readBoolean(SHIELD_GRAYSCALE) ?: false
    ).onChanged { shieldWrite(SHIELD_GRAYSCALE to it) }

    val customEnabledColor by boolean(
        "CustomEnabledColor",
        shieldStore.readBoolean(SHIELD_CUSTOM_ENABLED) ?: true
    ).onChanged { shieldWrite(SHIELD_CUSTOM_ENABLED to it) }

    /** The shield is up and blocking. */
    val enabledColor by color("EnabledColor", shieldColor(SHIELD_ENABLED_COLOR, Color4b(0, 255, 0, 255)))
        .onChanged { shieldWrite(SHIELD_ENABLED_COLOR to walksyColor(it)) }

    val customActiveColor by boolean(
        "CustomActiveColor",
        shieldStore.readBoolean(SHIELD_CUSTOM_ACTIVE) ?: false
    ).onChanged { shieldWrite(SHIELD_CUSTOM_ACTIVE to it) }

    /** Raised and in use. */
    val activeColor by color("ActiveColor", shieldColor(SHIELD_ACTIVE_COLOR, Color4b(0, 255, 0, 255)))
        .onChanged { shieldWrite(SHIELD_ACTIVE_COLOR to walksyColor(it)) }

    val customRisingColor by boolean(
        "CustomRisingColor",
        shieldStore.readBoolean(SHIELD_CUSTOM_RISING) ?: false
    ).onChanged { shieldWrite(SHIELD_CUSTOM_RISING to it) }

    /** Coming up, but not yet blocking. The window that decides a fight. */
    val risingColor by color("RisingColor", shieldColor(SHIELD_RISING_COLOR, Color4b(255, 255, 0, 255)))
        .onChanged { shieldWrite(SHIELD_RISING_COLOR to walksyColor(it)) }

    val customDisabledColor by boolean(
        "CustomDisabledColor",
        shieldStore.readBoolean(SHIELD_CUSTOM_DISABLED) ?: true
    ).onChanged { shieldWrite(SHIELD_CUSTOM_DISABLED to it) }

    /** Axed, and on cooldown. */
    val disabledColor by color("DisabledColor", shieldColor(SHIELD_DISABLED_COLOR, Color4b(255, 0, 0, 255)))
        .onChanged { shieldWrite(SHIELD_DISABLED_COLOR to walksyColor(it)) }

    init {
        enabledValue.onChanged { on ->
            shieldWrite("General/Global Options/Mod Enabled" to on)

            // Live as well as saved: the mod reads a plain public static boolean
            // each time it tints a shield, so setting it takes effect at once.
            LiveModConfig.set("walksy.shieldstatus.config.Config#modEnabled", on)
        }
    }
}

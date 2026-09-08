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
package net.ccbluex.liquidbounce.injection.mixins.minecraft.gui.custom;

import net.ccbluex.liquidbounce.integration.screen.CustomScreenType;
import net.ccbluex.liquidbounce.features.misc.HideAppearance;
import net.ccbluex.liquidbounce.injection.mixins.minecraft.gui.MixinScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Puts "Browse Packs" on Minecraft's own resource-pack screen.
 *
 * <p>The pack browser already existed, in the ClickGUI's sidebar, and that is
 * exactly where somebody looking for more resource packs would never think to
 * go - they open Options and then Resource Packs, because that is where resource
 * packs live. This meets them there.
 *
 * <p>It opens {@link CustomScreenType#PACK_BROWSER}, which is the same ClickGUI
 * shell with the browser as its starting view rather than a second window.
 *
 * <p>Hidden along with everything else when the appearance is hidden: a button
 * that names the client is branding, and hiding is meant to remove all of it.
 */
@Mixin(PackSelectionScreen.class)
public abstract class MixinPackSelectionScreen extends MixinScreen {

    @Unique
    private Button tsunamiBrowseButton;

    @Inject(method = "init", at = @At("TAIL"))
    private void addBrowseButton(final CallbackInfo callback) {
        if (HideAppearance.INSTANCE.isHidingNow()) {
            return;
        }

        tsunamiBrowseButton = Button
                .builder(Component.literal("Browse Packs"), button -> CustomScreenType.PACK_BROWSER.open())
                .bounds(browseButtonX(), browseButtonY(), 120, 20)
                .build();

        addRenderableWidget(tsunamiBrowseButton);
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void moveBrowseButton(final CallbackInfo callback) {
        if (tsunamiBrowseButton != null) {
            tsunamiBrowseButton.setPosition(browseButtonX(), browseButtonY());
        }
    }

    /**
     * Top-left, clear of the vanilla Done and "Open Pack Folder" buttons at the
     * bottom and of the two pack lists that fill the middle.
     */
    @Unique
    private int browseButtonX() {
        return 8;
    }

    @Unique
    private int browseButtonY() {
        return 6;
    }
}

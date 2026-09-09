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

package net.ccbluex.liquidbounce.common;

import com.mojang.blaze3d.platform.NativeImage;
import net.ccbluex.liquidbounce.LiquidBounce;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.NullMarked;

import java.io.IOException;
import java.util.Objects;

/**
 * LiquidBounce Splash Screen Logo
 * <p>
 * Should be drawn using [CustomRenderPhase::getTextureBilinear] to make it look smoother.
 */
@NullMarked
@Environment(EnvType.CLIENT)
public final class ClientLogoTexture extends ReloadableTexture {

    public static final Identifier CLIENT_LOGO = LiquidBounce.identifier("logo");

    /**
     * The texture's real size, and it has to stay the texture's real size.
     *
     * <p>{@code MixinLoadingOverlay} scales the whole texture to a fraction of the
     * screen, so any transparent margin baked into the file comes straight off
     * the size of the mark. This was a 1920x721 canvas holding a 551x419 wave -
     * 6.8% of the pixels were opaque - so the logo drew at roughly a third of the
     * space it had asked for, and drew it from a heavily downscaled mip.
     *
     * <p>The file is cropped to the artwork now (2026-09-08). It is the same trap
     * the launcher's icon hit; the launcher's CLAUDE.md has that story.
     */
    public static final int WIDTH = 551;
    public static final int HEIGHT = 419;

    public ClientLogoTexture() {
        super(CLIENT_LOGO);
    }

    @Override
    public TextureContents loadContents(ResourceManager resourceManager) {
        try (var stream = LiquidBounce.class.getResourceAsStream("/resources/liquidbounce/logo_banner.png")) {
            var nativeImage = NativeImage.read(Objects.requireNonNull(stream));

            return new TextureContents(nativeImage, new TextureMetadataSection(true, false, MipmapStrategy.AUTO, TextureMetadataSection.DEFAULT_ALPHA_CUTOFF_BIAS));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

}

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
package net.ccbluex.liquidbounce.features.module.modules.misc

import com.google.gson.JsonObject
import net.ccbluex.liquidbounce.config.types.group.ValueGroup
import net.ccbluex.liquidbounce.config.types.list.Tagged
import net.ccbluex.liquidbounce.features.bundled.ModConfigStore
import net.ccbluex.liquidbounce.features.module.ClientModule
import net.ccbluex.liquidbounce.features.module.ModuleCategories
import net.ccbluex.liquidbounce.utils.client.chat
import net.ccbluex.liquidbounce.utils.client.mc
import net.minecraft.client.PreferredGraphicsApi
import net.ccbluex.liquidbounce.render.engine.type.Color4b
import net.ccbluex.liquidbounce.utils.client.logger

/**
 * BundledMods
 *
 * Settings for the mods Tsunami ships alongside itself, in the ClickGUI rather
 * than in six separate screens.
 *
 * ## Why this exists
 *
 * Tsunami bundles established mods instead of writing worse copies of them, and
 * that is the right call - but it means a player who wants to turn motion blur
 * down has to leave the client UI, find that mod, and use its screen. A client
 * whose settings live in seven places is not a client, it is a modpack.
 *
 * ## The honest limitation
 *
 * Every mod here reads its config once at startup and keeps it in memory. This
 * writes to the same file the mod reads, which means **changes take effect the
 * next time the game starts**, not immediately. That is stated on every group
 * rather than hidden, because a switch that looks live and is not is worse than
 * one that tells you to restart.
 *
 * ## Coverage
 *
 * A group appears only when the mod is actually installed, so in a development
 * run most of these are absent and the module is nearly empty. Every key below
 * was read from the mod itself - from its config file where one existed, or
 * from the field names in its jar - rather than guessed at.
 *
 * Every key here is checked against a real config by
 * `scripts/verify-bridge-keys.mjs`, which is what catches a mistyped path - a
 * write that lands on a key the mod never reads looks identical to a setting
 * that works.
 *
 * ## Not covered, and why
 *
 * **Lithium and FerriteCore have nothing a player should be given.** Lithium's
 * `lithium.properties` is empty by design and exists only to disable individual
 * mixins while debugging; FerriteCore's is the same shape. Neither is a settings
 * screen, and dressing mixin kill-switches up as options would be worse than
 * leaving them out.
 *
 * **C2ME, Replay Mod and WorldEdit CUI are off by default and have never
 * written a config**, so there are no keys to read. Bridging them means enabling
 * each once, letting it write, and reading the result - worth doing, but it
 * cannot be done from the source alone, and a guessed key is exactly the failure
 * mode above.
 *
 * **Simple Voice Chat is a deliberate hold.** It configures a microphone and a
 * push-to-talk key, and half-bridging that is how someone ends up transmitting
 * when they think they are muted.
 *
 * **ViaFabricPlus is not bridged, and has no technical reason not to be:**
 * `viafabricplus/settings.json` is ordinary nested JSON that [JsonConfigStore]
 * already handles. It is simply not done yet.
 *
 * ## The toggle a bundled jar cannot have
 *
 * A jar cannot be unloaded at runtime, so for most of these the ClickGUI can
 * reconfigure the mod but not switch it off - that is the launcher's per-build
 * mod list. The exceptions are the mods carrying their own enable flag:
 * [ShieldStatuses]' Enabled and [Ixeris]' per-platform switches are exposed
 * here precisely because they are real off switches.
 */
object ModuleBundledMods : ClientModule("BundledMods", ModuleCategories.MISC) {

    init {
        tree(Vulkan)
        tree(Sodium)
        tree(SodiumExtra)
        tree(ImmediatelyFast)
        tree(EntityCulling)
        tree(SkinLayers)
        tree(Jade)
        tree(AppleSkin)
        tree(MoreCulling)
        tree(Ixeris)
        tree(BadOptimizations)
        tree(ShieldStatuses)
        tree(Iris)
        tree(ItemPhysic)
        tree(XaerosMinimap)
        tree(GlintOutline)
        tree(VoiceChat)
        tree(ReplayMod)
        tree(HealthIndicators)
        tree(ViaFabricPlus)
    }

    /**
     * The renderer, which in 26.2 is a vanilla choice rather than a mod.
     *
     * Mojang shipped a second graphics backend in 26.2:
     * `com.mojang.blaze3d.vulkan.VulkanBackend` sits beside the long-standing
     * `GlBackend`, and [PreferredGraphicsApi] picks between them. This fork was
     * already written for it - `MixinVulkanRenderPass` injects into the Vulkan
     * path - and it has now been run: the client starts on Vulkan, and the HUD,
     * theme and ClickGUI browser all initialise (checked 2026-09-01 on an
     * NVIDIA GTX 1660 Ti, Vulkan 1.4.341).
     *
     * This is **not** the VulkanMod profile recorded as blocked in
     * `docs/feature-status.md`. That was a third-party mod replacing the
     * renderer, and it still has no 26.2 build. It is not needed: the renderer
     * ships with the game.
     *
     * ## What the switch does
     *
     * It sets vanilla's `preferredGraphicsBackend` option and saves
     * `options.txt`. Minecraft reads that once at startup, so the backend
     * changes on the next launch and not before - the same "restart to apply"
     * every other group in this module carries.
     *
     * That is the whole feature. **No mods are disabled**, which is worth
     * stating because the first version of this did disable three of them.
     *
     * ## Why nothing has to be turned off
     *
     * The assumption was that Sodium replaces the OpenGL renderer and therefore
     * cannot survive a Vulkan backend. That was true of older Sodium and is not
     * true of the build shipped here. Sodium `0.9.0+mc26.2` carries
     * `DrawBackend` with `OPENGL`, `VK_MULTIDRAW` and `VK_INDIRECT` and a
     * `chooseBackend()` that picks at runtime, plus a `VKDrawContext` built on
     * `org.lwjgl.vulkan.VkCommandBuffer`. It has a real Vulkan path.
     *
     * ImmediatelyFast announces the API it is on, and on this machine it logged
     * `Initializing ImmediatelyFast ... with Vulkan 1.4.341`. Sodium Extra only
     * ever needed Sodium, which works. Nothing else Tsunami bundles touches the
     * graphics API at all.
     *
     * ## The one real cost, and it is not a mod
     *
     * MCEF logs `GPU acceleration only supports the OpenGL backend. Current
     * backend: Vulkan`. The ClickGUI and the themed HUD are a Chromium browser,
     * so on Vulkan they composite on the CPU instead. The browser still starts
     * and still works - this is a cost, not a break - but it is the reason to
     * think twice before making Vulkan the default.
     *
     * ## Verified in a world
     *
     * Checked on 2026-09-01 by loading a world through the client's own
     * `POST /api/v1/client/worlds/join` and capturing the window on each
     * backend. Terrain draws correctly on Vulkan and the frame is
     * indistinguishable from the OpenGL one at the same position; frame rate is
     * comparable too (250-280 either way on a GTX 1660 Ti). No render or Sodium
     * exception appears in the log.
     *
     * ## Turning it off
     *
     * Off means `opengl`, not `default`. `default` tries OpenGL and falls back
     * to Vulkan, so it is not a way of saying "not Vulkan".
     */
    object Vulkan : ValueGroup("Vulkan") {

        /**
         * Seeded from the live option so a fresh install shows the game's real
         * state, then persisted like any other setting.
         *
         * `runCatching` because this runs during module registration, and
         * `Minecraft.getInstance().options` is not guaranteed to exist that
         * early. A default of false there is harmless - the stored value
         * replaces it as soon as the config loads.
         *
         * **This value wins at startup.** Loading the config fires `onChanged`,
         * so whatever is stored here is written back to `options.txt` on every
         * launch. Setting the backend in vanilla's video settings therefore
         * survives only until the next start - observed, not assumed: a session
         * launched on OpenGL with this stored as true rewrote the option to
         * `vulkan` while running.
         *
         * That is the right way round for a client whose ClickGUI is the one
         * config surface, but it does mean vanilla's screen is not a second
         * equal way to set this.
         */
        @Suppress("unused")
        // Explicit type: the per-layer lambdas below read this property, and
        // without it Kotlin's inference chases itself in a circle - the delegate's
        // type depends on a lambda that depends on the delegate.
        val enabled: Boolean by boolean(
            "Enabled",
            runCatching { currentApi() == PreferredGraphicsApi.VULKAN }.getOrDefault(false)
        ).onChanged { preferVulkan(it) }

        private fun currentApi(): PreferredGraphicsApi = mc.options.preferredGraphicsBackend().get()

        private fun preferVulkan(useVulkan: Boolean) {
            val target = if (useVulkan) PreferredGraphicsApi.VULKAN else PreferredGraphicsApi.OPENGL
            if (currentApi() == target) {
                return
            }

            mc.options.preferredGraphicsBackend().set(target)
            mc.options.save()
            logger.info("Graphics backend set to ${target.serializedName}; applies on restart")

            if (useVulkan) {
                chat(
                    "Vulkan will be used from the next launch. All bundled mods still load; " +
                        "the ClickGUI and HUD lose GPU acceleration, because the browser they " +
                        "run in only accelerates on OpenGL."
                )
            } else {
                chat("OpenGL will be used from the next launch.")
            }
        }
    }

    /**
     * Sodium. Keys verified against a real `sodium-options.json`, which nests
     * options under a category, hence the dotted paths.
     */
    object Sodium : ValueGroup("Sodium") {
        private val store = ModConfigStore.json("sodium-options.json")

        val entityCulling by boolean("EntityCulling", store.readBoolean(KEY_ENTITY_CULLING) ?: true)
            .onChanged { write(KEY_ENTITY_CULLING to it) }

        val fogOcclusion by boolean("FogOcclusion", store.readBoolean(KEY_FOG_OCCLUSION) ?: true)
            .onChanged { write(KEY_FOG_OCCLUSION to it) }

        val blockFaceCulling by boolean("BlockFaceCulling", store.readBoolean(KEY_FACE_CULLING) ?: true)
            .onChanged { write(KEY_FACE_CULLING to it) }

        val animateOnlyVisible by boolean("AnimateOnlyVisibleTextures", store.readBoolean(KEY_ANIMATE) ?: true)
            .onChanged { write(KEY_ANIMATE to it) }

        /** Zero lets Sodium pick, which is almost always the right answer. */
        val chunkBuilderThreads by int("ChunkBuilderThreads", store.readInt(KEY_THREADS) ?: 0, 0..16)
            .onChanged { write(KEY_THREADS to it) }

        /** Skips fluid faces that are covered by neighbouring fluid. */
        val hiddenFluidCulling by boolean("HiddenFluidCulling", store.readBoolean(KEY_HIDDEN_FLUID) ?: true)
            .onChanged { write(KEY_HIDDEN_FLUID to it) }

        /** Fits fluid surfaces to their neighbours more accurately. Costs a little. */
        val improvedFluidShaping by boolean(
            "ImprovedFluidShaping",
            store.readBoolean("quality.improved_fluid_shaping") ?: false
        ).onChanged { write("quality.improved_fluid_shaping" to it) }

        /** Sorts entities by their closest point rather than their origin. */
        val closestPointEntitySort by boolean(
            "ClosestPointEntitySort",
            store.readBoolean("quality.use_closest_point_entity_sort") ?: false
        ).onChanged { write("quality.use_closest_point_entity_sort" to it) }

        /** Nearest is vanilla's look. Linear smooths textures and softens the pixel art. */
        val pixelFiltering by enumChoice(
            "PixelFiltering",
            sodiumEnum(SodiumFilterMode.entries, store, "quality.pixel_filtering_mode", SodiumFilterMode.NEAREST)
        ).onChanged { write("quality.pixel_filtering_mode" to it.key) }

        /** How long a built chunk may wait before it is uploaded. */
        val chunkBuildDefer by enumChoice(
            "ChunkBuildDefer",
            sodiumEnum(SodiumDeferMode.entries, store, "performance.chunk_build_defer_mode", SodiumDeferMode.ALWAYS)
        ).onChanged { write("performance.chunk_build_defer_mode" to it.key) }

        /**
         * Skips OpenGL error checking. Faster, and the first thing to turn off
         * when chasing a driver crash.
         */
        val noErrorContext by boolean(
            "NoErrorGLContext",
            store.readBoolean("performance.use_no_error_g_l_context") ?: true
        ).onChanged { write("performance.use_no_error_g_l_context" to it) }

        /** How far Sodium will split quads to sort translucency correctly. */
        val quadSplitting by enumChoice(
            "QuadSplitting",
            sodiumEnum(SodiumQuadSplitting.entries, store, "performance.quad_splitting_mode", SodiumQuadSplitting.SAFE)
        ).onChanged { write("performance.quad_splitting_mode" to it.key) }

        /** Sorts translucent faces by distance. Off makes glass and water look wrong. */
        val terrainSorting by boolean(
            "TerrainSorting",
            store.readBoolean("debug.terrain_sorting_enabled") ?: true
        ).onChanged { write("debug.terrain_sorting_enabled" to it) }

        /** Diagnostic only, and it costs memory to collect. */
        val memoryTracing by boolean(
            "MemoryTracing",
            store.readBoolean("advanced.enable_memory_tracing") ?: false
        ).onChanged { write("advanced.enable_memory_tracing" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "sodium", pair)
    }

    /** ImmediatelyFast. Keys verified against a real `immediatelyfast.json`. */
    object ImmediatelyFast : ValueGroup("ImmediatelyFast") {
        private val store = ModConfigStore.json("immediatelyfast.json")

        val enhancedBatching by boolean("EnhancedBatching", store.readBoolean("enhanced_batching") ?: true)
            .onChanged { write("enhanced_batching" to it) }

        val fastTextLookup by boolean("FastTextLookup", store.readBoolean("fast_text_lookup") ?: true)
            .onChanged { write("fast_text_lookup" to it) }

        val fontAtlasResizing by boolean("FontAtlasResizing", store.readBoolean("font_atlas_resizing") ?: true)
            .onChanged { write("font_atlas_resizing" to it) }

        val mapAtlasGeneration by boolean("MapAtlasGeneration", store.readBoolean("map_atlas_generation") ?: true)
            .onChanged { write("map_atlas_generation" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "immediatelyfast", pair)
    }

    /** EntityCulling. Keys read from `Config` in the mod jar. */
    object EntityCulling : ValueGroup("EntityCulling") {
        private val store = ModConfigStore.json("entityculling.json")

        val tickCulling by boolean("TickCulling", store.readBoolean("tickCulling") ?: true)
            .onChanged { write("tickCulling" to it) }

        val nametagsThroughWalls by boolean(
            "NametagsThroughWalls",
            store.readBoolean("renderNametagsThroughWalls") ?: false
        ).onChanged { write("renderNametagsThroughWalls" to it) }

        val solidLeaves by boolean("SolidLeaves", store.readBoolean("solidLeaves") ?: true)
            .onChanged { write("solidLeaves" to it) }

        /** How far culling traces. Higher costs more to compute, not less. */
        val tracingDistance by int("TracingDistance", store.readInt("tracingDistance") ?: 128, 32..512)
            .onChanged { write("tracingDistance" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "entityculling", pair)
    }

    /** Natural Motion Blur. Keys read from `ConfigEntries` in the mod jar. */
    // MotionBlur is intentionally not bridged here. It is no longer a bundled jar:
    // the engine was merged into the client and is configured by the MotionBlur
    // module directly, so a bridge would be a second UI writing a config file that
    // nothing reads any more.

    /** 3D Skin Layers. Keys read from `Config` in the mod jar. */
    object SkinLayers : ValueGroup("SkinLayers") {
        private val store = ModConfigStore.json("skinlayers.json")

        /**
         * Master switch, and a synthesised one. 3D Skin Layers has no enable
         * flag of its own - what it has is one flag per body part - so off here
         * writes every one of them false in a single click and each layer falls
         * back to the flat vanilla rendering the mod replaced. On restores the
         * per-part choices below rather than switching everything on blindly.
         *
         * Defaults to off only when the mod's own config already has every
         * layer off, so someone who turned them all off by hand is not
         * overridden on the next start.
         */
        val enabled by boolean(
            "Enabled",
            (store.readBoolean("enableHat") ?: true) ||
                (store.readBoolean("enableJacket") ?: true) ||
                (store.readBoolean("enableLeftSleeve") ?: true) ||
                (store.readBoolean("enableLeftPants") ?: true)
        ).onChanged { applyAll(it) }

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

        /** Re-applies every layer key against the master switch. */
        private fun applyAll(on: Boolean) = write(
            "enableHat" to (on && hat),
            "enableJacket" to (on && jacket),
            "enableLeftSleeve" to (on && sleeves),
            "enableRightSleeve" to (on && sleeves),
            "enableLeftPants" to (on && pants),
            "enableRightPants" to (on && pants),
            "enableSkulls" to (on && skulls)
        )

        private fun write(vararg pairs: Pair<String, Any>) =
            // "skinlayers3d", not "3dskinlayers": the Modrinth slug and the Fabric
            // mod id are reversed here. This was wrong from the day the bridge was
            // written, and silently - the key resolved, the ClickGUI stored and
            // redisplayed the value, and isModLoaded quietly refused the write, so
            // all six settings did nothing. Found by pushing a value through in a
            // running client and reading the mod's file back.
            applyTo(store, "skinlayers3d", *pairs)
    }

    /**
     * Jade, the WAILA-style block and entity readout.
     *
     * Every key below was read from a real `config/jade/jade.json` written by Jade
     * `26.2.11+fabric`, and every enum's constants from the mod's own classes
     * (`IWailaConfig`, `ModNameProvider`, `RegistryNameProvider`, `PetArmorProvider`)
     * rather than guessed at.
     *
     * ## Two things make Jade awkward where the others were not
     *
     * Its config lives in a subdirectory, `jade/jade.json`, rather than beside the rest.
     *
     * More importantly, **its plugin keys contain literal dots**. Inside the
     * `plugin.minecraft` object, `harvest_tool.effective_tool` is one flat key, not two
     * levels of nesting. A plain dotted path would create bogus nesting and leave the
     * real key untouched - a setting that looks saved and does nothing. Those keys are
     * escaped as `\.` here, and [JsonConfigStore] splits only on unescaped dots.
     *
     * ## Deliberately not bridged
     *
     * `overlay.activeTheme` is a registry id whose valid values depend on which themes
     * are installed, so a fixed list here would go stale. `enableProfiles` and
     * `profileIndex` swap which config file Jade reads, and this bridge writes to one
     * directly - exposing them would make every other setting here edit a file Jade is
     * no longer reading. `history.*` is Jade's own bookkeeping, and `general.debug` is
     * developer output.
     */

    /**
     * Iris, the shader loader. Keys verified against a real `iris.properties`,
     * which is a plain `java.util.Properties` file rather than TOML.
     *
     * [enableShaders] is a genuine off switch rather than a reconfiguration:
     * with shaders disabled Iris hands rendering straight back to Sodium. That
     * puts this in the same small group as Shield Statuses and Ixeris - a
     * bundled jar the ClickGUI can actually switch off, not merely adjust.
     */
    object Iris : ValueGroup("Iris") {
        private val store = ModConfigStore.properties("iris.properties")

        val enableShaders by boolean("Enabled", store.readBoolean("enableShaders") ?: true)
            .onChanged { write("enableShaders" to it) }

        /**
         * The pack to load, by folder name under `shaderpacks/`. Empty means
         * none, which is how Iris ships and why bundling it costs nothing until
         * somebody asks for a pack.
         */
        val shaderPack by text("ShaderPack", store.readString("shaderPack") ?: "")
            .onChanged { write("shaderPack" to it) }

        val colorSpace by enumChoice("ColorSpace", irisColorSpace(store))
            .onChanged { write("colorSpace" to it.key) }

        val maxShadowRenderDistance by int(
            "MaxShadowRenderDistance",
            store.readInt("maxShadowRenderDistance") ?: 32,
            1..64
        ).onChanged { write("maxShadowRenderDistance" to it) }

        /** Lets a pack Iris does not recognise load anyway. Upstream warns about it. */
        val allowUnknownShaders by boolean(
            "AllowUnknownShaders",
            store.readBoolean("allowUnknownShaders") ?: false
        ).onChanged { write("allowUnknownShaders" to it) }

        val disableUpdateMessage by boolean(
            "DisableUpdateMessage",
            store.readBoolean("disableUpdateMessage") ?: false
        ).onChanged { write("disableUpdateMessage" to it) }

        val enableDebugOptions by boolean(
            "EnableDebugOptions",
            store.readBoolean("enableDebugOptions") ?: false
        ).onChanged { write("enableDebugOptions" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "iris", pair)
    }

    /**
     * ItemPhysic. Keys verified against a real `itemphysic-client.json`, which
     * nests everything under `rendering`, hence the dotted paths.
     *
     * [enabled] is the off switch. It writes ItemPhysic's `vanillaRendering`
     * inverted, so that switching it off hands dropped
     * items back to the vanilla renderer and stops changing anything.
     *
     * Worth knowing while testing: the client's own `FlatItems` module also
     * changes how dropped items are drawn. They are not the same feature -
     * FlatItems lays the sprite flat, ItemPhysic drops and tumbles the model -
     * but they act on the same render path, so run one at a time when judging
     * either.
     */
    object ItemPhysic : ValueGroup("ItemPhysic") {
        private val store = ModConfigStore.json("itemphysic-client.json")

        /**
         * The mod's off switch, the right way round.
         *
         * ItemPhysic stores `rendering.vanillaRendering` - *true* means "draw
         * items the vanilla way", i.e. the mod off. Surfacing that flag raw made
         * the ClickGUI switch mean the opposite of what it read: ticking
         * "VanillaRendering" turned ItemPhysic off, and a player looking for an
         * off switch would tick it expecting the reverse. This inverts on both
         * sides, so `Enabled` means enabled.
         */
        val enabled by boolean(
            "Enabled",
            !(store.readBoolean("rendering.vanillaRendering") ?: false)
        ).onChanged { write("rendering.vanillaRendering" to !it) }

        /** Upstream's older tumble, kept for people who prefer it. */
        val oldRotation by boolean("OldRotation", store.readBoolean("rendering.oldRotation") ?: false)
            .onChanged { write("rendering.oldRotation" to it) }

        val rotateSpeed by float("RotateSpeed", store.readFloat("rendering.rotateSpeed") ?: 1f, 0f..5f)
            .onChanged { write("rendering.rotateSpeed" to it) }

        val showPickupTooltip by boolean(
            "ShowPickupTooltip",
            store.readBoolean("rendering.showPickupTooltip") ?: true
        ).onChanged { write("rendering.showPickupTooltip" to it) }

        val tooltipOnlyOnGround by boolean(
            "TooltipOnlyOnGround",
            store.readBoolean("rendering.showPickupTooltipOnlyOnGround") ?: false
        ).onChanged { write("rendering.showPickupTooltipOnlyOnGround" to it) }

        val tooltipExtended by boolean(
            "TooltipExtended",
            store.readBoolean("rendering.showPickupTooltipExtended") ?: false
        ).onChanged { write("rendering.showPickupTooltipExtended" to it) }

        val tooltipKeybind by boolean(
            "TooltipNeedsKeybind",
            store.readBoolean("rendering.showPickupTooltipKeybind") ?: false
        ).onChanged { write("rendering.showPickupTooltipKeybind" to it) }

        val disableThrowHud by boolean(
            "DisableThrowHUD",
            store.readBoolean("rendering.disableThrowHUD") ?: false
        ).onChanged { write("rendering.disableThrowHUD" to it) }

        val tooltipOffsetX by int(
            "TooltipOffsetX",
            store.readInt("rendering.tooltipOffsetX") ?: 0,
            -200..200
        ).onChanged { write("rendering.tooltipOffsetX" to it) }

        val tooltipOffsetY by int(
            "TooltipOffsetY",
            store.readInt("rendering.tooltipOffsetY") ?: 0,
            -200..200
        ).onChanged { write("rendering.tooltipOffsetY" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "itemphysic", pair)
    }

    /**
     * Xaero's Minimap. Keys verified against a real
     * `xaero/minimap/profiles/default.cfg`, which is `key = value` with a `##`
     * comment header and no sections.
     *
     * **[displayRadar] ships off, and that is a scope decision rather than a
     * taste one.** Xaero's radar draws players and mobs as dots on the minimap
     * whether or not you can see them, which is an entity locator through
     * terrain - the line this project does not cross. It is exposed rather than
     * removed so the choice is visible and the player's own, but it is not on
     * by default and should not be made so.
     *
     * [enabled] is the off switch, which matters more here than usual:
     * the client already draws its own minimap, so running both puts two on
     * screen at once.
     */
    object XaerosMinimap : ValueGroup("XaerosMinimap") {
        private val store = ModConfigStore.equalsSeparated("xaero/minimap/profiles/default.cfg")

        /** Xaero's own master flag: with it off the minimap does not draw. */
        val enabled by boolean("Enabled", store.readBoolean("display_minimap") ?: true)
            .onChanged { write("display_minimap" to it) }

        /** See the scope note on this group. Off by default, deliberately. */
        val displayRadar by boolean("EntityRadar", store.readBoolean("display_radar") ?: false)
            .onChanged { write("display_radar" to it) }

        val minimapUiScale by int("UIScale", store.readInt("minimap_ui_scale") ?: 1, 0..10)
            .onChanged { write("minimap_ui_scale" to it) }

        val arrowScale by float("ArrowScale", store.readFloat("minimap_arrow_scale") ?: 1.5f, 0f..5f)
            .onChanged { write("minimap_arrow_scale" to it) }

        val arrowOpacity by int("ArrowOpacity", store.readInt("minimap_arrow_opacity") ?: 100, 0..100)
            .onChanged { write("minimap_arrow_opacity" to it) }

        val waypointsOnMinimap by boolean(
            "WaypointsOnMinimap",
            store.readBoolean("waypoints_on_minimap") ?: true
        ).onChanged { write("waypoints_on_minimap" to it) }

        val waypointsInWorld by boolean(
            "WaypointsInWorld",
            store.readBoolean("waypoints_in_world") ?: true
        ).onChanged { write("waypoints_in_world" to it) }

        val deathpoints by boolean("Deathpoints", store.readBoolean("deathpoints") ?: true)
            .onChanged { write("deathpoints" to it) }

        val safeMode by boolean("SafeMode", store.readBoolean("minimap_safe_mode") ?: false)
            .onChanged { write("minimap_safe_mode" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "xaerominimap", pair)
    }


    /**
     * Enchantment Glint Outline. Keys verified against a real
     * `enchantment-glint-outline.json`, which is flat rather than nested.
     *
     * [enabled] is a genuine off switch, which is why this can be bundled and
     * still satisfy the rule that every mod is controlled from here: the mod
     * reads that flag itself and falls back to the vanilla glint when it is
     * off.
     *
     * The outline colour is stored as `[r, g, b]` rather than a packed int, so
     * it is written as a JSON array. Alpha is dropped on the way out because
     * the mod has no channel for it - the ClickGUI swatch still shows one, and
     * it is ignored.
     */
    object GlintOutline : ValueGroup("GlintOutline") {
        private val store = ModConfigStore.json("enchantment-glint-outline.json")

        val enabled by boolean("Enabled", store.readBoolean("enabled") ?: true)
            .onChanged { write("enabled" to it) }

        /**
         * Upstream's own wording: dropping the vanilla glint render pass is
         * what makes the outline the only glint you see. Off means both draw.
         */
        val removeRenderPass by boolean("RemoveVanillaGlint", store.readBoolean("removeRenderPass") ?: true)
            .onChanged { write("removeRenderPass" to it) }

        val outlineSize by float("OutlineSize", store.readFloat("outline_size") ?: 20f, 0f..100f)
            .onChanged { write("outline_size" to it) }

        val renderSolid by boolean("SolidOutline", store.readBoolean("render_solid") ?: false)
            .onChanged { write("render_solid" to it) }

        val outlineColor by color("OutlineColor", glintOutlineColor(store))
            .onChanged { write("render_solid_outline_color_rgb" to glintRgb(it)) }

        val renderEquipment by boolean("OnWornArmour", store.readBoolean("render_equipment") ?: true)
            .onChanged { write("render_equipment" to it) }

        val equipmentOutlineSize by float(
            "ArmourOutlineSize",
            store.readFloat("equipment_outline_size") ?: 20f,
            0f..100f
        ).onChanged { write("equipment_outline_size" to it) }

        val renderEquipmentSolid by boolean(
            "SolidOutlineOnArmour",
            store.readBoolean("render_equipment_solid") ?: false
        ).onChanged { write("render_equipment_solid" to it) }

        // "enchant-outline", not the Modrinth slug "enchantment-glint-outline".
        // isModLoaded takes the Fabric mod id from fabric.mod.json, and the two
        // differ here. Getting it wrong is silent in the worst way: the key
        // resolves, the ClickGUI stores and redisplays the new value, and the
        // write is skipped with only a chat line. Read the id out of the jar.
        private fun write(pair: Pair<String, Any>) = applyTo(store, "enchant-outline", pair)
    }

    /**
     * Simple Voice Chat.
     *
     * **Only the master switch is bridged, and that is deliberate.** Half-bridging
     * a microphone - a mute here, a push-to-talk key there - is how somebody
     * transmits while believing they are muted. `disabled` is the mod's own single
     * flag and its own comment says exactly what it covers: "both sound and
     * microphone off". Everything finer stays in the mod's own screen, where the
     * state on display is the state that is live.
     */
    object VoiceChat : ValueGroup("VoiceChat") {
        private val store = ModConfigStore.properties("voicechat/voicechat-client.properties")

        /** Inverted: the mod stores `disabled`, the ClickGUI offers `Enabled`. */
        val enabled by boolean("Enabled", !(store.readBoolean("disabled") ?: false))
            .onChanged { write("disabled" to !it) }

        // "voicechat", not the Modrinth slug "simple-voice-chat". isModLoaded takes
        // the Fabric mod id, and the two differ here - the same mismatch that left
        // the SkinLayers bridge writing nothing for months.
        private fun write(pair: Pair<String, Any>) = applyTo(store, "voicechat", pair)
    }

    /**
     * Replay Mod. Keys read from the `replaymod.json` it writes on first launch.
     */
    object ReplayMod : ValueGroup("ReplayMod") {
        private val store = ModConfigStore.json("replaymod.json")

        /**
         * Master switch, synthesised. Replay Mod has no single enable flag - what
         * it has is one per recording source - so off stops it recording anything,
         * which is what off means for a recorder. The jar stays loaded either way;
         * removing it is the launcher's mod list.
         *
         * Explicit type: the per-source lambdas read this, and without it Kotlin's
         * inference chases itself in a circle.
         */
        val enabled: Boolean by boolean(
            "Enabled",
            (store.readBoolean("recording.recordSingleplayer") ?: true) ||
                (store.readBoolean("recording.recordServer") ?: true)
        ).onChanged { applyAll(it) }

        val recordSingleplayer: Boolean by boolean(
            "RecordSingleplayer",
            store.readBoolean("recording.recordSingleplayer") ?: true
        ).onChanged { write("recording.recordSingleplayer" to (enabled && it)) }

        val recordServer: Boolean by boolean(
            "RecordServer",
            store.readBoolean("recording.recordServer") ?: true
        ).onChanged { write("recording.recordServer" to (enabled && it)) }

        val autoStart: Boolean by boolean(
            "AutoStartRecording",
            store.readBoolean("recording.autoStartRecording") ?: true
        ).onChanged { write("recording.autoStartRecording" to (enabled && it)) }

        /** The recording indicator drawn while a replay is being captured. */
        val indicator: Boolean by boolean(
            "Indicator",
            store.readBoolean("recording.indicator") ?: true
        ).onChanged { write("recording.indicator" to it) }

        private fun applyAll(on: Boolean) = write(
            "recording.recordSingleplayer" to (on && recordSingleplayer),
            "recording.recordServer" to (on && recordServer),
            "recording.autoStartRecording" to (on && autoStart)
        )

        private fun write(vararg pairs: Pair<String, Any>) = applyTo(store, "replaymod", *pairs)
    }

    /**
     * Player Health Indicators - hearts above other players.
     *
     * Keys and their defaults read out of `Config` in the jar with `javap`, and
     * the file name out of its constant pool, rather than guessed.
     *
     * **It cannot see through terrain, and that was checked rather than assumed.**
     * The renderer submits with `RenderTypes.entityCutout`, which is depth-tested,
     * so a wall occludes the hearts the way it occludes the player. That is what
     * keeps this on the right side of the entity-locator line, and it is why the
     * `-invisible-support` fork - which exists specifically to show hearts through
     * invisibility - is not the one bundled.
     */
    /**
     * ViaFabricPlus. Keys read from a real `viafabricplus/settings.json`, which
     * is nested a section deep, so every path here is `section.key`.
     *
     * **There is no off switch, and that is the mod, not an omission.** It has a
     * protocol selector rather than an enable flag - the toggle is the launcher's
     * Recommended-mods list, which removes the jar rather than quieting it. That
     * is the recorded exception in CLAUDE.md, and it is why this group opens with
     * settings instead of `Enabled`.
     *
     * **Only the booleans are bridged.** The file also holds enum-valued strings
     * ("auto", "disabled", "kick", "right_top", "vanilla_and_modded"), and the
     * recipe is explicit that enum constants come from the jar rather than from
     * whichever value a config happens to be sitting on. Bridging those means
     * `javap` on the enum classes first; guessing one produces a value the mod
     * cannot load.
     *
     * The `debug` and `authentication` sections are deliberately absent.
     * `debug` is developer flags - the same reason Lithium's mixin kill-switches
     * are not dressed up as options - and `authentication` configures session
     * verification, which is the Simple Voice Chat argument: half-bridging a
     * credential path is how someone ends up in a state they did not choose.
     */
    object ViaFabricPlus : ValueGroup("ViaFabricPlus") {
        private val store = ModConfigStore.json("viafabricplus/settings.json")

        /** Remember the version you picked instead of asking every launch. */
        val saveProtocolVersion by boolean(
            "SaveSelectedVersion",
            store.readBoolean("general.save_selected_protocol_version") ?: true
        ).onChanged { write("general.save_selected_protocol_version" to it) }

        val showClassicLoading by boolean(
            "ClassicLoadingProgress",
            store.readBoolean("general.show_classic_loading_progress") ?: true
        ).onChanged { write("general.show_classic_loading_progress" to it) }

        /** Show the version a server advertises in the server list. */
        val showAdvertisedVersion by boolean(
            "ShowServerVersion",
            store.readBoolean("general.show_advertised_server_version") ?: true
        ).onChanged { write("general.show_advertised_server_version" to it) }

        val legacySkins by boolean(
            "SkinsInLegacyVersions",
            store.readBoolean("general.load_skins_and_skulls_in_legacy_versions") ?: true
        ).onChanged { write("general.load_skins_and_skulls_in_legacy_versions" to it) }

        val alphaInventoryActions by boolean(
            "AlphaInventoryActions",
            store.readBoolean("general.emulate_inventory_actions_in_alpha_versions") ?: true
        ).onChanged { write("general.emulate_inventory_actions_in_alpha_versions" to it) }

        val saveScrollPosition by boolean(
            "SaveScrollPosition",
            store.readBoolean("general.save_scroll_position_in_slot_screens") ?: true
        ).onChanged { write("general.save_scroll_position_in_slot_screens" to it) }

        /** Off in the mod's own default, and left that way here. */
        val blockConnections by boolean(
            "ExperimentalBlockConnections",
            store.readBoolean("general.experimental_block_connections") ?: false
        ).onChanged { write("general.experimental_block_connections" to it) }

        val removeBubblePop by boolean(
            "RemoveBubblePopSound",
            store.readBoolean("visual.remove_bubble_pop_sound") ?: false
        ).onChanged { write("visual.remove_bubble_pop_sound" to it) }

        val hideEmptyBubbles by boolean(
            "HideEmptyBubbleIcons",
            store.readBoolean("visual.hide_empty_bubble_icons") ?: false
        ).onChanged { write("visual.hide_empty_bubble_icons" to it) }

        val hideVillagerProfession by boolean(
            "HideVillagerProfession",
            store.readBoolean("visual.hide_villager_profession") ?: false
        ).onChanged { write("visual.hide_villager_profession" to it) }

        val bedrockReplacePort by boolean(
            "BedrockReplaceDefaultPort",
            store.readBoolean("bedrock.replace_default_port") ?: true
        ).onChanged { write("bedrock.replace_default_port" to it) }

        val bedrockExperimental by boolean(
            "BedrockExperimentalFeatures",
            store.readBoolean("bedrock.experimental_features") ?: true
        ).onChanged { write("bedrock.experimental_features" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "viafabricplus", pair)
    }

    object HealthIndicators : ValueGroup("HealthIndicators") {
        // Seeded, because this mod writes its config only once something changes
        // in its own screen - so without a seed the very first ClickGUI change
        // would be silently dropped on a fresh install. The three fields and
        // their defaults are the whole of its Config class, read with javap:
        // renderingEnabled=true, heartStackingEnabled=true, heartOffset=2.
        private val store = ModConfigStore.json(
            "healthindicators.json",
            JsonObject().apply {
                addProperty("renderingEnabled", true)
                addProperty("heartStackingEnabled", true)
                addProperty("heartOffset", 2)
            }
        )

        /** The mod's own master flag. */
        val enabled by boolean("Enabled", store.readBoolean("renderingEnabled") ?: true)
            .onChanged { write("renderingEnabled" to it) }

        /** Stack the hearts into rows instead of running them off sideways. */
        val heartStacking by boolean(
            "HeartStacking",
            store.readBoolean("heartStackingEnabled") ?: true
        ).onChanged { write("heartStackingEnabled" to it) }

        /** Vertical offset above the nametag. The jar's own default is 2. */
        val heartOffset by int("HeartOffset", store.readInt("heartOffset") ?: 2, 0..10)
            .onChanged { write("heartOffset" to it) }

        // Mod id "healthindicators", read from the jar's fabric.mod.json. It
        // happens to match neither of this project's two slugs for it.
        private fun write(pair: Pair<String, Any>) = applyTo(store, "healthindicators", pair)
    }

    object Jade : ValueGroup("Jade") {

        /**
         * Master switch, and Jade's own rather than a synthesised one:
         * `general.displayTooltip` false means the overlay does not draw at all.
         * It was already bridged, but as "Tooltip" three levels down under
         * General, where nobody looking to turn Jade off would find it. Same key,
         * same write - moved to where the question is asked.
         */
        val enabled by boolean("Enabled", jadeBool("general.displayTooltip", true))
            .onChanged { write("general.displayTooltip" to it) }

        init {
            treeAll(General, Overlay, Content, Blocks, Entities, Accessibility)
        }

        private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)

        /** What Jade looks at, and when it shows itself. */
        object General : ValueGroup("General") {
            val blocks by boolean("Blocks", jadeBool("general.displayBlocks", true))
                .onChanged { write("general.displayBlocks" to it) }

            val entities by boolean("Entities", jadeBool("general.displayEntities", true))
                .onChanged { write("general.displayEntities" to it) }

            val bosses by boolean("Bosses", jadeBool("general.displayBosses", true))
                .onChanged { write("general.displayBosses" to it) }

            /** Toggle with the key, hold the key, or a cut-down always-on readout. */
            val displayMode by enumChoice(
                "DisplayMode",
                jadeEnum(JadeDisplayMode.entries, "general.displayMode", JadeDisplayMode.TOGGLE)
            ).onChanged { write("general.displayMode" to it.key) }

            /** Whether looking at a fluid counts as looking at a block. */
            val fluidMode by enumChoice(
                "FluidMode",
                jadeEnum(JadeFluidMode.entries, "general.fluidMode", JadeFluidMode.ANY)
            ).onChanged { write("general.fluidMode" to it.key) }

            /** Trace from the camera or from the eyes - they differ in third person. */
            val perspective by enumChoice(
                "Perspective",
                jadeEnum(JadePerspective.entries, "general.perspectiveMode", JadePerspective.CAMERA)
            ).onChanged { write("general.perspectiveMode" to it.key) }

            /** Extra blocks of reach for the readout only. Interaction is unchanged. */
            val extendedReach by int("ExtendedReach", jadeInt("general.extendedReach", 0), 0..32)
                .onChanged { write("general.extendedReach" to it) }

            val modNameOnItems by boolean(
                "ModNameOnItemTooltips", jadeBool("general.itemModNameTooltip", true)
            ).onChanged { write("general.itemModNameTooltip" to it) }

            /** What gives way when the readout and a boss bar want the same space. */
            val bossBarOverlap by enumChoice(
                "BossBarOverlap",
                jadeEnum(JadeBossBar.entries, "general.bossBarOverlapMode", JadeBossBar.PUSH_DOWN)
            ).onChanged { write("general.bossBarOverlapMode" to it.key) }

            /** Report a disguised block as what it is pretending to be. */
            val builtinCamouflage by boolean(
                "BuiltinCamouflage", jadeBool("general.builtinCamouflage", true)
            ).onChanged { write("general.builtinCamouflage" to it) }

            val hideWhileTabList by boolean(
                "HideWhileTabList", jadeBool("general.hideFromTabList", true)
            ).onChanged { write("general.hideFromTabList" to it) }

            val hideInScreens by boolean("HideInScreens", jadeBool("general.hideFromGUIs", true))
                .onChanged { write("general.hideFromGUIs" to it) }

            private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)
        }

        /** Where the readout sits, and how it is drawn. */
        object Overlay : ValueGroup("Overlay") {
            /** Fraction across the screen, 0 left to 1 right. */
            val posX by float("PositionX", jadeFloat("overlay.overlayPosX", 0.5f), 0f..1f)
                .onChanged { write("overlay.overlayPosX" to it) }

            /** Fraction down the screen, 0 top to 1 bottom. */
            val posY by float("PositionY", jadeFloat("overlay.overlayPosY", 1f), 0f..1f)
                .onChanged { write("overlay.overlayPosY" to it) }

            /** Which point of the box the position refers to. */
            val anchorX by float("AnchorX", jadeFloat("overlay.overlayAnchorX", 0.5f), 0f..1f)
                .onChanged { write("overlay.overlayAnchorX" to it) }

            val anchorY by float("AnchorY", jadeFloat("overlay.overlayAnchorY", 0f), 0f..1f)
                .onChanged { write("overlay.overlayAnchorY" to it) }

            val scale by float("Scale", jadeFloat("overlay.overlayScale", 1f), 0.25f..2f)
                .onChanged { write("overlay.overlayScale" to it) }

            /** Shrink rather than overflow once the box passes this share of the screen. */
            val autoScaleThreshold by float(
                "AutoScaleThreshold", jadeFloat("overlay.autoScaleThreshold", 0.4f), 0f..1f
            ).onChanged { write("overlay.autoScaleThreshold" to it) }

            val backgroundAlpha by float("BackgroundAlpha", jadeFloat("overlay.alpha", 0.7f), 0f..1f)
                .onChanged { write("overlay.alpha" to it) }

            val icon by enumChoice(
                "Icon", jadeEnum(JadeIconMode.entries, "overlay.iconMode", JadeIconMode.TOP)
            ).onChanged { write("overlay.iconMode" to it.key) }

            val animation by boolean("Animation", jadeBool("overlay.animation", true))
                .onChanged { write("overlay.animation" to it) }

            /** Seconds the readout lingers after you look away. 0 hides it at once. */
            val disappearingDelay by float(
                "DisappearingDelay", jadeFloat("overlay.disappearingDelay", 0f), 0f..5f
            ).onChanged { write("overlay.disappearingDelay" to it) }

            private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)
        }

        /** Jade's own lines: what is named, and what identifying detail comes with it. */
        object Content : ValueGroup("Content") {
            val objectName by boolean("ObjectName", jadeBool("plugin.jade.object_name", true))
                .onChanged { write("plugin.jade.object_name" to it) }

            val modName by enumChoice(
                "ModName", jadeEnum(JadeModName.entries, "plugin.jade.mod_name", JadeModName.ON)
            ).onChanged { write("plugin.jade.mod_name" to it.key) }

            val modNameTranslated by boolean(
                "ModNameTranslated", jadeBool("plugin.jade.mod_name\\.translated", true)
            ).onChanged { write("plugin.jade.mod_name\\.translated" to it) }

            /** The registry id, e.g. `minecraft:oak_log`. */
            val registryName by enumChoice(
                "RegistryName",
                jadeEnum(JadeRegistryName.entries, "plugin.jade.registry_name", JadeRegistryName.OFF)
            ).onChanged { write("plugin.jade.registry_name" to it.key) }

            val registryNameSpecialIds by boolean(
                "RegistryNameSpecialIds", jadeBool("plugin.jade.registry_name\\.special", false)
            ).onChanged { write("plugin.jade.registry_name\\.special" to it) }

            val coordinates by boolean("Coordinates", jadeBool("plugin.jade.coordinates", false))
                .onChanged { write("plugin.jade.coordinates" to it) }

            /** Coordinates relative to you rather than absolute. */
            val coordinatesRelative by boolean(
                "CoordinatesRelative", jadeBool("plugin.jade.coordinates\\.rel", false)
            ).onChanged { write("plugin.jade.coordinates\\.rel" to it) }

            val distance by boolean("Distance", jadeBool("plugin.jade.distance", false))
                .onChanged { write("plugin.jade.distance" to it) }

            val blockStates by boolean("BlockStates", jadeBool("plugin.jade.block_states", false))
                .onChanged { write("plugin.jade.block_states" to it) }

            val blockProperties by boolean(
                "BlockProperties", jadeBool("plugin.jade.block_properties", false)
            ).onChanged { write("plugin.jade.block_properties" to it) }

            val blockFace by boolean("BlockFace", jadeBool("plugin.jade.block_face", false))
                .onChanged { write("plugin.jade.block_face" to it) }

            val lootTable by boolean("LootTable", jadeBool("plugin.jade.loot_table", false))
                .onChanged { write("plugin.jade.loot_table" to it) }

            private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)
        }

        /** What Jade reports about blocks. */
        object Blocks : ValueGroup("Blocks") {
            val harvestTool by boolean("HarvestTool", jadeBool("plugin.minecraft.harvest_tool", true))
                .onChanged { write("plugin.minecraft.harvest_tool" to it) }

            val showEffectiveTool by boolean(
                "ShowEffectiveTool", jadeBool("plugin.minecraft.harvest_tool\\.effective_tool", true)
            ).onChanged { write("plugin.minecraft.harvest_tool\\.effective_tool" to it) }

            val showUnbreakable by boolean(
                "ShowUnbreakable", jadeBool("plugin.minecraft.harvest_tool\\.show_unbreakable", false)
            ).onChanged { write("plugin.minecraft.harvest_tool\\.show_unbreakable" to it) }

            val harvestInCreative by boolean(
                "HarvestInCreative", jadeBool("plugin.minecraft.harvest_tool\\.creative", false)
            ).onChanged { write("plugin.minecraft.harvest_tool\\.creative" to it) }

            val harvestOnNewLine by boolean(
                "HarvestOnNewLine", jadeBool("plugin.minecraft.harvest_tool\\.new_line", false)
            ).onChanged { write("plugin.minecraft.harvest_tool\\.new_line" to it) }

            val breakingProgress by boolean(
                "BreakingProgress", jadeBool("plugin.minecraft.breaking_progress", true)
            ).onChanged { write("plugin.minecraft.breaking_progress" to it) }

            val cropProgress by boolean("CropProgress", jadeBool("plugin.minecraft.crop_progress", true))
                .onChanged { write("plugin.minecraft.crop_progress" to it) }

            val itemStorage by boolean("ItemStorage", jadeBool("plugin.minecraft.item_storage", true))
                .onChanged { write("plugin.minecraft.item_storage" to it) }

            val itemsPerLine by int(
                "ItemsPerLine", jadeInt("plugin.minecraft.item_storage\\.items_per_line", 9), 1..18
            ).onChanged { write("plugin.minecraft.item_storage\\.items_per_line" to it) }

            val fluidStorage by boolean("FluidStorage", jadeBool("plugin.minecraft.fluid_storage", true))
                .onChanged { write("plugin.minecraft.fluid_storage" to it) }

            val energyStorage by boolean("EnergyStorage", jadeBool("plugin.minecraft.energy_storage", true))
                .onChanged { write("plugin.minecraft.energy_storage" to it) }

            val redstone by boolean("Redstone", jadeBool("plugin.minecraft.redstone", true))
                .onChanged { write("plugin.minecraft.redstone" to it) }

            val mobSpawner by boolean("MobSpawner", jadeBool("plugin.minecraft.mob_spawner", true))
                .onChanged { write("plugin.minecraft.mob_spawner" to it) }

            val brewingStand by boolean("BrewingStand", jadeBool("plugin.minecraft.brewing_stand", true))
                .onChanged { write("plugin.minecraft.brewing_stand" to it) }

            val furnace by boolean("Furnace", jadeBool("plugin.minecraft.furnace", true))
                .onChanged { write("plugin.minecraft.furnace" to it) }

            val jukebox by boolean("Jukebox", jadeBool("plugin.minecraft.jukebox", true))
                .onChanged { write("plugin.minecraft.jukebox" to it) }

            val noteBlock by boolean("NoteBlock", jadeBool("plugin.minecraft.note_block", true))
                .onChanged { write("plugin.minecraft.note_block" to it) }

            val beehive by boolean("Beehive", jadeBool("plugin.minecraft.beehive", true))
                .onChanged { write("plugin.minecraft.beehive" to it) }

            val lectern by boolean("Lectern", jadeBool("plugin.minecraft.lectern", true))
                .onChanged { write("plugin.minecraft.lectern" to it) }

            val commandBlock by boolean("CommandBlock", jadeBool("plugin.minecraft.command_block", true))
                .onChanged { write("plugin.minecraft.command_block" to it) }

            /** Whether a TNT block is stable, and what would set it off. */
            val tntStability by boolean("TntStability", jadeBool("plugin.minecraft.tnt_stability", true))
                .onChanged { write("plugin.minecraft.tnt_stability" to it) }

            val waxed by boolean("Waxed", jadeBool("plugin.minecraft.waxed", true))
                .onChanged { write("plugin.minecraft.waxed" to it) }

            val playerHead by boolean("PlayerHead", jadeBool("plugin.minecraft.player_head", true))
                .onChanged { write("plugin.minecraft.player_head" to it) }

            val enchantmentPower by boolean(
                "EnchantmentPower", jadeBool("plugin.minecraft.enchantment_power", true)
            ).onChanged { write("plugin.minecraft.enchantment_power" to it) }

            private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)
        }

        /** What Jade reports about entities. */
        object Entities : ValueGroup("Entities") {
            val health by boolean("Health", jadeBool("plugin.minecraft.entity_health", true))
                .onChanged { write("plugin.minecraft.entity_health" to it) }

            /** Print `12/20` instead of drawing twenty hearts. */
            val healthAsNumbers by boolean(
                "HealthAsNumbers", jadeBool("plugin.minecraft.entity_health\\.show_fractions", false)
            ).onChanged { write("plugin.minecraft.entity_health\\.show_fractions" to it) }

            /** Above this much health, switch to a number rather than a wall of icons. */
            val healthIconLimit by int(
                "HealthIconLimit", jadeInt("plugin.minecraft.entity_health\\.max_for_render", 40), 0..100
            ).onChanged { write("plugin.minecraft.entity_health\\.max_for_render" to it) }

            val healthIconsPerLine by int(
                "HealthIconsPerLine", jadeInt("plugin.minecraft.entity_health\\.icons_per_line", 10), 1..40
            ).onChanged { write("plugin.minecraft.entity_health\\.icons_per_line" to it) }

            val armor by boolean("Armor", jadeBool("plugin.minecraft.entity_armor", true))
                .onChanged { write("plugin.minecraft.entity_armor" to it) }

            val armorIconLimit by int(
                "ArmorIconLimit", jadeInt("plugin.minecraft.entity_armor\\.max_for_render", 20), 0..100
            ).onChanged { write("plugin.minecraft.entity_armor\\.max_for_render" to it) }

            val potionEffects by boolean("PotionEffects", jadeBool("plugin.minecraft.potion_effects", true))
                .onChanged { write("plugin.minecraft.potion_effects" to it) }

            val potionEffectLimit by int(
                "PotionEffectLimit", jadeInt("plugin.minecraft.potion_effects\\.limit", 7), 1..16
            ).onChanged { write("plugin.minecraft.potion_effects\\.limit" to it) }

            val mobGrowth by boolean("MobGrowth", jadeBool("plugin.minecraft.mob_growth", true))
                .onChanged { write("plugin.minecraft.mob_growth" to it) }

            val mobBreeding by boolean("MobBreeding", jadeBool("plugin.minecraft.mob_breeding", true))
                .onChanged { write("plugin.minecraft.mob_breeding" to it) }

            val animalOwner by boolean("AnimalOwner", jadeBool("plugin.minecraft.animal_owner", true))
                .onChanged { write("plugin.minecraft.animal_owner" to it) }

            val petArmor by enumChoice(
                "PetArmor",
                jadeEnum(JadePetArmor.entries, "plugin.minecraft.pet_armor", JadePetArmor.SHOW_DAMAGEABLE)
            ).onChanged { write("plugin.minecraft.pet_armor" to it.key) }

            val villagerProfession by boolean(
                "VillagerProfession", jadeBool("plugin.minecraft.villager_profession", true)
            ).onChanged { write("plugin.minecraft.villager_profession" to it) }

            /** How far along a zombie villager's cure is. */
            val zombieVillager by boolean(
                "ZombieVillager", jadeBool("plugin.minecraft.zombie_villager", true)
            ).onChanged { write("plugin.minecraft.zombie_villager" to it) }

            val horseStats by boolean("HorseStats", jadeBool("plugin.minecraft.horse_stats", true))
                .onChanged { write("plugin.minecraft.horse_stats" to it) }

            /** What a sheared or milked mob will give next, and when. */
            val nextDrop by boolean("NextDrop", jadeBool("plugin.minecraft.next_entity_drop", true))
                .onChanged { write("plugin.minecraft.next_entity_drop" to it) }

            val itemFrame by boolean("ItemFrame", jadeBool("plugin.minecraft.item_frame", true))
                .onChanged { write("plugin.minecraft.item_frame" to it) }

            val armorStand by boolean("ArmorStand", jadeBool("plugin.minecraft.armor_stand", true))
                .onChanged { write("plugin.minecraft.armor_stand" to it) }

            val painting by boolean("Painting", jadeBool("plugin.minecraft.painting", true))
                .onChanged { write("plugin.minecraft.painting" to it) }

            private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)
        }

        /** Jade's accessibility options, including its screen reader. */
        object Accessibility : ValueGroup("Accessibility") {
            val textToSpeech by boolean(
                "TextToSpeech", jadeBool("accessibility.enableTextToSpeech", false)
            ).onChanged { write("accessibility.enableTextToSpeech" to it) }

            val textToSpeechMode by enumChoice(
                "TextToSpeechMode",
                jadeEnum(JadeTtsMode.entries, "accessibility.ttsMode", JadeTtsMode.TOGGLE)
            ).onChanged { write("accessibility.ttsMode" to it.key) }

            val narrateKeys by boolean("NarrateKeys", jadeBool("accessibility.narrateKeys", false))
                .onChanged { write("accessibility.narrateKeys" to it) }

            /** Mirror the readout for a left-handed layout. */
            val flipMainHand by boolean("FlipMainHand", jadeBool("accessibility.flipMainHand", false))
                .onChanged { write("accessibility.flipMainHand" to it) }

            val textBackgroundOpacity by float(
                "TextBackgroundOpacity", jadeFloat("accessibility.textBackgroundOpacity", 0f), 0f..1f
            ).onChanged { write("accessibility.textBackgroundOpacity" to it) }

            private fun write(vararg pairs: Pair<String, Any>) = applyTo(jadeStore, JADE_ID, *pairs)
        }
    }

    private const val KEY_ENTITY_CULLING = "performance.use_entity_culling"
    private const val KEY_FOG_OCCLUSION = "performance.use_fog_occlusion"
    private const val KEY_FACE_CULLING = "performance.use_block_face_culling"
    private const val KEY_ANIMATE = "performance.animate_only_visible_textures"
    private const val KEY_THREADS = "performance.chunk_builder_threads"
    private const val KEY_HIDDEN_FLUID = "quality.hidden_fluid_culling"

    /**
     * Writes a change through to the mod, or explains why it did nothing.
     *
     * Silence would be the wrong behaviour on both failure paths: a mod that is
     * not installed and a config file that has never been written look
     * identical from the ClickGUI, and in both cases the switch the player just
     * moved is not going to do anything.
     */
    /**
     * Sodium Extra. Keys verified against a real `sodium-extra-options.json`;
     * the two enums against `SodiumExtraGameOptions$OverlayCorner` and
     * `$TextContrast` in the jar, because a config only shows the constant
     * currently selected.
     *
     * This is the mod carrying the FPS readout, the animation and particle
     * switches and the toast filter - the settings a player actually reaches
     * for. It was bundled without a bridge, so until now all of it lived in
     * Sodium's own video-settings screen.
     *
     * The fog block is deliberately not here. Its `dimension_overrides` and
     * `protected_gameplay` sections are per-dimension maps rather than flat
     * values, and `CustomAmbience` already owns fog in this client.
     */
    object SodiumExtra : ValueGroup("SodiumExtra") {

        init {
            treeAll(Animations, Particles, Details, Render, Overlay)
        }

        /** Texture animation. Turning these off is a real gain on weak GPUs. */
        object Animations : ValueGroup("Animations") {
            val all by boolean("All", seBool("animation_settings.animation", true))
                .onChanged { seWrite("animation_settings.animation" to it) }

            val water by boolean("Water", seBool("animation_settings.water", true))
                .onChanged { seWrite("animation_settings.water" to it) }

            val lava by boolean("Lava", seBool("animation_settings.lava", true))
                .onChanged { seWrite("animation_settings.lava" to it) }

            val fire by boolean("Fire", seBool("animation_settings.fire", true))
                .onChanged { seWrite("animation_settings.fire" to it) }

            val portal by boolean("Portal", seBool("animation_settings.portal", true))
                .onChanged { seWrite("animation_settings.portal" to it) }

            val blocks by boolean("Blocks", seBool("animation_settings.block_animations", true))
                .onChanged { seWrite("animation_settings.block_animations" to it) }

            val sculkSensor by boolean("SculkSensor", seBool("animation_settings.sculk_sensor", true))
                .onChanged { seWrite("animation_settings.sculk_sensor" to it) }
        }

        object Particles : ValueGroup("Particles") {
            val all by boolean("All", seBool("particle_settings.particles", true))
                .onChanged { seWrite("particle_settings.particles" to it) }

            val rainSplash by boolean("RainSplash", seBool("particle_settings.rain_splash", true))
                .onChanged { seWrite("particle_settings.rain_splash" to it) }

            val blockBreak by boolean("BlockBreak", seBool("particle_settings.block_break", true))
                .onChanged { seWrite("particle_settings.block_break" to it) }

            val blockBreaking by boolean("BlockBreaking", seBool("particle_settings.block_breaking", true))
                .onChanged { seWrite("particle_settings.block_breaking" to it) }
        }

        /** Sky and world detail. */
        object Details : ValueGroup("Details") {
            val sky by boolean("Sky", seBool("detail_settings.sky", true))
                .onChanged { seWrite("detail_settings.sky" to it) }

            val sun by boolean("Sun", seBool("detail_settings.sun", true))
                .onChanged { seWrite("detail_settings.sun" to it) }

            val moon by boolean("Moon", seBool("detail_settings.moon", true))
                .onChanged { seWrite("detail_settings.moon" to it) }

            val stars by boolean("Stars", seBool("detail_settings.stars", true))
                .onChanged { seWrite("detail_settings.stars" to it) }

            val rainSnow by boolean("RainSnow", seBool("detail_settings.rain_snow", true))
                .onChanged { seWrite("detail_settings.rain_snow" to it) }

            val biomeColors by boolean("BiomeColors", seBool("detail_settings.biome_colors", true))
                .onChanged { seWrite("detail_settings.biome_colors" to it) }

            val skyColors by boolean("SkyColors", seBool("detail_settings.sky_colors", true))
                .onChanged { seWrite("detail_settings.sky_colors" to it) }
        }

        /** Per-entity and per-block-entity rendering. */
        object Render : ValueGroup("Render") {
            val lightUpdates by boolean("LightUpdates", seBool("render_settings.light_updates", true))
                .onChanged { seWrite("render_settings.light_updates" to it) }

            val itemFrame by boolean("ItemFrame", seBool("render_settings.item_frame", true))
                .onChanged { seWrite("render_settings.item_frame" to it) }

            val armorStand by boolean("ArmorStand", seBool("render_settings.armor_stand", true))
                .onChanged { seWrite("render_settings.armor_stand" to it) }

            val painting by boolean("Painting", seBool("render_settings.painting", true))
                .onChanged { seWrite("render_settings.painting" to it) }

            val piston by boolean("Piston", seBool("render_settings.piston", true))
                .onChanged { seWrite("render_settings.piston" to it) }

            val beaconBeam by boolean("BeaconBeam", seBool("render_settings.beacon_beam", true))
                .onChanged { seWrite("render_settings.beacon_beam" to it) }

            /** Stops a beacon beam being drawn all the way to the build limit. */
            val limitBeaconBeamHeight by boolean(
                "LimitBeaconBeamHeight",
                seBool("render_settings.limit_beacon_beam_height", false)
            ).onChanged { seWrite("render_settings.limit_beacon_beam_height" to it) }

            val enchantingTableBook by boolean(
                "EnchantingTableBook",
                seBool("render_settings.enchanting_table_book", true)
            ).onChanged { seWrite("render_settings.enchanting_table_book" to it) }

            val itemFrameNameTag by boolean(
                "ItemFrameNameTag",
                seBool("render_settings.item_frame_name_tag", true)
            ).onChanged { seWrite("render_settings.item_frame_name_tag" to it) }

            val playerNameTag by boolean("PlayerNameTag", seBool("render_settings.player_name_tag", true))
                .onChanged { seWrite("render_settings.player_name_tag" to it) }
        }

        /** The on-screen readouts and the toast filter. */
        object Overlay : ValueGroup("Overlay") {

            /**
             * Master switch for the two readouts Sodium Extra *draws*, synthesised
             * because the mod has no enable flag of its own.
             *
             * Deliberately narrow. Sodium Extra is mostly an options screen for
             * things vanilla already renders - particles, weather, fog - and a
             * master over all of that would be an off switch that costs frames,
             * which is the opposite of the rule's intent. What it adds to the
             * screen is the FPS line and the coordinates line; those are what a
             * player means by turning it off.
             *
             * The toasts, the F3 refresh rate and the cloud height are filters
             * and tweaks over vanilla's own rendering, not overlays of Sodium
             * Extra's, so they stay independent.
             *
             * Explicit type: the two lambdas below read this, and Kotlin's
             * inference otherwise chases itself in a circle.
             */
            val enabled: Boolean by boolean(
                "Enabled",
                seBool("extra_settings.show_fps", false) || seBool("extra_settings.show_coords", false)
            ).onChanged { on ->
                seWrite(
                    "extra_settings.show_fps" to (on && showFps),
                    "extra_settings.show_coords" to (on && showCoords)
                )
            }

            val showFps: Boolean by boolean("ShowFps", seBool("extra_settings.show_fps", false))
                .onChanged { seWrite("extra_settings.show_fps" to (enabled && it)) }

            /** The longer FPS line, with the minimum and average beside the current. */
            val extendedFps by boolean("ExtendedFps", seBool("extra_settings.show_f_p_s_extended", true))
                .onChanged { seWrite("extra_settings.show_f_p_s_extended" to it) }

            val showCoords: Boolean by boolean("ShowCoords", seBool("extra_settings.show_coords", false))
                .onChanged { seWrite("extra_settings.show_coords" to (enabled && it)) }

            val corner by enumChoice(
                "Corner",
                seEnum(SodiumExtraCorner.entries, "extra_settings.overlay_corner", SodiumExtraCorner.TOP_LEFT)
            ).onChanged { seWrite("extra_settings.overlay_corner" to it.key) }

            val textContrast by enumChoice(
                "TextContrast",
                seEnum(SodiumExtraContrast.entries, "extra_settings.text_contrast", SodiumExtraContrast.NONE)
            ).onChanged { seWrite("extra_settings.text_contrast" to it.key) }

            val toasts by boolean("Toasts", seBool("extra_settings.toasts", true))
                .onChanged { seWrite("extra_settings.toasts" to it) }

            val advancementToast by boolean("AdvancementToast", seBool("extra_settings.advancement_toast", true))
                .onChanged { seWrite("extra_settings.advancement_toast" to it) }

            val recipeToast by boolean("RecipeToast", seBool("extra_settings.recipe_toast", true))
                .onChanged { seWrite("extra_settings.recipe_toast" to it) }

            val systemToast by boolean("SystemToast", seBool("extra_settings.system_toast", true))
                .onChanged { seWrite("extra_settings.system_toast" to it) }

            val tutorialToast by boolean("TutorialToast", seBool("extra_settings.tutorial_toast", true))
                .onChanged { seWrite("extra_settings.tutorial_toast" to it) }

            /** Stops the F3 screen rewriting itself every frame. */
            val steadyDebugHud by boolean("SteadyDebugHud", seBool("extra_settings.steady_debug_hud", true))
                .onChanged { seWrite("extra_settings.steady_debug_hud" to it) }

            val steadyDebugHudInterval by int(
                "SteadyDebugHudInterval",
                seInt("extra_settings.steady_debug_hud_refresh_interval", 1),
                1..20
            ).onChanged { seWrite("extra_settings.steady_debug_hud_refresh_interval" to it) }

            val cloudHeightOverride by boolean(
                "CloudHeightOverride",
                seBool("extra_settings.cloud_height_override", false)
            ).onChanged { seWrite("extra_settings.cloud_height_override" to it) }

            val cloudHeight by int("CloudHeight", seInt("extra_settings.cloud_height", 192), 0..320)
                .onChanged { seWrite("extra_settings.cloud_height" to it) }

            /** Removes the sneak animation delay. Visual only. */
            val instantSneak by boolean("InstantSneak", seBool("extra_settings.instant_sneak", false))
                .onChanged { seWrite("extra_settings.instant_sneak" to it) }

            val adaptiveSync by boolean("AdaptiveSync", seBool("extra_settings.use_adaptive_sync", false))
                .onChanged { seWrite("extra_settings.use_adaptive_sync" to it) }

            /** Blocks a server's own shader packs from being applied. */
            val preventShaders by boolean("PreventShaders", seBool("extra_settings.prevent_shaders", false))
                .onChanged { seWrite("extra_settings.prevent_shaders" to it) }
        }
    }

    /**
     * AppleSkin. Keys verified against a real `appleskin.json5`.
     *
     * This module's own notes used to say AppleSkin "stores its settings
     * through NeoForge's TOML config spec, which this bridge does not speak".
     * That is wrong, and it is why the mod went unbridged: the Fabric build
     * writes plain JSON with `//` comments, and Gson reads comments in the
     * lenient mode `JsonParser` already uses. Checked by parsing the real file
     * with the same call `JsonConfigStore` makes - nine keys, all readable.
     *
     * Rewriting the file drops upstream's comments, which AppleSkin restores
     * the next time it saves. It never fails to read its own file for want of
     * them.
     */
    object AppleSkin : ValueGroup("AppleSkin") {
        private val store = ModConfigStore.json("appleskin.json5")

        /**
         * Master switch, synthesised. AppleSkin has no enable flag of its own -
         * what it has is one flag per readout - so off here writes all eight
         * false in a single click and the food HUD and tooltips go back to
         * vanilla. On restores the individual choices below.
         *
         * AppleSkin is not an optimisation: it draws a saturation overlay, an
         * exhaustion underlay and food values on tooltips. A mod you can see is
         * a mod you can turn off.
         *
         * Explicit type: the per-readout lambdas read this, and without it
         * Kotlin's inference chases itself in a circle.
         */
        val enabled: Boolean by boolean(
            "Enabled",
            (store.readBoolean("showSaturationHudOverlay") ?: true) ||
                (store.readBoolean("showFoodValuesHudOverlay") ?: true) ||
                (store.readBoolean("showFoodValuesInTooltip") ?: true)
        ).onChanged { applyAll(it) }

        /** Hunger and saturation numbers on a food item's tooltip, on shift. */
        val foodTooltip: Boolean by boolean("FoodTooltip", store.readBoolean("showFoodValuesInTooltip") ?: true)
            .onChanged { write("showFoodValuesInTooltip" to (enabled && it)) }

        /** The same tooltip without having to hold shift. */
        val foodTooltipAlways: Boolean by boolean(
            "FoodTooltipAlways",
            store.readBoolean("showFoodValuesInTooltipAlways") ?: true
        ).onChanged { write("showFoodValuesInTooltipAlways" to (enabled && it)) }

        /** Saturation drawn over the hunger bar. The headline feature. */
        val saturationOverlay: Boolean by boolean(
            "SaturationOverlay",
            store.readBoolean("showSaturationHudOverlay") ?: true
        ).onChanged { write("showSaturationHudOverlay" to (enabled && it)) }

        /** What the food you are holding would restore, previewed on the bar. */
        val heldFoodPreview: Boolean by boolean(
            "HeldFoodPreview",
            store.readBoolean("showFoodValuesHudOverlay") ?: true
        ).onChanged { write("showFoodValuesHudOverlay" to (enabled && it)) }

        val previewFromOffhand: Boolean by boolean(
            "PreviewFromOffhand",
            store.readBoolean("showFoodValuesHudOverlayWhenOffhand") ?: true
        ).onChanged { write("showFoodValuesHudOverlayWhenOffhand" to (enabled && it)) }

        /** Exhaustion as a bar behind the hunger row - how close the next tick is. */
        val exhaustionUnderlay: Boolean by boolean(
            "ExhaustionUnderlay",
            store.readBoolean("showFoodExhaustionHudUnderlay") ?: true
        ).onChanged { write("showFoodExhaustionHudUnderlay" to (enabled && it)) }

        /** Estimated health the held food would restore, on the health bar. */
        val healthPreview: Boolean by boolean(
            "HealthPreview",
            store.readBoolean("showFoodHealthHudOverlay") ?: true
        ).onChanged { write("showFoodHealthHudOverlay" to (enabled && it)) }

        /** Whether the preview icons shake along with vanilla's own animation. */
        val vanillaAnimations: Boolean by boolean(
            "VanillaAnimations",
            store.readBoolean("showVanillaAnimationsOverlay") ?: true
        ).onChanged { write("showVanillaAnimationsOverlay" to (enabled && it)) }

        /** How visible the flashing preview icons get at their peak. */
        val flashAlpha by float("FlashAlpha", store.readFloat("maxHudOverlayFlashAlpha") ?: 0.65f, 0f..1f)
            .onChanged { write("maxHudOverlayFlashAlpha" to it) }

        /** Re-applies every readout against the master switch. */
        private fun applyAll(on: Boolean) {
            write("showFoodValuesInTooltip" to (on && foodTooltip))
            write("showFoodValuesInTooltipAlways" to (on && foodTooltipAlways))
            write("showSaturationHudOverlay" to (on && saturationOverlay))
            write("showFoodValuesHudOverlay" to (on && heldFoodPreview))
            write("showFoodValuesHudOverlayWhenOffhand" to (on && previewFromOffhand))
            write("showFoodExhaustionHudUnderlay" to (on && exhaustionUnderlay))
            write("showFoodHealthHudOverlay" to (on && healthPreview))
            write("showVanillaAnimationsOverlay" to (on && vanillaAnimations))
        }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "appleskin", pair)
    }

    /**
     * MoreCulling. Keys verified against a real `moreculling.toml`.
     *
     * Culls block faces and block entities that cannot be seen - the half
     * EntityCulling does not do. Its own screen is a Cloth Config page reached
     * through Sodium's video settings, which is two menus deep from anywhere a
     * player would look.
     *
     * `dontCull` is not here: it is a block-id allow list, and a text field for
     * registry names belongs in a list editor rather than a settings row.
     */
    object MoreCulling : ValueGroup("MoreCulling") {
        private val store = ModConfigStore.toml("moreculling.toml")

        val signTextCulling by boolean("SignTextCulling", store.readBoolean("signTextCulling") ?: true)
            .onChanged { write("signTextCulling" to it) }

        val rainCulling by boolean("RainCulling", store.readBoolean("rainCulling") ?: true)
            .onChanged { write("rainCulling" to it) }

        val blockStateCulling by boolean("BlockStateCulling", store.readBoolean("useBlockStateCulling") ?: true)
            .onChanged { write("useBlockStateCulling" to it) }

        val paintingCulling by boolean("PaintingCulling", store.readBoolean("paintingCulling") ?: true)
            .onChanged { write("paintingCulling" to it) }

        val endGatewayCulling by boolean("EndGatewayCulling", store.readBoolean("endGatewayCulling") ?: false)
            .onChanged { write("endGatewayCulling" to it) }

        val itemFrameRenderer by boolean(
            "CustomItemFrameRenderer",
            store.readBoolean("useCustomItemFrameRenderer") ?: true
        ).onChanged { write("useCustomItemFrameRenderer" to it) }

        val itemFrameMapCulling by boolean("ItemFrameMapCulling", store.readBoolean("itemFrameMapCulling") ?: true)
            .onChanged { write("itemFrameMapCulling" to it) }

        /** Draws distant item frames at lower detail. */
        val itemFrameLOD by boolean("ItemFrameLOD", store.readBoolean("useItemFrameLOD") ?: true)
            .onChanged { write("useItemFrameLOD" to it) }

        val itemFrameLODRange by int("ItemFrameLODRange", store.readInt("itemFrameLODRange") ?: 11, 1..64)
            .onChanged { write("itemFrameLODRange" to it) }

        val leavesCullingMode by enumChoice(
            "LeavesCullingMode",
            tomlEnum(MoreCullingLeaves.entries, store, "leavesCullingMode", MoreCullingLeaves.DEFAULT)
        ).onChanged { write("leavesCullingMode" to it.key) }

        /** How many layers into a leaf block are still drawn. */
        val leavesCullingAmount by int("LeavesCullingAmount", store.readInt("leavesCullingAmount") ?: 2, 1..8)
            .onChanged { write("leavesCullingAmount" to it) }

        val includeMangroveRoots by boolean(
            "IncludeMangroveRoots",
            store.readBoolean("includeMangroveRoots") ?: false
        ).onChanged { write("includeMangroveRoots" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "moreculling", pair)
    }

    /**
     * Ixeris. Keys verified against a real `ixeris.toml`.
     *
     * Moves GLFW window-event polling off the render thread. Its per-platform
     * switches are here because a player on a machine where it misbehaves needs
     * a way to turn it off without deleting the jar, and the two debug-logging
     * options are not, because upstream marks them Debug Only and they write a
     * stack trace per call.
     */
    object Ixeris : ValueGroup("Ixeris") {
        private val store = ModConfigStore.toml("ixeris.toml")

        val onWindows by boolean("EnabledOnWindows", store.readBoolean("enabledOnWindows") ?: true)
            .onChanged { write("enabledOnWindows" to it) }

        val onMacOS by boolean("EnabledOnMacOS", store.readBoolean("enabledOnMacOS") ?: false)
            .onChanged { write("enabledOnMacOS" to it) }

        val onLinux by boolean("EnabledOnLinux", store.readBoolean("enabledOnLinux") ?: true)
            .onChanged { write("enabledOnLinux" to it) }

        val onOther by boolean(
            "EnabledOnOtherPlatforms",
            store.readBoolean("enabledOnOtherPlatforms") ?: true
        ).onChanged { write("enabledOnOtherPlatforms" to it) }

        /** Upstream calls this experimental. Off unless you are chasing frames. */
        val aggressiveCaching by boolean("AggressiveCaching", store.readBoolean("aggressiveCaching") ?: false)
            .onChanged { write("aggressiveCaching" to it) }

        val flexibleThreading by boolean("FlexibleThreading", store.readBoolean("flexibleThreading") ?: true)
            .onChanged { write("flexibleThreading" to it) }

        /** Upstream's own note: "might reduce performance considerably". */
        val fullyBlockingMode by boolean("FullyBlockingMode", store.readBoolean("fullyBlockingMode") ?: false)
            .onChanged { write("fullyBlockingMode" to it) }

        /** Zero lets Ixeris decide, which is the right answer almost always. */
        val pollingThreadPriority by int(
            "PollingThreadPriority",
            store.readInt("eventPollingThreadPriority") ?: 0,
            0..10
        ).onChanged { write("eventPollingThreadPriority" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "ixeris", pair)
    }

    /**
     * BadOptimizations. Keys verified against a real `badoptimizations.txt`,
     * which is `key: value` rather than TOML or properties.
     *
     * Upstream's own file says every one of these needs a restart, which is
     * what this whole module already tells you.
     */
    object BadOptimizations : ValueGroup("BadOptimizations") {
        private val store = ModConfigStore.colonSeparated("badoptimizations.txt")

        val lightmapCaching by boolean(
            "LightmapCaching",
            store.readBoolean("enable_lightmap_caching") ?: true
        ).onChanged { write("enable_lightmap_caching" to it) }

        val skyColorCaching by boolean(
            "SkyColorCaching",
            store.readBoolean("enable_sky_color_caching") ?: true
        ).onChanged { write("enable_sky_color_caching" to it) }

        val skyAngleCaching by boolean(
            "SkyAngleCaching",
            store.readBoolean("enable_sky_angle_caching_in_worldrenderer") ?: true
        ).onChanged { write("enable_sky_angle_caching_in_worldrenderer" to it) }

        val entityRendererCaching by boolean(
            "EntityRendererCaching",
            store.readBoolean("enable_entity_renderer_caching") ?: true
        ).onChanged { write("enable_entity_renderer_caching" to it) }

        val blockEntityRendererCaching by boolean(
            "BlockEntityRendererCaching",
            store.readBoolean("enable_block_entity_renderer_caching") ?: true
        ).onChanged { write("enable_block_entity_renderer_caching" to it) }

        val entityFlagCaching by boolean(
            "EntityFlagCaching",
            store.readBoolean("enable_entity_flag_caching") ?: true
        ).onChanged { write("enable_entity_flag_caching" to it) }

        val particleManager by boolean(
            "ParticleManagerOptimization",
            store.readBoolean("enable_particle_manager_optimization") ?: true
        ).onChanged { write("enable_particle_manager_optimization" to it) }

        val toastOptimizations by boolean(
            "ToastOptimizations",
            store.readBoolean("enable_toast_optimizations") ?: true
        ).onChanged { write("enable_toast_optimizations" to it) }

        val redundantFov by boolean(
            "RemoveRedundantFovCalculations",
            store.readBoolean("enable_remove_redundant_fov_calculations") ?: true
        ).onChanged { write("enable_remove_redundant_fov_calculations" to it) }

        val debugRendererDisable by boolean(
            "DisableUnneededDebugRenderer",
            store.readBoolean("enable_debug_renderer_disable_if_not_needed") ?: true
        ).onChanged { write("enable_debug_renderer_disable_if_not_needed" to it) }

        /**
         * How much in-game time must pass before the lightmap is rebuilt.
         * Upstream's own note: below 2 disables the optimisation entirely.
         */
        val lightmapInterval by int(
            "LightmapUpdateTicks",
            store.readInt("lightmap_time_change_needed_for_update") ?: 40,
            0..200
        ).onChanged { write("lightmap_time_change_needed_for_update" to it) }

        val skyColorInterval by int(
            "SkyColorUpdateTicks",
            store.readInt("skycolor_time_change_needed_for_update") ?: 40,
            0..200
        ).onChanged { write("skycolor_time_change_needed_for_update" to it) }

        private fun write(pair: Pair<String, Any>) = applyTo(store, "badoptimizations", pair)
    }

    /**
     * Shield Statuses. Paths verified against a real `shieldstatus.json`, and
     * the colour fields against `ColorTypeAdapter` in the WalksyLib jar.
     *
     * This one was skipped before as "not inspected". The reason it needed
     * inspecting is that its config is not a tree of keys at all: WalksyLib
     * writes an array of named categories holding named groups holding named
     * options, so [NamedRecordConfigStore] addresses it as
     * `Category/Group/Option` instead of a dotted path.
     *
     * **Mod Enabled is the real on/off switch for this mod** - the one thing a
     * bundled jar normally cannot offer, because a jar cannot be unloaded at
     * runtime. Shield Statuses happens to carry its own enable flag, so this
     * group can turn it off properly rather than only reconfiguring it.
     *
     * The two texture overrides are not here. They are resource-pack
     * identifiers with a file picker attached, and a free-text field for a
     * texture path is a worse control than the screen it replaces.
     */
    object ShieldStatuses : ValueGroup("ShieldStatuses") {

        /** The mod's own master flag, surfaced under the standard name. */
        val enabled by boolean(
            "Enabled",
            shieldStore.readBoolean("General/Global Options/Mod Enabled") ?: true
        ).onChanged { shieldWrite("General/Global Options/Mod Enabled" to it) }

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
    }

    internal fun applyTo(store: ModConfigStore, modId: String, vararg pairs: Pair<String, Any>) {
        if (!ModConfigStore.isModLoaded(modId)) {
            chat("§7$modId is not installed, so that setting has nothing to change.")
            return
        }

        // write() returns false when the mod has never written its config and the
        // bridge supplied no seed, in which case nothing reached disk. Saying
        // "saved" there is the failure this whole class of bug is made of.
        if (!store.write(pairs.toMap())) {
            logger.warn("Skipped ${pairs.size} value(s) for $modId: it has no config file yet")
            chat("§7$modId has not written its config yet, so that setting did not save. " +
                "Open its own screen once, or change it again after the next launch.")
            return
        }

        logger.info("Wrote ${pairs.size} value(s) to the $modId config")
        chat("§7Saved to $modId. It applies the next time the game starts.")
    }
}

/**
 * A choice whose ClickGUI label and the mod's own config value differ.
 *
 * Jade and Sodium Extra both store enum constants verbatim - `HOLD_KEY`,
 * `BOTTOM_RIGHT` - which are accurate and unreadable. [tag] is what the player
 * sees; [key] is what is written to the mod's config.
 */
interface ConfigKeyed {
    val key: String
}

/**
 * Iris' colour space, read out of `net.irisshaders.iris.gl.image.ColorSpace` in
 * the jar rather than from a config sample - a config only ever shows the one
 * value currently selected.
 */
enum class IrisColorSpace(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    SRGB("sRGB", "SRGB"),
    DCI_P3("DCI-P3", "DCI_P3"),
    DISPLAY_P3("Display-P3", "DISPLAY_P3"),
    REC2020("Rec. 2020", "REC2020"),
    ADOBE_RGB("Adobe RGB", "ADOBE_RGB")
}

/** `IWailaConfig.DisplayMode`. */
enum class JadeDisplayMode(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    /** Press the key to turn the readout on and off. */
    TOGGLE("Toggle", "TOGGLE"),

    /** The readout is only shown while the key is held. */
    HOLD("Hold", "HOLD_KEY"),

    /** Always on, but cut down until you hold the details key. */
    LITE("Lite", "LITE")
}

/** `IWailaConfig.FluidMode` - whether a fluid counts as a block to look at. */
enum class JadeFluidMode(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    NONE("None", "NONE"),
    ANY("Any", "ANY"),

    /** Only when there is no solid block behind it. */
    FALLBACK("Fallback", "FALLBACK")
}

/** `IWailaConfig.PerspectiveMode` - where the trace starts from. */
enum class JadePerspective(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    CAMERA("Camera", "CAMERA"),
    EYE("Eye", "EYE")
}

/** `IWailaConfig.IconMode` - where the block or entity icon sits in the box. */
enum class JadeIconMode(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    TOP("Top", "TOP"),
    CENTERED("Centered", "CENTERED"),
    INLINE("Inline", "INLINE"),
    HIDE("Hide", "HIDE")
}

/** `IWailaConfig.TTSMode`. */
enum class JadeTtsMode(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    TOGGLE("Toggle", "TOGGLE"),
    PRESS("Press", "PRESS")
}

/** `IWailaConfig.BossBarOverlapMode` - what gives way when both want the same space. */
enum class JadeBossBar(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    NOTHING("Nothing", "NO_OPERATION"),
    HIDE_BOSS_BAR("HideBossBar", "HIDE_BOSS_BAR"),
    HIDE_TOOLTIP("HideTooltip", "HIDE_TOOLTIP"),
    PUSH_DOWN("PushDown", "PUSH_DOWN")
}

/** `ModNameProvider.Mode`. */
enum class JadeModName(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    ON("On", "ON"),
    OFF("Off", "OFF"),

    /** Shown, but in a smaller type than the object name. */
    SMALLER("Smaller", "SMALLER")
}

/** `RegistryNameProvider.Mode`. */
enum class JadeRegistryName(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    ON("On", "ON"),
    OFF("Off", "OFF"),

    /** Follow the vanilla advanced-tooltips setting (F3+H). */
    ADVANCED_TOOLTIPS("AdvancedTooltips", "ADVANCED_TOOLTIPS")
}

/** `PetArmorProvider.Mode`. */
enum class JadePetArmor(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    OFF("Off", "OFF"),
    SHOW_ALL("ShowAll", "SHOW_ALL"),

    /** Only armour that can actually take damage, which is the useful half. */
    SHOW_DAMAGEABLE("ShowDamageable", "SHOW_DAMAGEABLE")
}

/** `SodiumExtraGameOptions$OverlayCorner`, read from the jar. */
enum class SodiumExtraCorner(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    TOP_LEFT("TopLeft", "TOP_LEFT"),
    TOP_RIGHT("TopRight", "TOP_RIGHT"),
    BOTTOM_LEFT("BottomLeft", "BOTTOM_LEFT"),
    BOTTOM_RIGHT("BottomRight", "BOTTOM_RIGHT")
}

/** `SodiumExtraGameOptions$TextContrast`, read from the jar. */
enum class SodiumExtraContrast(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    NONE("None", "NONE"),
    BACKGROUND("Background", "BACKGROUND"),
    SHADOW("Shadow", "SHADOW")
}

/**
 * Reads a stored enum from a line-based config, matching on the constant the
 * mod writes rather than the ClickGUI label. An unknown value falls back
 * rather than throwing, the same as [jadeEnum].
 */
private fun <T> tomlEnum(entries: List<T>, store: ModConfigStore, key: String, fallback: T): T
    where T : Enum<T>, T : ConfigKeyed =
    store.readString(key)?.let { raw -> entries.firstOrNull { it.key == raw } } ?: fallback

/** `LeavesCullingMode` in the MoreCulling jar. */
enum class MoreCullingLeaves(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    DEFAULT("Default", "DEFAULT"),
    FAST("Fast", "FAST"),
    STATE("State", "STATE"),
    CHECK("Check", "CHECK"),
    GAP("Gap", "GAP"),
    DEPTH("Depth", "DEPTH"),
    RANDOM("Random", "RANDOM"),
    VERTICAL("Vertical", "VERTICAL")
}

/** Reads a stored enum from a JSON store, matching the constant the mod writes. */
private fun <T> sodiumEnum(entries: List<T>, store: ModConfigStore, key: String, fallback: T): T
    where T : Enum<T>, T : ConfigKeyed =
    store.readString(key)?.let { raw -> entries.firstOrNull { it.key == raw } } ?: fallback

/** `com.mojang.blaze3d.textures.FilterMode`, read from the deobfuscated 26.2 jar. */
enum class SodiumFilterMode(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    NEAREST("Nearest", "NEAREST"),
    LINEAR("Linear", "LINEAR")
}

/** `DeferMode` in the Sodium jar. */
enum class SodiumDeferMode(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    ALWAYS("Always", "ALWAYS"),
    ONE_FRAME("OneFrame", "ONE_FRAME"),
    ZERO_FRAMES("ZeroFrames", "ZERO_FRAMES")
}

/** `QuadSplittingMode` in the Sodium jar. */
enum class SodiumQuadSplitting(override val tag: String, override val key: String) : Tagged, ConfigKeyed {
    OFF("Off", "OFF"),
    SAFE("Safe", "SAFE"),
    UNLIMITED("Unlimited", "UNLIMITED")
}

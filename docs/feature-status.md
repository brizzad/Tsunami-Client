# Feature status

Every item from the approved feature list, and where it actually stands.

Written because "we decided that already" is worth nothing if the decision only
exists in a conversation. Anything marked deferred here is a decision, not an
oversight, and carries the reason it was made.

Status meanings:

- **done** — built and checked in a running client, not merely compiled
- **present** — already existed in the fork; verified rather than rebuilt
- **deferred** — deliberately not built, with the reason given
- **built** — merged and compiling, with every injection point verified against
  the deobfuscated jar, but not yet seen in a running client
- **blocked** — cannot be built at all right now, with the blocker given

---

## PvP and combat — 19/19

| Item | Status | Notes |
| --- | --- | --- |
| Keystrokes | present | HUD component |
| CPS counter | done | `{session.cps.left}`; 0 at rest, 1–5 clicking |
| Combo counter | done | `{session.combo}`; 0 → 2 on a target |
| Armor status | done | `ArmorHud`, merged from uku's Armor HUD (MIT); theme component still there too |
| Potion status | present | Effects HUD, with duration and amplifier |
| Reach display | done | measured to the hitbox, not the entity origin |
| Hitboxes | done | `Hitboxes`, ported from Combat Hitboxes `1.0.11` (Apache-2.0) |
| Hit color | present | `HitFX` |
| Damage tint | done | edges 21.11 / 21.17, centre 0.000 |
| Crosshair | present | `Crosshair` |
| FOV changer | present | `NoFOV` |
| Toggle sneak/sprint | present | `Sneak`, `Sprint` |
| Macros / keybinds | present | `Macros` + keybinds HUD |
| MLG cobweb helper | done | `MlgHelper`; marks the landing, places nothing |
| Freelook | present | `FreeLook` |
| Speedometer | done | walking mean 4.06 b/s against vanilla's 4.317 |
| Shield status | done | bundled: Walksy's Shield Statuses `4.1.8+26.2` |
| Potion timers | done | `PotionTimers`, merged from Status Effect Bars `1.0.12` (LGPL-3.0) |
| Better Hitreg | done | `BetterHitreg`, source merged from jasspir `1.0.7+26.2` (Apache-2.0) |
| ~~Auto-totem~~ | excluded | automates a reaction that decides fights |

**Shield status is the upstream mod, not ours.** A first attempt drew a bar
above the hotbar, which is not what the feature means: Shield Statuses tints
the shield itself, orange while disabled and fading back as the cooldown runs
down, so the state is where your eyes already are. That mod is MIT, mature and
has millions of installs, so the version worth shipping was always the real
one. The home-made module was deleted rather than left beside it.

**Three modules were written and then deleted for existing mods.** Shield
Statuses, AppleSkin and Jade all do their job better than what was built here,
and Shield Statuses was named in the request before a line was written. The
habit that caused it is worth naming: reaching for "build it" when the question
was "does this already exist". If a row above says "bundled", the answer was
that it existed.

**Four more mods were assessed for merging; two went in.** The test each
time was whether the mod actually carries its own logic.

* **Status Effect Bars** merged cleanly. It targets 26.2, uses Mojang
  mappings like this fork, and its whole feature is 11 files. It became
  `PotionTimers`, and it adds something the Effects HUD did not have: a
  depletion bar on the icon rather than a number beside it.
* **uku's Armor HUD** merged, as `ArmorHud`. The part worth taking was the
  layout maths - the widget has to dodge the offhand slot and the attack
  indicator, both of which move for a left-handed player. Its bobbing
  warning sprite and break sound need bundled assets and were left out; the
  warning is a tint instead.
* **Shield Statuses could not be merged.** Its rendering is here, but the
  state it renders - `isCoolingDown`, disabled, rising - lives in WalksyLib,
  a separate library it depends on. Merging would mean reimplementing that
  state manager, which is exactly the home-made shield readout deleted
  earlier this project. It stays bundled, where it already works.
* **No minimap was merged.** See the note above: this fork already ships a
  complete one. Xaero's is All Rights Reserved with no published source, so
  it can be neither merged nor mirrored. The one GPL-compatible 26.2
  alternative, Immersive Minimaps, is a small overlay on the vanilla locator
  bar with no waypoint system of its own - swapping it in would replace a
  full minimap and a working `Waypoints` module with less than both.

**Two of that audit's deletions were then reversed.** Hitboxes and Better Hitreg
came back as modules, because "does a mod already do this" is only half the
test. The other half is whether the thing is an engine or a toggle. Sodium,
Jade and AppleSkin are engines: large, self-contained, nothing the client needs
to reach into. A hitbox colour and a hit-feedback switch are toggles, and a
toggle shipped as a jar sits outside the ClickGUI, outside profile export and
outside the keybind system - three things every other feature here has.
jasspir's mod is still the specification for what BetterHitreg does, and its
wording is quoted in the source: appearance only, actual hits unmodified.

**Crystal optimisers: one of four, off by default, and the reasoning is the
point.** Nathan asked for "any crystal optimizer". None of them is what the name
suggests - **not one is a rendering or FPS optimisation.** Every mod in the
category cuts the delay on placing and breaking end crystals. The four available
for 26.2 Fabric:

| Mod | What it does | Licence | Verdict |
| --- | --- | --- | --- |
| Marlow's | removes a broken crystal locally instead of waiting for the server | MIT | **bundled, off by default** |
| Client Side Crystals | renders your own placement instantly, "to look like zero ping" | ARR | not bundled |
| Kind's | handles place *and* break client-side so actions feel instant | ARR | not bundled |
| FastCrystal | **removes all interact and attack cooldowns**, duplicates attack packets | ARR | **excluded** |

FastCrystal and Kind's are the excluded category outright - removing an attack
cooldown is automating a reaction that decides a fight, which `CLAUDE.md` lists
as permanently out of scope. They are not bundled at any setting.

Marlow's was chosen and it is still a judgement call rather than an obvious one,
so here is the whole basis. It is the only MIT option. It has 4.4M downloads. And
uniquely in the category it ships a **server opt-out protocol** - `OptOutPacket`,
`ChallengePacket`, `ChallengeResponsePacket`, `OptOutCache` in the jar - so a
partnered server can tell the client to disable it and the client complies. That
is the same shape as `ServerIntegration` and it is the strongest fair-play
signal available here.

It is **off by default** because it is latency compensation on a fight-deciding
action rather than a readout of something the game already told you. Shipping it
switched off puts the choice in front of the player instead of making it for
them, the same call as Xaero's radar.

**It has no config, so it has no ClickGUI bridge.** No config class exists in the
jar - checked, not assumed. Its only switch is the launcher's mod list, which
removes the jar rather than quieting it. That is the documented answer for a mod
with no off flag of its own.

## Performance — 10/12

| Item | Status | Notes |
| --- | --- | --- |
| FPS optimisation | done | Sodium |
| Entity rendering | done | EntityCulling |
| Occlusion culling | done | Sodium + EntityCulling |
| Lazy chunk loading | done | C2ME, off by default |
| Smooth lighting | done | Sodium |
| Fullbright / gamma | present | 29.42 → 49.48 mean luminance |
| RAM display | done | `{session.memory.percent}` |
| Sodium profile | done | default |
| Lithium, FerriteCore, ImmediatelyFast, EntityCulling, C2ME | done | versions pinned to real 26.2 Fabric builds |
| **Vulkan rendering** | done | vanilla's own backend, via `BundledMods` → `Vulkan`; see below |
| **ModernFix** | **blocked** | no 26.2 Fabric build; newest Fabric is 26.1.2, re-checked 2026-09-01 |
| Shader support | done | bundled: Iris `1.11.2+26.2-fabric` (LGPL-3.0), on by default and inert until a pack is chosen |
| ~~Starlight~~, ~~OptiFine~~ | excluded | both conflict with Sodium |

ModernFix is absent from Modrinth for 26.2 Fabric, re-checked on 2026-08-28 and
still absent. That is not a scoping decision, just a missing artifact.

**Vulkan stopped being a mod problem, which is why its row changed** (2026-09-01).
The blocked entry was for *VulkanMod*, a third-party renderer replacement, and
that still has no 26.2 build. It does not need one: **26.2 ships a Vulkan backend
in vanilla.** `com.mojang.blaze3d.vulkan.VulkanBackend` sits beside `GlBackend`
and `net.minecraft.client.PreferredGraphicsApi` picks between them. This fork was
already written for it: `MixinVulkanRenderPass` injects into the Vulkan path.

The switch is `BundledMods` → `Vulkan` → `Enabled`. It sets vanilla's
`preferredGraphicsBackend` and saves `options.txt`; the game reads that once at
startup, so it applies on the next launch. That is all it does.

**It was run, and the run overturned the design.** On an NVIDIA GTX 1660 Ti the
client starts on Vulkan 1.4.341 and logs `Using graphics backend Vulkan`, then
the full healthy-start sequence - `Launching Tsunami v0.40.1`,
`Reloaded theme 'Tsunami'`, `Initialized Browser API`,
`Tsunami has been successfully initialized` - with no exception anywhere in the
log.

The first implementation also had the launcher strip Sodium, Sodium Extra and
ImmediatelyFast on the way in, on the reasoning that a mod which replaces the
OpenGL renderer cannot survive a Vulkan one. **That was wrong, and the evidence
is direct:**

* Sodium `0.9.0+mc26.2` ships `DrawBackend` with `OPENGL`, `VK_MULTIDRAW` and
  `VK_INDIRECT`, a `chooseBackend()` that picks at runtime, and a
  `VKDrawContext` built on `org.lwjgl.vulkan.VkCommandBuffer`. Read out of the
  jar, not inferred. Sodium has a Vulkan renderer.
* ImmediatelyFast logged `Initializing ImmediatelyFast 1.16.0+26.2 ... with
  Vulkan 1.4.341`. It names the API it is running on.
* Sodium Extra only ever needed Sodium, which works.

So the filtering was removed and no mod is disabled. The lesson is the one this
document keeps recording: "these two things are incompatible" was a plausible
inference from how the mods used to work, and one `runClient` plus one `javap`
disproved it.

**The real cost is not a mod.** MCEF logs `GPU acceleration only supports the
OpenGL backend. Current backend: Vulkan`. The ClickGUI and themed HUD are a
Chromium browser, so under Vulkan they composite on the CPU. They still work -
the browser initialises and serves the theme - but that is the argument against
making Vulkan a default.

**Terrain was then checked in a world, and it renders.** The client's own
`POST /api/v1/client/worlds/join` loads a save without touching the UI - which is
the way round the title-screen problem, since Tsunami replaces the title screen
with its own browser one and that swallows vanilla's `--quickPlaySingleplayer`.
With a world open on each backend and the window captured both times, the Vulkan
frame is indistinguishable from the OpenGL frame at the same position. Frame rate
is comparable as well: 250-280 either way on a GTX 1660 Ti. No render or Sodium
exception appears in the log.

**One false alarm is worth recording, because the mistake is easy to repeat.**
The first Vulkan capture looked badly corrupted - a flat red plane over the
ground, blue bands, beams through the sky - and that was read as broken terrain.
It was not. It is what this client looks like with seventy modules on:
`LightLevels` paints ground a mob can spawn on, `ChunkBorders` draws the vertical
beams, `Waypoints` draws its marker. The OpenGL baseline showed exactly the same
picture. **Do not judge a render change from a screenshot without a same-scene
baseline on the other path** - a client this dense in overlays looks alarming
when it is working perfectly.

**The one real difference is the browser, not the world.** MCEF logs
`GPU acceleration only supports the OpenGL backend. Current backend: Vulkan`, and
the window title says `Accelerated Paint is ON` on OpenGL and does not on Vulkan.
The ClickGUI and themed HUD composite on the CPU under Vulkan. They work - both
captures show the HUD drawn correctly - but that is the reason not to make Vulkan
the default.

**Behaviour worth knowing: the ClickGUI value wins at startup.** Loading the
config fires the setting's `onChanged`, so the stored toggle is written back to
`options.txt` every launch. A backend chosen in vanilla's video settings survives
only until the next start. Observed rather than assumed - a session launched on
OpenGL with the toggle stored as on rewrote the option to `vulkan` while running.


**Four approved features were added on 2026-09-01, and one could not be.**

* **Shaders** ship as Iris. The old note said Iris was deferred because it wanted
  a newer Sodium than the bundle pinned. That was half wrong twice over. The
  Sodium pin was held at 0.9.0 on the belief that 0.9.1 was an alpha, and it is
  not - it is a release published 2026-07-08. And Iris never constrained the
  decision at all: both 1.11.1 and 1.11.2 declare `sodium: ["0.9.x"]` in their
  own jars, so either runs on either. The version ids Modrinth lists as
  dependencies are advisory, not what Fabric enforces. Sodium is now 0.9.1 and
  Iris 1.11.2.
* **Item physics** is bundled with CreativeCore. It cannot be merged -
  LGPL-2.1-*only* has no upgrade path into GPL-3 - and that costs a second jar,
  which is a deliberate call rather than an oversight. Worth knowing while
  testing: `FlatItems` also changes how dropped items draw, so judge one at a
  time.
* **The glint colorizer** is bundled rather than merged, even though CC0 permits
  merging. The mod is not the small tweak the licence implies: 2,059 lines
  across 34 files, eleven mixins plus a Sodium-specific one, its own GLSL
  outline shaders and its own accesswidener. It also settles the old question of
  what there is to hook in 26.2, where the glint class family is gone - it hooks
  `RenderType`/`RenderSetup`, `EquipmentLayerRenderer`, `ItemRenderState` and
  `ModelPart` instead.
* **Xaero's Minimap** is bundled, off by default. The licence check came first
  and settled the shape: All Rights Reserved with no published source, so there
  is no derivative-works grant and nothing to derive from, and the approved
  "port with minimal changes" is not available. Bundling stands on the footing
  3D Skin Layers already established - the user's own launcher fetches from the
  author's distribution, so nothing is redistributed here. **If Tsunami ever
  mirrors these artifacts, both entries have to be revisited first.** It is off
  by default because this fork already ships a complete minimap and enabling
  both draws two.
  * **Its radar ships off, and that is a scope decision.** `display_radar` draws
    players and mobs on the minimap whether or not you can see them, which is an
    entity locator through terrain. The setting is exposed rather than removed so
    the choice is visible and the player's own, but it is off and should stay so.
* **Spotify still cannot be done.** Craftify has no 26.2 build - its newest is
  1.21.11 - and it is All Rights Reserved. Either alone would block it.

## HUD and visual — 21/27

| Item | Status | Notes |
| --- | --- | --- |
| Waypoints | done | beam + distance list, JSON on disk, per dimension |
| Coordinates | done | `{blockPosition.x}` |
| Direction HUD | done | `{session.direction.cardinal}` |
| Scoreboard / tab list | present | HUD component, `BetterTab` |
| Boss bar | present | hide via `AntiBlind` → `BOSS_BARS` |
| Chat customisation | present | `BetterChat` |
| Titles / nametags | present | `BetterTitle`, `Nametags` |
| Player health | done | bundled: Player Health Indicators `1.1.2` (MIT); replaced the `Nametags` Health text part |
| Particle toggle | present | `Particles` |
| Chunk borders | done | a switch for vanilla's own, kept in step with F3+G; see below |
| Block outline | present | `BlockOutline` |
| Smooth zoom | present | `Zoom` |
| Item counter | done | `{session.held.count}` / `.total`, checked against 42 cobblestone |
| Item tracker | present | `InventoryTracker` |
| WAILA | done | bundled: Jade `26.2.11+fabric` |
| Shiny pots | done | potion slots 6.159, empty slots 0.000 |
| Weather / time changer | present | `CustomAmbience`, visual only |
| TNT countdown | present | `TNTTimer` |
| Height / fall danger | done | covered by coords plus `MlgHelper` |
| Uptime | done | `{session.uptime}` |
| Stopwatch | done | 0 → 3 → 6, then held at 6 when stopped |
| Durability warning | done | combo 4 → 0.00, sword durability frozen |
| Fire overlay reduction | present | `AntiBlind` → `FireOpacity` |
| Mining particle suppression | done | `AntiBlind` → `BlockHitParticles`, added 2026-09-02 |
| AppleSkin food HUD | done | bundled: AppleSkin `3.0.10+mc26.2` |
| Minimap | present | **not** ported from Xaero's; see below |
| Motion blur | done | bundled: Natural Motion Blur `1.4.4` (LGPL-3.0), off by default |
| Item physics | done | bundled: ItemPhysic `1.8.15` + CreativeCore `2.14.16`; bundle-only, LGPL-2.1-only |
| 3D skins | done | bundled: 3D Skin Layers `1.11.2`; see the licence note below |
| Glint colorizer | done | bundled: Enchantment Glint Outline `3.3` (CC0); see the merge-vs-bundle note below |
| 2D items | built | `FlatItems`, merged from beamingblue's Flat Items `1.1.1+26.2` (MIT) |
| **Resource pack organiser** | **built** | the pack browser, 2026-09-08; a view inside the ClickGUI, see below |
| ~~Real-world clock~~ | excluded | as specified |

**The resource pack browser is a fourth view inside the ClickGUI**, reached from
`Resource Packs` in its sidebar, next to the HUD Editor and Settings. It was
deferred on the grounds of being "a Svelte UI project in its own right" - which
was true when the ClickGUI was a field of draggable per-category panels. It is a
single window with a titlebar, a sidebar and a detail pane now, and the browser
is that same shell with a different middle, so the cost was the middle.

What it does beyond listing: it merges the catalogue with `resourcepacks/`, so a
pack knows whether you have it and which version; it turns a pack **on** as well
as installing it, through Minecraft's own `PackRepository` and `options.txt`, so
you never have to open the vanilla screen; it shows Minecraft's own
`PackCompatibility` verdict, which is the only thing that will tell you a pack
declares a `pack_format` this version will not load; and it lists files in
`resourcepacks/` the catalogue no longer accounts for, which are otherwise
invisible here and unexplained there.

It stays useful when the service is down - the catalogue half fails with a
reason and a retry, the installed half is read from disk and still works.

**There is no submit and no upload anywhere in it**, and there must not be until
Phase 3 comes off hold. A GUI is exactly where one gets added to make a demo look
finished.

**ChunkBorders became a switch for vanilla's own, 2026-09-10.** It used to draw
its own lines from the player's coordinates, with colour, width, span and grid
settings. Vanilla's version is better - it marks the section grid and the cell
borders and follows the real world height - so the module now toggles
`DebugScreenEntries.CHUNK_BORDERS` and draws nothing itself. The settings went
with the drawing.

The interesting half is that the same setting now has two switches, and they
cannot disagree. `ChunkBorderSync` is a plain always-running `EventListener` -
not a handler on the module, which would only fire while the module was already
on, and so could never notice F3+G switching borders *on*. Entering a world
pushes the module's state onto vanilla, because a module travels in a profile and
vanilla's `debug-profile.json` does not; after that vanilla wins, which is what
keeps the ClickGUI switch showing what is actually on screen.

**"On" means any status but `NEVER`, not `isCurrentlyEnabled`.** F3+G sets
`IN_OVERLAY` while the debug overlay is up and `ALWAYS_ON` while it is not, so
reading "is it drawing right now" would switch the module off every time the
player closed F3.

Driven in a running client on 2026-09-10, both directions and the awkward cases:
module on/off moved vanilla's own `debug-profile.json` to `alwaysOn`/`never`;
F3+G moved the module; F3+G with the overlay open produced `inOverlay` and
closing F3 did **not** flap the module off; a deliberate startup divergence
(module off, vanilla `inOverlay`) resolved to the module on world entry; and a
toggle made at the title screen stuck rather than reverting - which it did not
before the `inGame` gate was added, found by testing rather than by reading.
Frame diff 6.66 against a same-scene baseline, with the borders visible in the
"on" capture and absent in the "off" one.

**The minimap is not a port of Xaero's, and should not become one.** The fork
already ships a complete minimap — `MinimapHudComponent` with its own chunk
renderer, heightmap manager and texture atlas — registered as a native HUD
component and covered by the GPL we are already bound by. Xaero's Minimap is
proprietary, distributed as a compiled mod, with no redistribution or
derivative-works grant. Porting it would be unnecessary and unsafe. This is a
closed decision, not a pending question.

**Two of those five were wrong, and bundling fixed them.** Motion blur was
recorded as needing a post-processing pipeline the client does not have. It
does not need one: vanilla already has a post-effect chain, and Natural Motion
Blur uses it. 3D skins was deferred by association rather than on its own
merits. Both are now bundled and neither needed a line of render code here.

**That group was re-checked on 2026-08-28, and two thirds of it had gone
stale.** "No 26.2 build exists" was true when written and is a claim with a
shelf life; Modrinth moved and the doc did not. Re-check before trusting any
remaining blocker here.

**2D items is built.** `flat-items` `1.1.1+26.2` is MIT and its entire feature is two
mixins and a settings interface, so the source was merged as `FlatItems` rather
than bundled - upstream configures itself through Mod Menu, which this client
deliberately does not ship. The feared "entity and item renderer surgery" turned
out to be one `@Redirect` on the single `PoseStack.mulPose` call inside
`ItemEntityRenderer.submit`, plus an accessor for the baked quads. Both
injection points were verified against the deobfuscated 26.2 jar: `submit`
carries exactly one `mulPose` invocation, so the redirect is unambiguous.

**Item physics is now a licence problem rather than an availability one.**
ItemPhysic `1.8.15` builds for 26.2, so it can be bundled - but it cannot be
merged: it is LGPL-2.1-**only**, and without the "or later" clause there is no
upgrade path into a GPL-3.0 work. It also requires CreativeCore, so bundling it
costs two jars rather than one. That is a deliberate call to make, not a
blocker, which is why the row moved from blocked to deferred.

Glint colorizer was recorded as a near miss on ZEEG, which is still true -
ZEEG still declares Mod Menu as a *required* dependency, re-checked, and
bundling Mod Menu means a second settings UI. But ZEEG was never the only 26.2
option, which is what the old note got wrong. `enchantment-glint-outline` `3.3`
is **CC0-1.0** with 936k downloads, and Mod Menu is *optional* to it. It now
ships, bundled rather than merged despite CC0 permitting either - the reasoning
is in the render notes above, and it comes down to 2,059 lines across 34 files
with its own GLSL shaders and accesswidener, which is not the small tweak the
licence implies.

**That also settled the objection recorded in the Feather audit below** - that
26.2 has no glint class left to inject into. It does not: the
`net.minecraft.client...glint` family really is gone. The mod hooks
`RenderType`/`RenderSetup`, `EquipmentLayerRenderer`, `ItemRenderState` and
`ModelPart` instead. "No obvious injection point" turned out to be a statement
about how hard anyone had looked, which is the failure this document keeps
recording.

**Five HUD elements became draggable (2026-09-02).** ArmorHud, Cooldowns,
HorseStats, PackDisplay and PickupInfo were modules that positioned themselves
with an `Anchor` enum and two offset spinners. They are now
`NativeHudComponent`s, so the HUD editor moves them by dragging like the minimap
and the theme's own 21 elements.

The editor itself needed no work - it was complete, and had been moving those 21
all along. What was missing is that nothing else was registered with it:
`HudComponentManager.nativeComponents` held the minimap and nothing more, and a
`ClientModule` is not a component, so the editor could not see one.

**The conversion had a cost, and it was paid rather than accepted.** A
`HudComponent` is a `ToggleableValueGroup`, not a module, so it had no keybind and
no `inapplicableOnProtocol`; converting would have taken a key away from five
things and silently dropped Cooldowns' "item cooldowns do not exist below 1.9"
gate. Both now exist on `HudComponent`, dispatched through a shared
`utils/input/Bindable` that `ModuleManager` matches key events against - so every
HUD component is bindable now, including the theme's and the minimap's.

**ArmorHud keeps its own anchors, and `Free` is now the default (2026-09-07).**
Its `HOTBAR` anchor is recomputed every frame against the hotbar, the offhand slot
and the attack indicator, which a stored x/y cannot express - so the four uku
anchors stayed and a fifth, `Free`, defers to the dragged position.

`Free` shipped as the *non*-default at first, on the reasoning that nobody's HUD
should move. That was the wrong trade and Nathan called it: with `HOTBAR` selected
the editor moves the drag handle and the widget stays beside the hotbar, because
`ArmorHudRenderer` only reads `editorBounds` when the anchor is `FREE`. A
component that visibly ignores a drag is worse than one that starts somewhere
slightly different, and ArmorHud was the only draggable component with that
behaviour.

**The out-of-box position therefore moved, and it could not be avoided.** There is
no static alignment that reproduces `HOTBAR` across GUI scales: `HOTBAR` computes
in GUI-scaled units every frame, while `Alignment` stores raw pixels and divides
by `guiScale`, so an offset matching at scale 2 is wrong at 3. The default
alignment is the component's existing one - centred, 60px up from the bottom,
which clears the status bars - rather than an approximation of the hotbar spot
that would only hold at one scale. Anyone who wants the old behaviour picks
`Hotbar`, which is still the only anchor that tracks the hotbar rather than
sitting at a remembered spot. A stored `Anchor` is untouched, so only fresh
configs see the new default.

**Verified in a running client.** `GET /client/components/native` lists all six
with non-zero sizes; the five are gone from `/client/modules` (69 registered, was
74); ArmorHud's settings carry both `Bind` and `Alignment`;
`POST /client/components/{id}/alignment` - the call a drag makes - moved it to
`Left+123 / Top+45` and it drew there, in the upper left rather than beside the
hotbar. `./gradlew clean build` is green with `:test` and `:detekt`.

**A bundled mod cannot be dragged, and Jade is the one people ask about.** The
editor moves `HudComponent`s and nothing else; Jade draws its own tooltip from
inside its own jar, so there is no handle here to drag. Making it draggable would
mean reimplementing its renderer as a native component, which is a project rather
than a fix, and the same applies to every other bundled mod.

What Jade does have is position in the ClickGUI: `Jade -> Overlay ->
PositionX`/`PositionY` and `AnchorX`/`AnchorY` as 0-1 sliders, plus `Scale`.
Driven on 2026-09-07, `overlay.overlayPosX` moved 1 -> 0.25 -> 1 in Jade's own
config each time. So Jade is positionable by slider, not by drag - say that
plainly rather than letting "move the HUD" imply the editor covers it.

Two were deliberately left as modules. **PotionTimers** draws onto the vanilla
effect icons and **HitDirection** is an arc centred on the crosshair; neither is
free-floating, so neither has a position to drag.

**Player health moved from a nametag part to the real mod (2026-09-02).**
`NametagTextFormatter` had a `HEALTH` part printing `18 HP` in green/yellow/red.
It was removed at Nathan's direction and replaced by **Player Health Indicators**
`1.1.2` (MIT), which draws vanilla heart sprites on the player instead of text
above them.

The fork matters here. The original `playerhealthindicators` by Gaider10 stops at
1.21, so a fork is unavoidable; there are two, and only one is acceptable:

* `player-health-indicators-unofficial` - **bundled.** MIT, no dependencies
  beyond Fabric API, a faithful continuation.
* `player-health-indicators-invisible-support` - **rejected**, despite being the
  more popular of the two at 258k downloads. Its entire reason for existing is to
  show hearts for players under invisibility. That reveals a player you were not
  meant to see, which is the entity-locator line.

**It cannot see through terrain, and that was read out of the jar rather than
assumed.** The renderer submits with `RenderTypes.entityCutout`, which is
depth-tested, so a wall occludes the hearts exactly as it occludes the player.
The old nametag part needed `Nametags -> RequireLineOfSight` to get the same
property, because nametags draw in screen space after the world.

Three settings bridged, keys and defaults from `javap` on `Config` and the file
name from its constant pool: `Enabled` (`renderingEnabled`), `HeartStacking`,
`HeartOffset`.

**`AntiBlind` gained `BlockHitParticles` (2026-09-02), and the gap it fills is
worth naming.** `BlockBreakParticles` already suppressed the burst a block makes
when it is destroyed, and it works - but it hooks
`ClientLevel.addDestroyBlockEffect`, which only fires once the block is *gone*.
The crumble particles that come off a block **while you are still mining it** are
a separate effect entirely, and nothing was suppressing them. They are also the
worse of the two for visibility: breaking a block is momentary, whereas holding
the button on anything slow pours particles out of the face you are looking at
for the whole duration, over the thing you are trying to see.

The 26.2 target had moved, which is why this was not a one-line copy of the
existing hook. The old `ParticleEngine.crack` does not exist any more - the
crack/destroy pair migrated onto `ClientLevel` - and the method is now
`addBreakingBlockEffect(BlockPos, Direction)`, called from
`Minecraft.continueAttack`. Both were read out of the deobfuscated 26.2 jar with
`javap` rather than carried over from an older mapping.

On by default, so it changes nothing until someone unticks it, and it sits in the
same `DoRender` set as every other AntiBlind switch.

## Social — 7/9

| Item | Status | Notes |
| --- | --- | --- |
| Friends list | done | local friends **and** Tsunami friends with requests, DMs, images and pack sharing (2026-09-09) |
| Skin manager | present | `SkinChanger` |
| Cosmetics | present | `Wings`, `Hats`, rendered locally — no infrastructure to depend on |
| Server address / player count / ping | done | `{session.server.*}`, `{session.ping}` |
| Nick hider | present | `NameProtect` |
| Voice chat | done | Simple Voice Chat `fabric-2.6.22+26.2`, off by default |
| Replay | done | Replay Mod `26.2-2.6.27`, off by default |
| **Name history** | **blocked** | Mojang removed the endpoint |
| Cross-server chat | **built** | friends-only DMs in `tsunami-service`; the service is not deployed yet |
| **Screenshot uploader** | **deferred** | needs an image host |
| **Spotify** | **blocked** | Craftify is All Rights Reserved and stops at 1.21.11; re-checked 2026-09-01, both still fatal |
| ~~IP protection~~, ~~launcher minigames~~ | excluded | as specified |

**Name history was tested, not assumed.**
`api.mojang.com/user/profiles/<uuid>/names` returns **404 NOT_FOUND**; the
session server still returns the current name only. The remaining route is
third-party aggregators, which means sending player UUIDs to someone else —
the exact category this fork spent a session removing. Not built.

## Bundled mods: toggles, config and the HUD editor

Audited 2026-09-08 against a **running client** over its interop API, not by
reading source. What it found and what was changed:

**Every bundled mod that reaches the screen has a working off switch in the
ClickGUI.** `verify-bridge-keys.mjs` resolves **263 keys, 0 missing, 0
unverified**, and **16/16 bridge mod ids match an installed jar**. Two switches
were driven end to end: AppleSkin's `Enabled` wrote all five of its display
flags false in `appleskin.json5`, and Xaero's wrote `display_minimap = false`.

**The off switches are now all called `Enabled`.** They were not: the audit found
`ModEnabled` (Shield Statuses), `EnableShaders` (Iris), `DisplayMinimap` (Xaero's)
and — worst — `VanillaRendering` (ItemPhysic), which was **inverted**: ticking it
turned ItemPhysic *off*, so a player hunting for an off switch would tick it and
get the opposite of what the label said. All four are `Enabled` now, and
ItemPhysic inverts on both read and write so the switch means what it says.

**Sodium Extra gained a synthesised master**, deliberately narrow. It governs the
two readouts the mod actually draws — the FPS line and the coordinates line — and
not its particle, weather or fog options, because a master over those would be an
off switch that costs frames, which is the opposite of the rule's intent.

**ViaFabricPlus is bridged** (12 boolean keys across `general`, `visual` and
`bedrock`). Its `debug` and `authentication` sections are deliberately absent:
debug is developer flags, and authentication configures session verification,
which is the Simple Voice Chat argument. Its enum-valued keys ("auto",
"disabled", "kick", …) stay out until the constants are read from the jar. It
still has **no off switch**, which is the mod — the toggle is the launcher's
Recommended-mods list, and that is the recorded exception.

### No bundled mod is moveable with the HUD editor, and none can be

The editor offers exactly **27 components — 6 native plus 21 web — and every one
is Tsunami's own** (confirmed live from `/client/components/{theme}/catalog`). A
bundled jar draws itself outside the `HudComponent` system, so Jade's tooltip,
Xaero's minimap and Sodium Extra's FPS readout can never be dragged there. They
are positioned through their own bridged settings instead — `ItemPhysic`'s
`TooltipOffsetX/Y`, `SodiumExtra`'s `Corner`, Xaero's own alignment.

Making one draggable would mean reimplementing its rendering as a
`HudComponent`, which is what Tsunami's own `Minimap` already is.

**Two minimaps exist, and the built-in one is the default on purpose.**
`MinimapHudComponent` is Tsunami's own — draggable in the HUD editor, with its
own chunk renderer, heightmap and texture atlas, and **wired to `ModuleWaypoints`**,
so waypoints and deathpoints are the client's own feature and not something
Xaero's has to supply. Xaero's Minimap is bundled but `enabled: false` in
`profiles.rs`: the jar is not installed unless the player asks for it, precisely
because enabling both draws two minimaps at once.

So there is no duplicate by default, and nothing is lost by leaving Xaero's off.
An earlier revision of this section said the built-in minimap had no waypoints
and that Xaero's carried them — that was wrong, and it was wrong in the direction
that would have argued for shipping a second minimap nobody needs.

## Mod tools — 4/4

| Item | Status | Notes |
| --- | --- | --- |
| Profile import / export | done | `.profile` + ClickGUI → Profiles, one JSON file each; rebuilt 2026-09-08 |
| One-click Fabric mod install | present | launcher: install, list and delete custom mods |
| Anti-forced-resource-pack | done | `NoServerResourcePack`, two modes |
| **In-launcher mod browser** | **built** | Modrinth, 2026-09-08; CurseForge deliberately not, see below |
| Community marketplace (hosting our own) | **deferred** | needs a backend |

**"Browse mods" and "marketplace" are two different features, and conflating them
cost this row its accuracy for a while.** The deferral above is about Tsunami
*hosting* a catalogue - uploads, moderation, blob storage, all the things
`backend-assessment.md` says need a real service. Browsing **Modrinth** hosts
nothing, stores nothing and accepts no upload: it is a read-only client of
someone else's public API, needs no key and no backend, and it is built. Anyone
reading "marketplace: blocked" and concluding that in-launcher mod installation
is blocked is reading the wrong row.

**The browser is in the launcher, not the client** - "Additional mods" in the
version panel, next to the file picker that was already there. It installs into
`custom_mods/{branch}-{mcVersion}`, so an installed mod arrives in the existing
list with its own toggle and its own Remove and nothing had to be built twice.
Results are filtered to the loader and game version the current build actually
uses, the download is verified against the digest Modrinth publishes, and a jar
declaring a mod id another jar already declares is refused rather than left on
disk - two jars with one id is a launch Fabric fails without saying why.

**CurseForge is absent on purpose, and the reason is not technical.** Its API
needs a key granted by application review, and an author can switch off
third-party distribution entirely - for those projects the API returns no
download URL at all, so any launcher's support is partial by construction
(Prism's maintainers say the same). A key would also have to live in a public
GPLv3 repository. The provider seam in `app::mod_browser` exists so that adding
it later is one new arm rather than a rewrite. Nathan's call, 2026-09-08.

## Profiles — a setup in one file

Built 2026-09-08. A profile saves **the whole module tree**: which modules are
on, every setting inside them, every keybind, and the HUD layout — because
`ModuleHud` holds `Themes > Tsunami > Components`, so each element's alignment
and offsets are settings on a module like anything else. That tree is exactly
what `Tsunami/modules.json` already holds, so a profile is that file with a
header on top and nothing was re-implemented to make one:
`ConfigSystem.serializeValueGroup` and `deserializeValueGroup` are the same two
calls the client uses to save and load itself.

Three surfaces, one implementation (`features/profiles/ProfileManager`):

| Surface | What it is |
| --- | --- |
| **ClickGUI → Profiles** | the sidebar entry beside HUD Editor, Resource Packs and Settings |
| `.profile list/save/load/delete/folder` | the command surface, autocompleted from the folder |
| `Tsunami/profiles/*.json` | the files themselves — one per profile |

**Sharing is the file, and that is the whole design.** There is no import step,
no account and no service: dropping a file into `profiles/` installs it and
deleting the file uninstalls it, so a profile survives Discord unchanged. "Open
folder" is in the GUI header and `.profile folder` in chat, because putting the
player in front of that folder is the one thing a page inside the game cannot do
for itself.

**Client settings deliberately do not travel.** Command prefix, language,
browser settings and target selection live in `Settings` (`GlobalManager`), a
different root config, and they stay yours — a YouTuber's PvP profile changing
your chat prefix would be a bug. Accounts, friends and waypoints are separate
roots too, and none of them describes a setup.

**A profile from another version loads partially, on purpose.**
`deserializeValueGroup` skips values it does not recognise and logs the ones
that fail rather than aborting, so a profile saved before a module existed loads
everything else and leaves that module at its default. Refusing the whole file
over one unknown key would make every profile expire the day the client updates.
The header records the client version so the GUI can say where a file came from.

**Loading does three things past deserializing, and skipping any one shows the
player something other than what is running:** `AutoConfig.withLoading` suppresses
the per-module toast (without it a load buries the screen in ~69 of them) and
syncs the ClickGUI on the way out; `HudComponentManager.updateComponents()` tells
the HUD its elements moved; and the tree is written back to `modules.json`
immediately, so a crash before the next clean shutdown does not discard the load.

### What was actually driven, 2026-09-08

In a running client, over its interop API and then through the real UI in a
browser:

* **Round trip.** Three modules off (72 → 69 enabled), load, and all three back
  on by name. Nested settings too: Zoom 42 / DurationFactor 7 saved, changed to
  11 / 1, and restored exactly by the load.
* **A HUD element's position travels.** ArmorHud moved to offset 77/33, saved,
  moved to 5/5, and the load put it back at 77/33 — the check that the HUD
  really is part of a profile rather than a claim about the config tree.
* **It reaches into the bundled mods.** Shield Statuses off → save → on → load,
  and `run/config/shieldstatus.json`'s "Mod Enabled" tracked every step. So a
  profile drives the `LiveModConfig` reflective writes as well: loading one
  changes a bundled mod **without a restart**, and `debug.log` recorded zero
  `LiveModConfig: could not` entries across the run.
* **Bad input.** Path traversal (`../evil`, `a/b`), illegal characters, empty,
  over-long and all-dot names each refused with their own sentence, and nothing
  written outside `profiles/`.
* **Bad files.** A corrupt JSON file and a headers-only file both *listed* with
  their reason rather than hidden, both refused on load with distinct messages,
  and neither left the client half-loaded.
* **The UI itself.** Clicking Load on the PvP card took the client from 75 to 69
  enabled modules and moved the Active badge; Delete and Save-over each ask once
  and clear when you reach for a different button.

Two bugs were found this way and fixed. `error !== null` in the theme was true
for every good profile, because Gson omits a null member rather than writing
`null` — every card rendered with the "broken" border. And the active-profile
pointer only reached disk at a clean shutdown, so a crash would have left the
settings loaded and the label naming a different profile.

### It replaced a second implementation rather than joining it

`.config export | import | profiles` already existed, already wrote
`Tsunami/profiles/` and already called itself profiles — which is why this row
read **done** while there was no way in that was not a chat command, no delete,
and no notion of which profile you were on. Those three subcommands are gone.

`ProfileManager` still reads every file they wrote: `modulesTreeOf` accepts a
Tsunami profile, an auto config (`"name": "autoconfig"`) and a bare module tree
(`modules.json` itself), so nobody's saved setup was invalidated.

**The profile's own name is stored under `profile`, not `name`.** `name` is the
type discriminator in the auto-config format this also reads, where it has to be
`"autoconfig"` or `"modules"` — a profile called "modules" would otherwise read
back as a bare module tree, and any other name as a corrupt one.

## Menus — six fixes, 2026-09-08

Reported by Nathan after playing, all found and driven in a running client.

### The Create World screen had the previous menu hanging over it

`create_world` is in neither the theme's `screens` nor its `overlays`, so
`ScreenManager` takes the `closeScreen()` path. That fired an event asking the
page to navigate somewhere blank and **did not hide the browser** — so until that
round trip through the websocket and the Svelte router landed, the browser
texture still held the singleplayer menu and was still being drawn over
Minecraft's own dialog. Whether you saw it depended on whether the navigation
beat the next frame, which is why it looked intermittent.

`closeScreen()` now sets `mainBrowser.visible = false` first, which is immediate
and local. `openScreen()` sets it back — **before** its "already open" early
return, or re-opening a screen leaves a menu that never draws.

Screenshots of both screens confirm it: singleplayer draws the full custom menu,
create_world draws clean vanilla with nothing over it.

### The multiplayer bar advertised a cheat client

"Auto Config" and the client spoofer are gone from the option bar, and
`SpooferClient` is gone from the client — it answered
`lunarclient:v2.21.33-2612` or `CB` as the client brand, which contradicts
`ServerIntegration`, the feature whose whole job is answering a partnered server
honestly about what client this is.

`SpooferFingerprint` stays (per-UUID resource-pack cache, an anti-tracking
measure, on by default, no UI). **`SpooferBungeeCord` also stays and probably
should not** — see `known-issues.md`.

### The Tsunami menu had two entries

Click GUI and Back. It now carries **Social**, **Resource Packs** and
**Accounts** as well — every place the client owns. The pack browser in
particular could previously only be found from inside the ClickGUI's sidebar.

### Every avatar in the client was a dead link

`AVATAR_BASE_URL` was `https://avatar.tsunami.invalid/avatar`. Pointing it at a
`.invalid` host was how the CCBlueX data leak was cut on 2026-09-01, with a note
saying local rendering "should follow" — it never did, so the account circle had
been resolving nothing ever since. It was drawn with an `<object>`, which is why
the symptom was "sometimes nothing, sometimes a mess": an `<object>` whose
resource fails renders whatever the browser decides.

Now `/api/v1/client/resource/skin` answers from Minecraft's own `SkinManager` and
a new `PlayerHead.svelte` crops the head out with CSS, the way `TargetHud`
already did. Three separate bugs had to be fixed to make that endpoint work:

* it read `world.players()`, which throws when there is no level — **every**
  request from a menu was a 500
* `mc.textureManager.getTexture` *uploads* a texture that is not resident, which
  is a GL call; from a Ktor worker it died with "Uploading texture". In game it
  had always been a cache hit, which is why this never showed before
* `SkinManager.get` reads the texture property already on the `GameProfile` — it
  does not go and find one. Without `fetchProfile`/`fetchByName` first, every
  avatar silently resolved to a default skin

Verified: `?name=Notch` returns a real RGBA skin whose face region is a face,
`?name=zzqqxxnotreal99` returns a bundled default, and the account circle draws a
correct round head.

### The splash logo was a small mark on a big empty canvas

`logo_banner.png` was 1920x721 with the wave occupying 551x419 — **6.8% of the
pixels were opaque**. `MixinLoadingOverlay` scales the whole texture to a
fraction of the screen, so the transparent margin came straight off the size of
the mark, and it was sampled from a heavily downscaled mip. Cropped to the
artwork, with `ClientLogoTexture.WIDTH/HEIGHT` updated to match: the mark renders
**1.72x larger** for the same window, from a texture that is all mark.

The launcher's icon hit this exact trap; the launcher's CLAUDE.md has that story.

### The animated background was off by default

`shaderEnabled` defaulted to false, so the still mountain image was what everyone
saw and the animation was one click away in a corner. It defaults to true now,
and **the key was renamed `Shader` -> `AnimatedBackground`**, which is the part
that makes it reach anybody: a default only applies to a value that is not
already saved, and every existing `theme.json` had `"Shader": false`.

Verified on a config that had the old value: it loaded, the old key was ignored,
and the file came back with `"AnimatedBackground": true`. The log confirms
`Compiled shader background for theme Tsunami` with no fallback.

## The social system — built 2026-09-09

Phases 4-6 of `docs/backend-service-scope.md`: friend requests, direct messages,
image attachments and pack sharing. The service half is
`tsunami-service/src/main/kotlin/net/tsunami/service/social/`; the client half is
`SocialApi`, `SocialLive` and the **Social** screen.

### Two kinds of friend, and they are not merged

| | Local friends | Tsunami friends |
| --- | --- | --- |
| Where | `Tsunami/friends.json` | the service |
| Needs an account | no | yes, both ends |
| Works offline | yes | no |
| Effect | the client will not target them | you can message them |
| Added by | typing a name | a request the other person accepts |

Merging them would be wrong both ways round: a local friend may never have heard
of Tsunami, and a Tsunami friend you have not marked locally should stay
targetable if that is what you want. The screen shows both and labels them.

### The schema's one real idea

**A relationship is one row, keyed on the ordered pair** — `low_uuid` is always
the smaller UUID. "A and B" therefore cannot exist twice, which makes crossed
requests impossible by construction: if A asks B while B is asking A, the second
insert hits the primary key and the handler treats it as the accept it obviously
is. Every social query is then an equality rather than
`(a=? AND b=?) OR (a=? AND b=?)` repeated in fifteen places, which is how the
two directions eventually disagree.

**Declining deletes the row.** A stored decline either has to be shown to the
requester — worse than silence — or has to silently stop them asking again, which
is a block wearing a different name. Deleting means a declined request looks
exactly like one that was never answered, and `block` exists for the other case.

### Three rules enforced in the service, not the client

* **DMs are friends-only**, checked at send. A token is not enough to message a
  stranger.
* **A shared pack is `slug` + `version`, resolved at read time.** Never a URL and
  never a blob — a pack withdrawn this morning stops being installable from a
  message sent yesterday, which is the only way a takedown means anything. The
  chat bubble says "no longer available" and offers nothing.
* **An attachment has no public URL.** Fetching one requires being party to a
  conversation it was sent in, and a miss answers 404 rather than 403 so an id
  cannot be probed for existence.

### Images

Typed by their own magic bytes, never by the request: an HTML file called
`cat.png` is refused at upload rather than served back later with a content type
that would make a browser run it. PNG, JPEG and GIF only — every extra decoder is
extra surface in whatever renders these. 8 MB and 8192px caps, and the blob key
is the SHA-256, so one picture sent to five people is stored once.

The client proxies both directions. The page posts raw bytes to the interop
server and reads images back from `/api/v1/client/social/image/{id}`, so it never
holds a service token — the same rule the pack browser follows.

### Live delivery is a courtesy, never a guarantee

Every message is a row before anything is pushed, so a client whose socket never
connected, dropped, or was killed by a proxy reads the same conversation over
REST. `SocialLive` therefore does not retry hard and reports nothing to the
player: a failure there costs a notification, not a message.

The socket does not carry commands — it only ever flows server to client, which
keeps every authorisation decision in the REST handlers. It increments a revision
counter; the page polls that counter (one integer, no service call) and does a
full read only when it moves. One request per real event instead of one per
interval.

**The plugin is optional.** Declaring a `webSocket` route without
`install(WebSockets)` throws while `routing {}` is being built and Ktor then
answers **404 for every route in the application** — including `/health`. So the
route registers only when the host installed the plugin.

### What was verified, and what was not

**Verified: 24 new service tests against a real PostgreSQL**, 38 in the suite,
all green. They cover the request flow in both directions, only-the-target-can-
accept, crossed requests, unfriend affecting both sides, block surviving an
unfriend and only being liftable by the blocker, friends-only sending, a pending
request not being enough, empty and over-long messages, unread counts, history
surviving an unfriend, image upload and cross-account fetch refusal, a
non-image rejected whatever it claims to be, an oversized image, attaching
somebody else's upload, pack sharing, and a withdrawn pack becoming
uninstallable from an old message.

**Verified in a running client:** the interop layer signed out, the local-friend
half end to end, and the screen itself — tabs, the per-tab add field, the
disabled state while signed out, and the sign-in prompt.

**Not verified: the signed-in client-to-service path.** `runClient` uses an
offline dev account, and an offline account cannot get a service account — it has
no credential Mojang will vouch for, which is a decision rather than a gap. The
sign-in attempt fails correctly with "Mojang refused the join (403)". This is the
same limitation already recorded for step 2 of the handshake, and closing it
needs a premium login. `scripts/verify-social-wire.mjs` covers the highest-risk
part of that gap by proving the client's DTOs still match the service's view
classes field for field — Gson binds by name, so a rename there is silent.

**Not built: moderation.** No reporting, no retention limit, no scanning, no
admin visibility into message content. §7.1 and §7.2 of the scoping doc are still
open and hosting user images is exactly what they are about — see
`tsunami-service/README.md`.

## Trust — 1/1

`ServerIntegration` answers a partnered server asking what client this is. A
hook, not a detector: it reports this client and nothing else, never inspects
other players and never reports anybody. Off by default; truthful when on,
because a hook that lies is worse than none.

## Niche — 0/7, all dispositioned

| Item | Status | Notes |
| --- | --- | --- |
| Quickplay | present | `Macros` already binds a key to `/play …`; a second mechanism would be duplication |
| WorldEdit CUI | done | bundled: `worldedit-cui` `26.2+02` (EPL-2.0), off by default |
| **Hypixel stat overlay** | **deferred** | needs a user API key |
| **Network level display** | **blocked** | same API and key, and no LevelHead-style mod builds for 26.2 |
| **Game-specific timers** | **deferred** | same, plus per-gamemode parsing |
| **Auto-friend / GG / tip** | **deferred** | needs server-specific end-of-game detection |
| **MumbleLink / TeamSpeak** | **deferred** | `mumble-link-fabric` `0.13.2` (LGPL-3.0) does build for 26.2; the JNI work is upstream's, not ours |

The four Hypixel-shaped items are deferred as one piece of work rather than
four: they share an API client, key storage and rate limiting, and building
them separately would mean three redundant copies of each.

---

## Audited against Lunar Client

Lunar ships roughly seventy mods. Every one was checked against what this
fork already has, because the point of the exercise was to find gaps, not to
reimplement things twice.

**Almost all of it is already here.** Armor status, potion effects, keystrokes,
CPS, combo, reach, hitboxes, hit colour, hurt cam, crosshair, FOV, freelook,
toggle sneak and sprint, coordinates, direction, scoreboard, tab, titles,
nametags, chat, waypoints, zoom, block outline, chunk borders, shiny pots,
TNT countdown, stopwatch, day counter, item counter and tracker, memory, ping,
server address, nick hider, particles, weather and time, WAILA, 3D skins,
motion blur, WorldEdit CUI and Replay are all covered by a module, a HUD
component or a bundled mod.

**One real gap, and it was worth filling: `Cooldowns`.** Lunar treats this as a
headline mod and updated it in 2026; nothing on Modrinth provides it for
Fabric 26.2. It was written here rather than merged for that reason, and it
was cheap because the fork already carried `MixinItemCooldowns`, which exposes
the start, end and current tick of any cooldown. Verified in game: a goat horn
reads `Goat Horn 4.8s` with a bar draining behind it.

Deliberately not taken from Lunar:

| Lunar mod | Why not |
| --- | --- |
| Clock | Excluded in the brief - a real-world clock was cut as useless |
| Scrollable Tooltips | Only 26.2 mod is Skyblock-specific under a custom licence; building it means hooking tooltip render and scroll for very little |
| Menu Blur | `inventory-blur` is CC-BY-NC-4.0. NC cannot be merged into GPL, and taking an NC dependency is a bad fit for a project that may take donations |
| ~~Item Physics, 2D Items, Glint Colorizer~~ | **All three shipped since** — ItemPhysic `1.8.15` bundled with CreativeCore, `FlatItems` merged from flat-items `1.1.1+26.2`, Enchantment Glint Outline `3.3` bundled. The row said no 26.2 Fabric build existed, which was true when written and had gone stale; the render section above has each one |
| Screenshot Uploader | Needs an image host - backend gap below |
| Hypixel Bedwars/Mods/Quickplay, UHC Overlay, Team View, PvP Info | Server-specific, and the Hypixel set needs a user API key |
| Mumble Link | JNI shared memory, no 26.2 mod |
| Pack Organizer | A Svelte UI project in its own right |
| ~~Pack Display~~ | **Built since**, as `PackDisplay`. Naming the applied packs is a four-line read of `PackRepository`; only the organiser is a UI project |
| Knockback Trainer | A practice tool, in scope but a feature batch of its own - flagged rather than started |
| Fog Customizer | Already `CustomAmbience` - `FogValueGroup` sets colour, environmental and render-distance bands, sky and cloud ends |
| Better Sounds | Reverb needs OpenAL EFX, which is a project rather than a module |
| ~~Color Saturation~~ | **Built since.** Recorded here as "shader work for cosmetic gain", which was wrong twice over: the fork already had a post-effect pipeline from MotionBlur, and colour grading is the single most-requested setting these clients ship. It is now `ColorSaturation` |
| Momentum, Snaplook, Auto Text Hot Key, Playtime, FPS | Already covered by the speedometer, `QuickPerspectiveSwap`, `Macros`, `{session.uptime}` and `{session.fps}` |

## Audited against Feather Client

Feather publishes its own mod list in its server API documentation
(<https://docs.feathermc.com/server-api/mods/>) — 93 mod ids with display names
and descriptions. That is the whole surface, from the vendor, rather than a
review site's summary, so it was checked line by line rather than sampled.

**Roughly two thirds were already here.** Animations, armour status, auto
perspective, auto text, block overlay, boss bar, brightness, combo, coordinates,
CPS, crosshair, custom chat, damage indicator, direction, FOV changer, FPS,
hitbox, inventory, item counter, keystrokes, mousestrokes, motion blur,
nametags, nick hider, perspective, ping, playtime, potion effects, reach
display, saturation, scoreboard, server address, snaplook, speed meter,
stopwatch, subtitles, tablist, time changer, title tweaker, TNT timer, toggle
sprint, totem, viewmodel, voice, waypoints, weather changer and zoom all map
onto an existing module, HUD component or bundled mod.

### Built from this audit — thirteen modules

| Feather mod | Built as | Notes |
| --- | --- | --- |
| `colorSaturation` | `ColorSaturation` | Post-process grade over the world frame: saturation, vibrance, contrast, brightness, gamma and white balance, plus six presets. Runs on the same `PostChain` machinery MotionBlur brought in |
| `lootBeams` | `LootBeams` | Rarity-coloured beam over dropped items, with a rarity floor and distance fade |
| `itemdespawn` | `ItemDespawn` | Outline that warms toward red and then flashes as the despawn clock runs out |
| `lightleveloverlay` | `LightLevels` | Marks ground a hostile mob can spawn on, with a hard marker budget so range cannot stall the render thread |
| `horses` | `HorseStats` | Speed in b/s and jump in blocks, read from the horse's own attributes |
| `packdisplay` | `PackDisplay` | Names the applied resource packs, built-ins hidden by default |
| `hitindicator` | `HitDirection` | Arc pointing at the source of damage already taken, for a second or two |
| `itemInfo1` | `PickupInfo` | Running tally of what entered or left the inventory, losses included |
| `toastcontrol` | `ToastControl` | Per-kind toast filter, cancelled at the queue so a hidden toast takes no slot |
| `reconnect` | `AutoReconnect` | Bounded retries with optional back-off; refuses to retry a disconnect that reads as a ban or kick |
| `culllogs` | `LogCleanup` | Deletes rotated `.log.gz` archives past an age. Dry run by default, never touches `latest.log` |
| `dropprevention` | `DropProtect` | Refuses the drop key on enchanted, rare, renamed or damageable items, and says so |
| `deathInfo` | `DeathInfo` | Death coordinates in chat plus an optional waypoint, written through the existing `WaypointManager` |

Two readouts were added to `SessionStats` rather than as modules, because that
is where `{session.fps}`, `{session.ping}` and `{session.memory.percent}`
already live:

* **`{session.tps}`** (Feather's `tps`) — measured, not asked for. A vanilla
  server sends a time update every 20 ticks, so the median gap between them is
  the tick rate. The ticking-state packet was rejected as a source: it reports
  the rate the server was *configured* with, which stays at 20 while a server
  lags. A server that suppresses time updates leaves this at 0 rather than at a
  fabricated number.
* **`{session.cpu}`** (part of Feather's `systemresources`, which Tsunami only
  covered for memory) — this process' CPU share, read reflectively so a JVM
  without `com.sun.management` reports -1 instead of failing.

### Already covered, so not rebuilt

| Feather mod | Where it already is |
| --- | --- |
| `customfog` | `CustomAmbience` → `FogValueGroup`: colour override, environmental and render-distance bands, sky and cloud ends. Clear water is `AntiBlind` → `LIQUIDS_FOG` |
| `shulkertooltips` | Vanilla. `ItemContainerContents` implements `TooltipProvider` and prints the contents itself; only Feather's graphical grid is extra, and a bespoke `ClientTooltipComponent` is not worth it for a layout change |
| `subtitles` | Already replaced by the theme HUD through `ClosedCaptionsEvent`; `MixinSubtitleOverlay` wraps the vanilla path in four places |
| `blockIndicator` | Jade, bundled |
| `armorBar`, `hearts` | `ArmorHud`. The compact single-row health rewrite would mean cancelling `Gui.extractPlayerHealth`, which `HudComponentTweak.DISABLE_STATUS_BAR` already claims |
| `autohidehud` | `AntiBlind`'s `DoRender` set plus the HUD component tweaks |
| `teamtracker`, `mobOverlay` | Out of scope — both are entity locators through terrain, which is the wallhack line |
| `jumpreset`, `totem` (auto) | Out of scope — automating or coaching a reaction that decides a fight |
| `time` | Excluded in the brief; a real-world clock was cut as useless |

### Checked and left alone, with the reason

| Feather mod | Why not |
| --- | --- |
| ~~`glint`~~ | **Built since**, as bundled Enchantment Glint Outline `3.3` (CC0). This row used to say there was no glint class in 26.2 to inject into, which was half right and wholly misleading: the `net.minecraft.client...glint` family really is gone, and the mod hooks `RenderType`/`RenderSetup`, `EquipmentLayerRenderer`, `ItemRenderState` and `ModelPart` instead. "No obvious injection point" was a statement about how hard I had looked |
| `uiScaling` | Feather ships this with "USE WITH CAUTION" in its own description. `Window.calculateScale` is injectable, but a GUI scale that goes wrong is unrecoverable without editing options.txt by hand |
| `backups` | `LevelStorageAccess.makeWorldBackup` runs from the world-selection screen with the world closed. Calling it mid-session needs a forced save first or the archive is a torn one, and a backup you cannot trust is worse than none. Worth doing properly, as its own piece of work |
| `soundfilters` | Reverb is OpenAL EFX. Same answer as Lunar's Better Sounds |
| `screenshot` | Vanilla already prints a clickable "saved as" line. Clipboard image copy would mean AWT, which does not coexist with LWJGL on macOS |
| `customf3`, `customadvancementsscreen`, `darkmode`, `searchkeybind`, `elytras`, `playerModel`, `camera` | Screen-chrome polish. In scope and cheap individually, but none of them is a gap anybody has named |
| `hypixel`, `uhcoverlay`, `tiertagger` | Server-specific, and two of the three need a user API key — the same batch already deferred in the niche section |
| `itemPhysic`, `packOrganizer` | Unchanged from the render section above — ItemPhysic is bundled; the pack organiser is still deferred as a Svelte UI project in its own right |

## Everything is configurable in the ClickGUI

The strategy doc has one hard rule: every mod, merged or bundled, is configured
through Tsunami's ClickGUI rather than its own screen. That was true of the
merged modules and only a third true of the bundled ones, so it was audited
end to end.

**Merged modules were already right.** Each is a `ClientModule`, so each has a
toggle and a keybind for free, and the settings were already complete:
BetterHitreg 9, Hitboxes ~20, ArmorHud 15, PotionTimers 8, ColorSaturation 8,
FlatItems 4, MotionBlur 3. What BetterHitreg leaves out - the metronome, the
combat analytics - is scope, recorded in its `package-info.java`, not an
oversight.

**Bundled mods were the gap: five of twenty-four had any ClickGUI presence.**
Now fifteen do, 243 settings in all.

| Mod | Settings | Note |
| --- | ---: | --- |
| Jade | 83 | already done |
| Sodium Extra | 45 | was unbridged - FPS readout, animations, particles, toasts |
| Sodium | 14 | was 5; the other nine are real options from its own page |
| MoreCulling | 12 | TOML, needed `LineConfigStore` |
| BadOptimizations | 12 | `key: value` text |
| ShieldStatuses | 12 | array-of-named-records, needed `NamedRecordConfigStore` |
| ItemPhysic | 10 | nested JSON; `vanillaRendering` is a real off switch |
| AppleSkin | 9 | JSON5; was skipped on a false claim about NeoForge TOML |
| XaerosMinimap | 9 | `key = value`, needed `equalsSeparated`; radar ships off |
| Ixeris | 8 | TOML |
| GlintOutline | 8 | flat JSON; colour is `[r, g, b]`, needed `readArray` |
| Iris | 7 | `.properties`; `enableShaders` is a real off switch |
| SkinLayers | 6 | already done - and silently broken until 2026-09-01, see below |
| ImmediatelyFast | 4 | already done |
| EntityCulling | 4 | already done |

**Two bridges were writing nothing, and the failure mode is worth naming.**
`applyTo` gates every write on `isModLoaded(modId)`, which takes the **Fabric**
mod id from `fabric.mod.json` - not the Modrinth slug the launcher installs by.
Where the two differ, the key still resolves, the ClickGUI stores the value and
shows it back, `verify-bridge-keys.mjs` still passes, and the write is dropped
with a chat line. Nothing says the setting did nothing.

`3dskinlayers` should have been `skinlayers3d` - the slug and the id are
reversed - so all six SkinLayers settings had never written anything since the
bridge was built. `enchantment-glint-outline` should have been
`enchant-outline`, caught the same way before it shipped.

`verify-bridge-keys.mjs` now checks every bridge id against the fabric mod id of
an installed jar, and distinguishes "not installed here" from "no jar declares
this, but one nearby does" - the second is the bug and fails the run.

**Not bridged, with the reason:**

- **Lithium, FerriteCore** - nothing a player should see. Their properties
  files are mixin kill-switches for debugging, empty by default.
- **Cloth Config, WalksyLib, CreativeCore** - libraries, not features. They are
  in the bundle because MoreCulling, Shield Statuses and ItemPhysic will not
  load without them.
- **C2ME** - off by default, an optimisation, and nothing on screen to switch.
- **WorldEdit CUI** - loaded in the dev catalogue on 2026-09-02 and it writes no
  config at all. `javap` on `CUIConfiguration` shows `debugMode`,
  `promiscuous`, `clearAllOnKey` and a list of colours - **no enable flag
  exists**, so there is nothing to bridge. It also draws nothing unless you are
  on a WorldEdit server with a selection made. The toggle is the launcher's mod
  list.
- **ViaFabricPlus** - has no on/off either. Its `settings.json` holds
  `selected-protocol-version`, and when that is the native version - the
  default - the mod is inert. The meaningful control is a protocol selector, not
  a switch, and that is the flagship version-switching feature rather than
  something to turn off.

**Two of these were bridged on 2026-09-02, and the way it was done is the point:**

- **Simple Voice Chat** - the old note called this a deliberate hold, and the
  reasoning still stands for the *fine* settings: half-bridging a microphone and
  a push-to-talk key is how someone transmits while believing they are muted.
  But the mod has a single flag, `disabled`, whose own comment reads "both sound
  and microphone off". That is the opposite of the hazard - one unambiguous
  master - so `VoiceChat -> Enabled` bridges it and nothing else. Everything
  finer stays in the mod's own screen, where the state on display is the state
  that is live.
- **Replay Mod** - had never written a config, so it was added to the dev
  catalogue and launched once, which is how a key gets read rather than guessed.
  It has no single enable flag; `Enabled` is synthesised over
  `recording.recordSingleplayer`, `recordServer` and `autoStartRecording`, so
  off means it records nothing - which is what off means for a recorder.

Its mod id is `voicechat`, not the Modrinth slug `simple-voice-chat`. That is
the third time that mismatch has come up here and the reason
`verify-bridge-keys.mjs` runs: 14/14 ids now match an installed jar.

**The limit that cannot be fixed here:** a jar cannot be unloaded at runtime, so
for a bundled mod the ClickGUI can only reconfigure, not remove - what it ships
at all is the launcher's per-build mod list.

Twelve can be switched off from the ClickGUI, which is as close to a toggle as a
bundled jar gets:

| Mod | The switch | What off means |
| --- | --- | --- |
| Shield Statuses | its own enable flag | stops tinting |
| Ixeris | per-platform enable flags | input handling returns to vanilla |
| Iris | `enableShaders` | rendering goes straight back to Sodium |
| ItemPhysic | `vanillaRendering` | dropped items render the vanilla way |
| Xaero's Minimap | `display_minimap` | draws nothing; the built-in minimap remains |
| Glint Outline | `enabled` | the vanilla glint comes back |
| Jade | `general.displayTooltip` | the overlay does not draw |
| 3D Skin Layers | every layer flag at once | layers fall back to flat vanilla |
| AppleSkin | every `show*` flag at once | food HUD and tooltips go back to vanilla |
| Simple Voice Chat | `disabled` | both sound and microphone off |
| Replay Mod | every recording flag at once | records nothing |
| Player Health Indicators | `renderingEnabled` | no hearts drawn |

**The last two were added on 2026-09-02, and the sentence that used to stand
here - "the rest reconfigure only, that is a property of the mods, not of the
bridge" - was wrong twice over.** Nathan reported both as un-toggleable and both
were, but not for the reason recorded:

* **Jade has a true master flag and it was already bridged.** `displayTooltip`
  false means the overlay does not draw at all. It was exposed as **"Tooltip"**,
  three levels down under `Jade -> General`, where nobody looking to turn Jade
  off would think to look. Same key, same write, moved to the top of the group
  and named `Enabled`. Nothing about the mod prevented this.
* **3D Skin Layers has no single flag, but it does have a complete set** - one
  per body part. `Enabled` is synthesised: off writes all seven layer keys
  false in one click and every layer falls back to the flat vanilla rendering
  the mod replaced. That is a real off switch, just spelled in seven booleans.

The lesson is the one this document keeps recording. "That is a property of the
mods" was an inference, and reading the mods' own config files off disk - which
is what the bridge audit was *for* - disproves it in both cases. Two more are
the same shape. **AppleSkin** was done for the same reason - it is not an
optimisation, it draws a saturation overlay, an exhaustion underlay and food
values on tooltips, and a mod you can see is a mod you can turn off.
**BadOptimizations** was deliberately left alone: it is pure optimisation with
nothing on screen, so there is nothing to switch off. That is Nathan's rule and
it is the right cut - **if a mod is not buying frames, it must be toggleable.**

Genuinely reconfigure-only, having checked rather than assumed: **Sodium**,
**Sodium Extra**, **ImmediatelyFast**, **EntityCulling** and **MoreCulling**.
These are pure optimisations with no off flag anywhere in their config. For
them the toggle is the launcher's own **Recommended mods** list
(`VersionSelect.svelte`), where every bundled mod except Sodium is
`required: false` and can be unticked so the jar is never installed. That is
the better answer for all of them anyway - it removes the jar rather than
quieting it.

**Verified in a running client, not compiled.** The ClickGUI cannot be clicked
by a script, but it is only a client of the interop server the game runs, so
every setting was pushed through the same `PUT /client/modules/settings` the
ClickGUI uses - and then, which is the part that matters, the mod's own config
file was read back off disk. A PUT that round-trips proves only that the client
stored the value, which is exactly what the two dead bridges did for months.

Re-run on 2026-09-01 across the whole bundle: **15/15 groups, 243 settings, every
group's own config file observed changing.** On the module side: 74 registered,
72 of 72 toggled off and back with the state read back each time, 74 of 74
settings trees readable, 1072 leaf settings, and no missing-description warnings.
ClickGui and HUD are not toggled - turning either off removes the interface being
tested through. `CLAUDE.md` has the recipe.

## The backend gap — half closed, 2026-09-01

There is a backend now. `https://brizzad.github.io/tsunami-api` serves the build
catalogue, launch manifests, mod lists and changelog as static JSON from GitHub
Pages, generated from the `tsunami-api` repo. The launcher reads it: driven on
2026-09-01 it logged `Fetched 1 build(s) from https://brizzad.github.io/tsunami-api`,
with `local_build.rs` kept as a fallback for when the host is unreachable.

**That unblocks two of the five and none of the other three**, and the split is
worth understanding rather than re-checking each time:

| Item | Now |
| --- | --- |
| Update path, auto-config (`BACKEND_CONFIGURED`) | **unblocked** — these needed a catalogue to read, and there is one |
| Marketplace | **still blocked** — needs writes |
| Cross-server chat | **still blocked** — needs a live service, not files |
| Screenshot uploader | **still blocked** — needs somewhere to put an image |

The three that remain are blocked on the *same* thing as each other and a
different thing from what was just built. Static files can serve a catalogue
forever at no cost; they cannot accept an upload, hold a socket open, or store
a message. Those three need a real service with a real bill, and standing up
the catalogue did not move them an inch closer. Do not read "the backend
exists" as "the backend gap is closed".

**The client jar is published as of 2026-09-02**, which was the step this note
used to name as next. It ships as a GitHub release asset on the client repo, the
catalogue's build record points at it with a sha1, and the launcher installs it
as a `ModSource::Url` - verifying that digest after downloading and against its
cache before Fabric loads any of it. A launch no longer depends on a file
somebody copied into `custom_mods`, and the old silent failure - plain Fabric,
no HUD, dead ClickGUI key - is gone with it.

Tagging the client runs `.github/workflows/release.yml`, which builds, checks
that `fabric.mod.json` really says `liquidbounce` / `Tsunami` / the tagged
version, publishes the asset and prints the catalogue block to paste into
`data/builds.json`. `docs/backend-contract.md` in the launcher repo is the spec.

**Status: done**, checked in a running client on 2026-09-02. The launcher
downloaded the jar from the catalogue, logged
`The build publishes its own client jar; installing it from the catalogue`,
installed it as `mods/Tsunami.jar` with a sha1 matching the published asset, and
the game reached `Tsunami has been successfully initialized`. The window title is
what proves *which* jar ran: it carries the commit, and read
`Tsunami v0.40.1 (dev) git-9bc5af3` - the tagged release.

**That launch also found a defect, which is the argument for the bar.** A machine
that had followed the old instructions installed the client twice - the published
`Tsunami.jar` and the hand-copied `tsunami-client.jar` from `custom_mods`, both
declaring the mod id `liquidbounce`. Fabric loaded one, warned about neither, and
named neither. Everything short of launching had passed: the digest check, the
API verification, the unit tests. `run_client` now skips the legacy copy whenever
the build publishes its own.

Two things it did not close. Automating `data/builds.json` still needs a
cross-repository credential, because a workflow's `GITHUB_TOKEN` cannot write to
`brizzad/tsunami-api`; until then the release prints a block for one paste. And
the build's `branch` stays `local` deliberately - publishing the jar makes
renaming it to `nextgen` harmless for a *new* user, not free for one who already
has worlds under `gameDir/local`.

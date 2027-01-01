[简体中文](./DEVELOPMENT.md) · English · [Core home](../README.md)

# MIAOKATZE Core developer guide

## Build and verification

The build requires **JDK 25** (see [the version file](../.java-version)) and emits **Java 8** bytecode. Run these commands from the Core repository root. On Windows, use `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew build --no-configuration-cache
./gradlew check
python -B -X utf8 tools/verify_core_contracts.py
python -B -X utf8 -m unittest discover -s tools/tests
```

In a full CodeGT workspace, add `--with-mod-lint` to the contract verifier command to include the workspace mod checks.

## Artifact variants

- **Runtime JAR** `miaokatzecore-v<ver>.jar`: the public release for clients and production servers.
- **Development and source JARs** `-dev.jar` and `-sources.jar`: for compilation and IDE source attachments, not for gameplay.

## Downstream dependencies

- **Side-by-side builds** use `./gradlew assemble` in Core. Once the runtime and development artifacts are present, `build/local-core/<version>.txt` records the common filename stem of this build. GTMD uses it to select matching development and runtime JARs under `build/libs`. The index stays local.
- Pin the downstream development dependency with `-PmiaokatzeCoreDevJar=<dev.jar>`.
- **Custom repository**: pass `-PmiaokatzeCoreRepository=<Maven directory or URL>` with `-PmiaokatzeCoreVersion=<version>` to bypass the sibling directory. If no explicit path, custom repository or matching local JAR is available, resolution falls back to `mavenLocal()`.

## MiaoUI V8 themes and world time

V8 offers Neko, Neko Night, Steel, Kraft, Enamel and SciFi. Use `V8Skins.of(BuiltinSkins.KRAFT)` for a fixed theme. To follow world time, give each client main panel its own `UiSkin.Context`. Each day `V8Skins.nekoAt(worldTime)` selects Neko at tick 0 and Neko Night at tick 12000. This example goes inside a `ModularPanel` subclass.

```java
private static UiSkin worldSkin() {
    World world = Minecraft.getMinecraft().theWorld;
    return V8Skins.nekoAt(world == null ? 0L : world.getWorldTime());
}
private final UiSkin.Context skin = new UiSkin.Context(worldSkin());
private MiaoPageStyle style = new MiaoPageStyle(skin);
{ skin.onChange(next -> style = new MiaoPageStyle(skin)); }
@Override public void onOpen(ModularScreen screen) { skin.setSkin(worldSkin()); skin.attachScreen(screen); super.onOpen(screen); }
@Override public void onUpdate() { super.onUpdate(); skin.setSkin(worldSkin()); }
@Override public void onClose() { skin.attachScreen(null); super.onClose(); }
```

After initialization, rebuild `MiaoPageStyle` only when the theme changes. `MiaoSlots.itemSlot` adds contrast behind the native count on light themes, including during splits and drags. `MiaoSlots.skinItemSlot` styles existing slots in place. Native slots and the container handle input and permissions. In a standard 18 × 18 slot, the empty icon callback receives the 16 × 16 area inside the one-pixel rim. Batch solid geometry with `PixelFrame.pixels`. Draw text, textures and other widgets outside the batch.

## Closed paths in MiaoUI and tooltips

`TooltipChart.paths` connects points in order. Each series supplies its own X and Y coordinates, allowing vertical segments and reversals. Repeat the first point to close a path. Rebuild the chart when the data changes and share the snapshot between widgets and item tooltips. Use `TooltipChart.lines` for a shared X probe on single-valued functions.

```java
TooltipChart chart = TooltipChart.paths(title, xLabel, yLabel,
    new double[][] { { 15, 78, 78, 15 }, { 34, 58, 57, 34 } },
    Arrays.asList(outer, inner),
    new double[][] { { 28, 47, 80, 28 }, { 40, 46, 55, 40 } })
    .range(100, 100).colors(0xffbb55, 0x62deda);
panel.child(new MiaoPathChart(skin, () -> chart).size(196, 92));
```

## MiaoGun standard firearms

From Core 1.0.24, call `MiaoGun.builder("range").standard("carbine").register()` once in your mod's `preInit` on both sides. See the [standalone R7 example](../examples/miaogun/README.md) and [complete script](../examples/miaogun/src/main/resources/assets/range/firearms/carbine.json). The server reads parameters only. The client loads the OBJ and optional PNG. Item sprites and sounds default to vanilla assets.

- `MiaoGun.builder` defaults to FPS controls. Fire with left click, hold right click to aim, reload with R, cycle modes with V and select ammo with B. Sneak and right-click to fit or remove one attachment from the next hotbar slot. The original `Firearms.builder` keeps simple right-click controls by default. Set the script's `fps` boolean to override either default.
- List `single`, `auto` and `burst` in `modes` in the desired order. The first entry is the default. Without a list, `automatic` selects full auto or single fire. Set `burst` to 2–32 shots (default 3). Configure `fireSound`, `reloadSound` and `drySound` independently. Aim interpolates from `first` to `aim` over `aimTicks` with magnification `zoom`. Negative camera Z points forward. Use `third` for observers.
- `hipSpread` and `aimSpread` are half-angles of 0–89 degrees, both zero by default. The server considers aim duration and time since the previous shot. Read the last accepted angle with `kit.lastSpread(stack)`. The client projects the same cone using the world camera. Send `AIM` and `LOWER` to enter or leave aim from a custom input handler.
- Add alternate local ammo IDs to `variants`. Only an empty gun can change ammo. A reload debits the actual missing rounds on completion. Switching stacks or cancelling interrupts it without consuming rounds. With `direct: true` each shot draws one matching round from inventory.
- Define each part ID once per kit under `attachments`. For each gun, `slots` lists permitted IDs by slot. Every part must match its declared `slot`. Optional fields include `icon`, `model`, `texture`, `pose` (model-local offsets and degrees), `damageBonus`, `damageMultiplier`, `capacityBonus`, `recoilMultiplier` and `zoom`. Unloading an extension requires enough free space in the base magazine to retain all paid rounds.
- Read `kit.mode(stack)`, `ammunition`, `capacity`, `zoom` and `recoil` for effective values. Forward a `MiaoGun.Button` through `StandardDisplay.send` on a custom client or `MiaoGun.control` on the server thread. Send `KEEP` every four ticks while pressed, then `RELEASE` or `CANCEL`. The server processes inputs at player tick end and expires held triggers after ten ticks without a heartbeat.
- Integrate custom overlays using `FirearmHud.visible`, `layout`, `counts`, `supply`, `heat`, `charge`, `reload` and `cooldown`. Pass the age of a confirmed hit to `hit` for a six-tick fade. Keep one `Warning` per counter and pass its `age` to `alert` for a 30-tick warning when entering the low or empty band.

### Simple controls

In both preInit handlers use Core 1.0.23 or later. Put a Forge OBJ at `assets/range/models/firearms/carbine.obj` and the following JSON at `assets/range/firearms/carbine.json`.

```java
Firearms kit = Firearms.builder("range").standard("carbine").register();
```

```json
{
  "capacity": 30, "rpm": 600, "automatic": true, "reloadTicks": 24,
  "first": [0, 0, 0, 0, 0, 0], "third": [0, 0, 0, 0, 0, 0],
  "scale": 1, "kick": 0.10, "rise": 5, "recoverTicks": 4, "tilt": 38, "lower": 0.28
}
```

Each pose holds XYZ offsets in blocks and XYZ rotations in degrees. Kick and rise control recoil. Tilt and lower control reloading. Optional keys include model (OBJ), texture (PNG), icon (item sprite), fireSound and reloadSound, all namespaced. Without a texture the model uses a solid finish. The defaults are 6 damage and 64 blocks of range (maximum 96). Ammo defaults to carbine_round. Bind an existing stack with .ammo before .standard and set ammo to its local ID. Use the server's script on both sides. Right-click to reload when empty. Standard items own their reticle and ammo readout. Special weapons can use client.firearm.FirearmHud from their existing overlay handlers.

In a standalone Forge project, add `implementation(files("libs/core-dev.jar"))` to Gradle's `dependencies`, using the path to a development jar containing `api.firearm.Firearms`. Run both sides with the normal jar from the same build. Guns accept ammo and parts from their own kit. Register in your mod's `preInit` on both sides with the active mod ID. This example adds three items to the Combat tab.

```java
import com.miaokatze.miaokatzecore.api.firearm.Firearms;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = "range", name = "Range", version = "1", dependencies = "required-after:miaokatzecore")
public final class Range {
    private Firearms kit;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        kit = Firearms.builder("range")
            .ammo("round")
            .attachment("barrel", "muzzle", 2, 1.5)
            .gun("carbine", "round", 6, 300, 5, 40)
            .allow("carbine", "barrel")
            .register();
    }
}
```

The carbine holds 6 rounds including the chamber, fires at up to 300 rounds per minute, deals 5 damage and reaches 40 blocks. The barrel changes damage to `(5 + 2) × 1.5 = 10.5`. Supported rates are 1 to 1200 RPM and range must be positive and at most 96 blocks. Right-click the empty gun to load from inventory, then right-click after 20 ticks to fire. The server targets the nearest collidable entity along the player's sight line. Blocks and unloaded terrain stop the trace.

To opt into held fire, add `.automatic("carbine")` after the gun declaration. The native item-use callback runs while the player holds the button. The server checks the configured rate and available ammunition. Change slots or release the button to stop.

To use an existing item, replace `.ammo("round")` with `.ammo("round", sample)` where `sample` is an ItemStack. This records one round with the same item, metadata and NBT, without changing or registering the item. `kit.stack("round")` gives a fresh copy for recipes.

Vanilla repeats a held right-click about every 4 ticks. Put a compatible part one hotbar slot to the right of the gun, wrapping from slot nine to one. Sneak and tap right-click with the gun to install it. Leave the adjacent slot empty to retrieve the most recently installed part. Each mount takes one part. Allow at least 7 ticks between refit inputs to avoid repeated swaps. Use `kit.item("carbine")` for recipes and `loaded(stack)`, `damage(stack)` and `installed(stack, "muzzle")` to inspect a gun.

For custom controls, choose a `FireMode` and construct a `Trigger`. Feed edges and heartbeats to the trigger. When `wantsShot()` and `ShotClock.ready(tick)` are true, spend a real round with `Magazine.fire` before calling `Trigger.paid()` and `ShotClock.advance`. On a dry shot call `discard()`, and on a slot change call `cancel()`. `ShotTimeline` layers confirmed shots and `AimResponse` filters numeric aim weights. Neither requires a client API.

Vanilla icons work by default. To override one, add `.texture("carbine", "range:carbine")` before registration and provide `assets/range/textures/items/carbine.png`. The localization key is `item.range.carbine.name`. Mods with custom controls, ballistics or persistence can use `FirearmCatalog`, `Magazine`, `ShotClock` and `Modifiers` independently. Run `./gradlew runFirearmContracts` to verify two independent registrations, assembly and firing.
Since Core 1.0.35 standard guns support Armor Piercing, Incendiary, Hollow Point, Ammunition Conservation and vanilla Looting. The three bullet modifiers are mutually exclusive.

- Implement `EnchantableGun` on the gun item, supply nonzero enchantability and override `isItemTool`. Use `isGun(stack)` to exclude ammo and parts on multi-purpose items. Return `false` from `supportsBulletEnchantments(stack)` for Looting alone.
- For custom combat, capture `FirearmEnchantments.damage`, `penetration`, `fireSeconds` and the Looting level from the firing stack at server launch. Armor Piercing increases base penetration by 20% per level. Standard guns have zero base penetration and retain zero. Ignite only after a successful hit. The interface controls eligibility. The provider applies these effects.
- Confirm ammunition is present, then call `saveRound` once at payment. For magazine purchases use `paidUnits` and refund only the paid amount. The four existing GregTech `IDs.cfg` entries keep their `GTSR.*` names and default IDs 240–243.

## Isometric camera transitions

Clients using `WorldCameras.tryActivate` can pair an owner ID such as `mod:mode` with a key description of `key.mod.mode`. Core checks the current binding during the key press. A successful activation starts the ascent. Closing with that binding or Escape starts the return. Repeats, background calls, world changes and preemption do not animate the outgoing camera.

Clients polling a key can call `WorldCameraHooks.enterFromKey(lease)` after acquiring a lease on a press edge and `exitFromKey(lease)` on a deliberate exit. Use `tryAcquire` and `lease.close()` for other paths. The return releases ownership immediately. Gate custom input with `transitioning(ownerId)` and check `frame.pickReady()` before world picking.

In orthographic views the wheel passes the displayed frame and bottom-left pixel coordinates to `CameraControls.zoomAt`, which defaults to `zoom`. Use `OrthographicMove.zoom` to preserve the cursor ray or `frame` to change the composition. Restart from the last displayed pose, accumulating wheel input against `targetScale()`. Sample pose and scale at the same time. Use `CardinalHeading` to stabilize arrow keys near diagonals and `RayInterval.horizontalDistance` to intersect a work plane on the visible ray.

A camera can return a stable `CameraOverlay` from `WorldCameras.Source.overlay()`. Draw and hit-test in the same GUI pixels. Core captures a press before Forge and calls release after capture ends. Focus loss, HUD hiding and revocation cancel the gesture. Use `FloatingDock` for dragging, snapping and resize, passing the optional `MinimapBounds.sample` rectangle to layout to avoid JourneyMap.

After both HUDs decline a press, Core checks `CameraOverlay.worldGesture(button)` before navigation. Claim only the required buttons. Handles use the same capture and cancellation rules, and scrolling stays with the camera.

Use one `BoxFaceSnap` per drag axis with the original moving and fixed half-open bounds. Pass zero grid spacing to snap only to touching faces.

## Inset cameras and pointer control

`client.camera.hud.WorldInset` automatically reuses available Angelica terrain. Supply physical pixels to `resize`. Skip `render` and `present` while folded and reuse the cached frame on return. Inspect `sharedSections()` for the current count and `sharedDraws()` for completed terrain passes. `presentations()` includes blits of cached frames. Call `close()` on world changes, resource reloads and window disposal.

For a custom perspective window, use `InsetCamera.create()` on the render thread. Start each frame with `begin(world)`. Feed visible section coordinates to `include(x,y,z)` nearest first. Keep your existing `InsetSection` path for a null camera, a false return or missing sections. With your framebuffer, projection, modelview, block atlas and lightmap active, call `draw(eyeX,eyeY,eyeZ,0)` then `draw(eyeX,eyeY,eyeZ,1)` within that frame. Use eye coordinates in blocks. Translucent faces within each section retain the main view's sort order. Use local geometry for custom slices.

Override `walkWithPointer()` in a `HudPointerScreen` to enable movement keys. Read `pointerRay` during world rendering and apply your own occlusion, reach and permission checks.

## Animated multiblocks

Acquire the model through `MiaoStructureAnimation.Models` with `MiaoStructureAnimation.capture(emit)` as the loader. Key by geometry, material, layer and baked orientation. Close the lease on removal and reacquire it after an atlas reload. Keep the block renderer's vertex colors. For authored faces use `MiaoStructureAnimation.shade(nx, ny, nz)` once per unit normal. The GTNHLib vertex format omits lightmap coordinates. Supply local JOML poses in radians and blocks.

```java
try (MiaoStructureAnimation batch = MiaoStructureAnimation.begin()) {
    batch.render(lease.resource(), pose, MiaoStructureAnimation.Layer.OPAQUE);
}
```

## Modules

- **Rendering & FX**: `api.fx.RisingTrails`, `client.fx.RuneRenderer`, `client.fx.VoxelGeometry`, `client.render.{SolidMesh,PackedVertexStream,GlScope,MatrixAttributeScope,ScreenLineStream,TessellatorSlice}`, `client.itemfx.AtlasGlintRenderer`, `client.preview.{PreviewRenderScope,ModelRendererMesh}`
- **Camera & Visual Scenes**: `api.camera.*`, `client.camera.{WorldCameras,WorldCameraHooks}`, `client.camera.slice.SliceBackend`, `api.animation.*`, `api.miaovision.*`, `client.miaovisonlite.*`
- **Tooltip & UI**: `api.tooltip.component.*`, `api.ui.*`, `ui.mui2.ScrollEdges`, `com.miaokatze.miaoui.*`
- **Common Foundations**: `api.recipe.RecipeRegistration`, `api.bq.{QuestDefinitionPreflight,QuestPackPreflight}`, `api.io.AtomicFilePublisher`, `api.items.NativeItemIds`, `api.collection.BoundedMru`, `api.extension.ExtensionCatalog`, `api.work.WorkGovernor`, `testkit.Deadline`

## MiaoTopHUD

Since 1.0.42, client code can open one `api.ui.hud.MiaoTopHUD` handle per namespaced source. Rebuild a card only when its content, translations or bindings change. Derive actions from the same state as input handling.

```java
private static final MiaoTopHUD.Handle GUIDE = MiaoTopHUD.open("example:guide");

static MiaoTopHUD.Card guide(String title, String binding, String action) {
    return MiaoTopHUD.card().title(title).actions(MiaoTopHUD.key(binding, action)).build();
}
```

- Call `GUIDE.offer(MiaoTopHUD.Priority.ACTIVE, card, dockBounds)` in the world HUD or owning screen for one frame. Supply occupied GUI coordinates as `UiRect` values. Other surfaces can call `MiaoTopHUD.reserve(rect)`.
- Priority descends from CRITICAL through ACTIVE, RESULT, TOOL and PASSIVE. Source ID breaks ties in ascending order. Use `hint` for optional detail and `actions` for essential controls.
- Use `show(card)` for a persistent world prompt. Submit again on world change or resource reload. Use `hide()` to withdraw or `close()` to release. An exclusive local canvas calls `suppressFrame()` and draws via `MinecraftTopHudRenderer.draw` in its own transform.

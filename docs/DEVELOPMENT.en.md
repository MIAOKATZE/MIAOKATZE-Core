[简体中文](./DEVELOPMENT.md) · English · [Core home](../README.en.md)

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
- **Testlab replacements** `-testlab.jar` and `-testlab-dev.jar`: local test builds with the test driver and `/miaotest`. Each is a complete replacement with the same `modId`, `miaokatzecore`. **Never install one alongside the normal Core JAR.**

## Downstream dependencies

- **Side-by-side build**: check out Core next to the downstream repository and run `./gradlew assemble testlabJar` in Core. Downstream builds look for exact-version development JARs in `../MIAOKATZE-Core/build/libs`.
- **Pinned build**: pass both `-PmiaokatzeCoreDevJar=<dev.jar>` and `-PmiaokatzeCoreTestlabDevJar=<testlab-dev.jar>` to the downstream build. Both JARs must come from the same commit. Explicit paths take priority.
- **Custom repository**: pass `-PmiaokatzeCoreRepository=<Maven directory or URL>` with `-PmiaokatzeCoreVersion=<version>` to bypass the sibling directory. If no explicit path, custom repository or matching local JAR is available, resolution falls back to `mavenLocal()`.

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

## Modules

- **Rendering & FX**: `api.fx.RisingTrails`, `client.fx.RuneRenderer`, `client.fx.VoxelGeometry`, `client.render.{SolidMesh,PackedVertexStream,GlScope,MatrixAttributeScope,ScreenLineStream,TessellatorSlice}`, `client.itemfx.AtlasGlintRenderer`, `client.preview.{PreviewRenderScope,ModelRendererMesh}`
- **Camera & Visual Scenes**: `api.camera.*`, `client.camera.{WorldCameras,WorldCameraHooks}`, `client.camera.slice.SliceBackend`, `api.animation.*`, `api.miaovision.*`, `client.miaovisonlite.*`
- **Tooltip & UI**: `api.tooltip.component.*`, `api.ui.*`, `ui.mui2.ScrollEdges`, `com.miaokatze.miaoui.*`
- **Common Foundations**: `api.recipe.RecipeRegistration`, `api.bq.{QuestDefinitionPreflight,QuestPackPreflight}`, `api.io.AtomicFilePublisher`, `api.items.NativeItemIds`, `api.collection.BoundedMru`, `api.extension.ExtensionCatalog`, `api.work.WorkGovernor`, `api.testlab.*`, `testkit.Deadline`

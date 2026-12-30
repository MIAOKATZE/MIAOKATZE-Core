// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.util.Random;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Window;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.api.camera.VoxelRay;

final class CutawayContracts {

    private static final Focus PLAYER = new Focus(0, 65, 0);
    private static final OrthographicProjection LENS = new OrthographicProjection(36, 24, 512, .05, 1024);

    private CutawayContracts() {}

    interface Grid extends CutawaySurvey.Grid {

        @Override
        default boolean test(int x, int y, int z) {
            return y >= 0 && y < 256;
        }
    }

    private static HeightSlice scan(Grid world, double pitch, boolean roofs, Focus work) {
        CameraBasis basis = new CameraBasis(new CameraPose(.5, 65, .5, 45, pitch));
        return new CutawaySurvey(world, 256, basis, LENS, roofs).scan(PLAYER, work, false);
    }

    static void run() {
        Grid slab = (x, y, z) -> Math.abs(z) <= 3 && x >= -3 && x <= 9 && (y == 68 || x == 3 && y == 67);
        Cutaway home = scan(slab, 90, true, null).cutaway();
        check(home.size() == 1 && home.hides(0, 68, 0), "roof visible as reference");
        check(!home.hides(3, 68, 0) && !home.hides(4, 68, 0), "stop at shared wall");
        check(!home.hides(0, 67, 0) && !home.hides(0, 69, 0), "roof only");
        Window overlap = new Window(0, 68, -1, 3, 69, 2);
        Cutaway shared = new Cutaway(new Window[] { home.window(0), overlap }, new Focus(2, 69, 0));
        check(RoofOverlay.owns(shared, 0, 0, 68, 0) && !RoofOverlay.owns(shared, 1, 0, 68, 0), "one roof blend");
        check(!RoofOverlay.owns(shared, 0, 2, 68, 0), "support");
        check(scan(slab, 90, false, null).enabled() == false, "terrain-only policy");
        check(scan((x, y, z) -> x == 0 && z == 0 && y == 67, 90, true, null).enabled() == false, "post");
        check(
            scan((x, y, z) -> y == 70 && (Math.abs(x) > 1 || Math.abs(z) > 1), 90, true, null).enabled() == false,
            "visible player in skylight");
        check(
            scan((x, y, z) -> y == 68 && Math.abs(x) <= 1 && Math.abs(z) <= 1, 35, true, null).enabled() == false,
            "clear oblique ray");
        for (int width = 0; width <= 4; width++) {
            final int edge = width;
            Grid stepped = (x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) <= (y == 68 ? 4 : y == 69 ? edge : -1);
            Cutaway roof = scan(stepped, 90, true, null).cutaway();
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                check(roof.hides(x, 68, z), "lower roof");
                boolean covered = edge > 0 && Math.max(Math.abs(x), Math.abs(z)) <= edge;
                check(roof.hides(x, 69, z) == covered, "upper roof must not erase decorations or skylights");
            }
        }
        terrain();
        Cutaway posts = scan(
            (x, y, z) -> Math.abs(x) <= 5 && Math.abs(z) <= 5
                && (y == 68 || y == 67 && Math.abs(x) == 5 && Math.abs(z) == 5),
            55,
            true,
            null).cutaway();
        check(posts.hides(0, 68, 5) && !posts.hides(5, 67, 5), "posts do not close an entire eave");
        for (int pitch = 20; pitch <= 90; pitch += 5) {
            Grid wall = (x, y, z) -> x == -2 && y > 65 && y < 100;
            check(scan(wall, pitch, false, null).enabled() == false, "edge-on vertical wall " + pitch);
            Grid thin = (x, y, z) -> (y == 72 || y == 73) && Math.abs(x) <= 8 && Math.abs(z) <= 8;
            check(scan(thin, pitch, false, null).enabled() == false, "two-floor deck " + pitch);
        }
        check(
            scan((x, y, z) -> y >= 68 && y < 120 && Math.abs(x) <= 1 && Math.abs(z) <= 1, 90, false, null).enabled()
                == false,
            "an isolated thick pier cannot trigger terrain removal");
        check(
            scan((x, y, z) -> y == 68 && z == 0, 90, true, null).cutaway()
                .hides(0, 68, 0),
            "only the beam intersecting the head fades");
        check(scan((x, y, z) -> y == 68 && z == 0, 90, false, null).enabled() == false, "beam in basic mode");
        HeightSlice offscreen = new CutawaySurvey(
            slab,
            256,
            new CameraBasis(new CameraPose(300, 65, 300, 45, 55)),
            LENS,
            true).scan(PLAYER, null, false);
        check(!offscreen.enabled(), "panning away does not cut at the cursor");
        check(scan(new Grid() {

            @Override
            public boolean test(int x, int y, int z) {
                return y != 67;
            }

            @Override
            public boolean opaque(int x, int y, int z) {
                if (y >= 67) throw new AssertionError("read beyond unloaded gap");
                return false;
            }
        }, 90, true, null).enabled() == false, "unloaded gap");
        HeightSlice factory = HeightSlice.automatic(74, home);
        CameraRay ray = new CameraRay(.5, 145, .5, 0, -1, 0);
        Integer hit = VoxelRay.<Integer>trace(
            ray,
            0,
            85,
            (x, y, z) -> true,
            (x, y, z, from, to) -> factory.containsBlock(x, y, z) && (y == 68 || y == 69 || y == 75) ? y : null).hit;
        check(hit != null && hit == 69, "visible wall stops picking between windows");
        coverage();
        stability(home);
        boundaryProperties();
    }

    private static void terrain() {
        Grid cavern = (x, y, z) -> y >= 138 && y < 145;
        for (int pitch = 20; pitch <= 90; pitch += 5) {
            HeightSlice top = scan(cavern, pitch, false, null);
            check(
                top.automatic() && top.hasUpper()
                    && top.maximumY() == 138
                    && top.cutaway()
                        .size() == 0,
                "unbroken cavern ceiling " + pitch);
            for (int distance : new int[] { -20000, -73, 0, 18, 5000 }) {
                check(
                    !top.containsBlock(distance, 140, -distance) && top.containsBlock(distance, 137, -distance),
                    "a global cut has no perimeter");
            }
        }
        Grid distant = (x, y, z) -> x > 12 && y >= 69 && y <= 89;
        check(
            !scan(distant, 90, true, new Focus(24, 65, 0)).enabled(),
            "a distant work target cannot remove the whole skyline");
        Grid edge = (x, y, z) -> x > -2 && y >= 69 && y <= 89;
        check(!scan(edge, 90, true, null).hasUpper(), "cliff edge with the other side open");
        Grid skylight = (x, y, z) -> y >= 74 && y < 98 && (Math.abs(x) > 1 || Math.abs(z) > 1);
        check(!scan(skylight, 90, true, null).enabled(), "open body rays in a ring of rock");
        Grid deck = (x, y, z) -> y == 81 && Math.abs(x) < 19 && Math.abs(z) < 19;
        check(scan(deck, 90, false, null).maximumY() == 81, "expansive canopy");
        Grid narrow = (x, y, z) -> Math.abs(x) <= 3 && y >= 74 && y < 86;
        check(!scan(narrow, 90, true, null).hasUpper(), "narrow ridge does not control world height");
        HeightSlice flat = HeightSlice.automatic(74, Cutaway.NONE);
        HeightSlice under = HeightSlice.automatic(74, new Cutaway(new Window(2, 67, 3, 6, 68, 7)));
        check(
            SliceMeshRules.sameBand(flat, under) && !SliceMeshRules.sameGeometry(flat, under),
            "a roof change keeps the terrain band");
        check(
            !SliceMeshRules.sameBand(flat, HeightSlice.automatic(75, Cutaway.NONE)),
            "the ceiling itself has changed");
        for (int x = -64; x < 64; x += 16) for (int z = -64; z < 64; z += 16) {
            check(
                SliceMeshRules.touchesEitherRoof(flat, under, x, 64, z) == (x == 0 && z == 0)
                    && SliceMeshRules.touchesEitherRoof(under, flat, x, 64, z) == (x == 0 && z == 0),
                "entering and leaving a small room are local even at the global cut");
        }
        Grid lowBeam = (x, y, z) -> y == 68 && z == 0 && Math.abs(x) < 4 || y >= 74 && y <= 120;
        HeightSlice combined = scan(lowBeam, 90, true, new Focus(25, 65, 0));
        check(
            combined.hasUpper() && combined.maximumY() == 74
                && combined.cutaway()
                    .size() == 1,
            "low beam cannot pull the whole cut down");
        check(
            !combined.containsBlock(0, 68, 0) && combined.containsBlock(0, 69, 0)
                && !combined.containsBlock(200, 74, 200),
            "both masks apply");
        check(
            SliceMeshRules.affectsSection(combined, 256, 64, 256)
                && SliceMeshRules.opensFace(combined, 200, 73, 200, 200, 74, 200, 1)
                && SliceLightingRules.compensates(combined, 200, 74, 200),
            "distant cut cap and light");
        check(
            combined.withoutRoofs()
                .containsBlock(0, 68, 0)
                && !combined.withoutRoofs()
                    .containsBlock(200, 74, 200),
            "renderer fallback keeps terrain cut");
        check(
            !scan(lowBeam, 90, false, null).equals(
                HeightSlice.below(74, 0)
                    .withLightCompensation(true)),
            "automatic heights and manual memory are independent");
        Grid uneven = (x, y, z) -> y >= (x == 4 && z == 0 ? 67 : 79) && y < 100;
        check(scan(uneven, 90, false, null).maximumY() == 79, "isolated low outlier");
    }

    private static void coverage() {
        AutomaticCutaway.Coverage region = new AutomaticCutaway.Coverage();
        region.start(65);
        region.record(0, 64, 0);
        region.record(-73, 138, 73);
        region.record(-76, 138, 70);
        check(region.touches(-80, 132, 65, -65, 150, 79), "chunk loads on distant ray wake observer");
        check(region.touches(-73, 138, 73, -73, 138, 73), "single cell invalidates sampled row");
        check(!region.touches(-73, 137, 73, -73, 137, 73), "adjacent empty row");
        check(!region.touches(40, 138, 73, 41, 138, 73), "same height, outside field");
        check(!region.touches(0, 66, 0, 4, 255, 4), "busy machines outside sightline");
        region.reset();
        region.start(12);
        region.record(0, 14, 0);
        check(!region.touches(-80, 132, 65, -65, 150, 79), "no stale extents");
    }

    private static void stability(Cutaway home) {
        HeightSlice window = HeightSlice.automatic(Integer.MAX_VALUE, home);
        AutomaticCutaway.Stability state = new AutomaticCutaway.Stability();
        state.observe(window, 0, PLAYER, null);
        check(
            !state.poll(199_999_999)
                .enabled() && state.poll(200_000_000)
                    .equals(window),
            "entry");
        state.observe(HeightSlice.disabled(), 300_000_000, PLAYER, null);
        check(
            state.poll(699_999_999)
                .equals(window),
            "exit debounce");
        state.observe(window, 699_999_999, PLAYER, null);
        check(
            state.poll(700_000_000)
                .equals(window),
            "cancel exit");
        state.observe(HeightSlice.disabled(), 800_000_000, PLAYER, new Focus(0, 68, 0));
        check(
            !state.poll(800_000_000)
                .enabled(),
            "new work point cannot remain hidden");
        state.reset();
        Grid thick = (x, y, z) -> y >= 69 && y < 80;
        HeightSlice active = scan(thick, 90, false, null);
        state.observe(active, 0, PLAYER, null);
        check(!state.safeAt(2, 69, 3) && state.safeAt(2, 68, 3), "a pending cut cannot overtake a climb");
        check(state.poll(210_000_000) == active, "active ceiling");
        check(!state.safeAt(2, 69, 3) && state.safeAt(2, 68, 3), "a held gesture cannot pin a low ceiling");
        state.observe(window, 350_000_000, PLAYER, null);
        check(state.poll(470_000_000) == active, "brief gap does not restore a whole mountain");
        check(state.poll(750_000_000) == window, "the roof stays visible on leaving the mountain");
        state.observe(active, 850_000_000, PLAYER, null);
        check(state.poll(960_000_000) == window, "stone must persist before replacing a local roof");
        check(state.poll(1_060_000_000) == active, "ceiling entered");
        state.observe(HeightSlice.disabled(), 1_080_000_000, new Focus(0, 70, 0), null);
        check(
            !state.poll(1_080_000_000)
                .enabled(),
            "ascending player never remains over the ceiling");
    }

    private static void boundaryProperties() {
        Random random = new Random(914105L);
        int[] dx = { 0, 0, 0, 0, -1, 1 }, dy = { -1, 1, 0, 0, 0, 0 }, dz = { 0, 0, -1, 1, 0, 0 };
        for (int n = 0; n < 1024; n++) {
            int x = random.nextInt(50000000) - 25000000, z = random.nextInt(50000000) - 25000000;
            int y = random.nextInt(512) - 128;
            Window w = new Window(x, y, z, x + 1, y + 1, z + 1);
            HeightSlice slice = HeightSlice.automatic(Integer.MAX_VALUE, new Cutaway(w));
            check(slice.containsBlockY(y) && !slice.containsBlock(x, y, z), "no global cut");
            for (int side = 0; side < 6; side++) {
                int a = x - dx[side], b = y - dy[side], c = z - dz[side];
                check(SliceMeshRules.opensFace(slice, a, b, c, x, y, z, side), "native boundary");
                check(!SliceMeshRules.opensFace(slice, x, y, z, a, b, c, side ^ 1), "hidden surface");
                check(SliceMeshRules.affectsSection(slice, a & ~15, b & ~15, c & ~15), "section seam");
                check(SliceLightingRules.compensates(slice, a, b, c), "boundary light");
            }
            check(!SliceMeshRules.affectsSection(slice, x + 20, y, z), "unrelated section");
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}

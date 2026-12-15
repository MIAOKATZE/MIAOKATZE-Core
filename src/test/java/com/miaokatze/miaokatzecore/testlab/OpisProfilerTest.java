// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miaokatze.miaokatzecore.api.testlab.LabCase;
import com.miaokatze.miaokatzecore.api.testlab.LabModule;
import com.miaokatze.miaokatzecore.api.testlab.LabRegistry;
import com.miaokatze.miaokatzecore.testlab.base.DimensionSnapshot;
import com.miaokatze.miaokatzecore.testlab.base.OpisProfiler;
import com.miaokatze.miaokatzecore.testlab.fixtures.FakeServerWorld;

/**
 * Offline headless JUnit 5 tests for {@link OpisProfiler}.
 */
public final class OpisProfilerTest {

    @AfterEach
    void cleanupRegistryAndHooks() {
        LabRegistry.clear();
        MiaoTestCommand.clearOpisHoldHooks();
    }

    @Test
    void aggregateBucketsTestAndAmbientDimensionsAndAutoCollectsFromRegistry() {
        LabRegistry.register(new DimInfoModule("lab_a", -701));
        LabRegistry.register(new DimInfoModule("lab_b", -702));

        List<OpisProfiler.Sample> samples = Arrays.asList(
            new OpisProfiler.Sample("TestMachine", -701, 0, 64, 0, 45.0D),
            new OpisProfiler.Sample("TestHatch", -702, 1, 64, 1, 15.0D),
            new OpisProfiler.Sample("OverworldTile", 0, 10, 70, 10, 25.0D),
            new OpisProfiler.Sample("NetherTile", -1, 2, 50, 2, 15.0D));

        // No-arg testDimensions overload auto-collects from LabRegistry.modules()
        OpisProfiler.Snapshot snap = OpisProfiler.aggregate(samples, 5);
        assertEquals(
            new HashSet<Integer>(Arrays.asList(Integer.valueOf(-701), Integer.valueOf(-702))),
            snap.testDimensions());
        assertEquals(60.0D, snap.testDimUs(), 0.0001D);
        assertEquals(40.0D, snap.ambientDimUs(), 0.0001D);
        assertEquals(100.0D, snap.totalUs(), 0.0001D);
        assertEquals(
            4,
            snap.byDimension()
                .size());
        assertTrue(
            snap.byDimension()
                .get(Integer.valueOf(-701))
                .isTestDimension());
        assertFalse(
            snap.byDimension()
                .get(Integer.valueOf(0))
                .isTestDimension());
        assertEquals(
            45.0D,
            snap.byDimension()
                .get(Integer.valueOf(-701))
                .sumUs(),
            0.0001D);

        // JSON payload preserves all legacy fields and includes dimension bucketing fields
        JsonObject json = new JsonParser().parse(snap.toJson())
            .getAsJsonObject();
        assertTrue(json.has("byKind"));
        assertTrue(json.has("topN"));
        assertEquals(
            60.0D,
            json.get("testDimUs")
                .getAsDouble(),
            0.0001D);
        assertEquals(
            40.0D,
            json.get("ambientDimUs")
                .getAsDouble(),
            0.0001D);
        assertEquals(
            2,
            json.getAsJsonArray("testDimensions")
                .size());
        JsonObject byDim = json.getAsJsonObject("byDimension");
        assertTrue(byDim.has("-701"));
        assertTrue(
            byDim.getAsJsonObject("-701")
                .get("testDimension")
                .getAsBoolean());
        assertFalse(
            byDim.getAsJsonObject("0")
                .get("testDimension")
                .getAsBoolean());

        // Explicit testDimensions override works independently of LabRegistry
        OpisProfiler.Snapshot explicit = OpisProfiler.aggregate(samples, 5, Collections.singleton(Integer.valueOf(0)));
        assertEquals(25.0D, explicit.testDimUs(), 0.0001D);
        assertEquals(75.0D, explicit.ambientDimUs(), 0.0001D);
    }

    @Test
    void opisCommandAcquiresAndReleasesHoldInFinally(@TempDir Path tempDir) {
        final AtomicInteger acquired = new AtomicInteger(0);
        final AtomicInteger released = new AtomicInteger(0);
        final boolean[] throwOnStop = new boolean[] { false };
        final boolean[] startOk = new boolean[] { true };

        MiaoTestCommand.OpisHoldHook holdHook = new MiaoTestCommand.OpisHoldHook() {

            @Override
            public void acquireHold(String reason) {
                acquired.incrementAndGet();
            }

            @Override
            public void releaseHold(String reason) {
                released.incrementAndGet();
            }
        };

        MiaoTestCommand.OpisBridge bridge = new MiaoTestCommand.OpisBridge() {

            @Override
            public boolean start() {
                return startOk[0];
            }

            @Override
            public OpisProfiler.Snapshot stopAndCollect(int topLimit) {
                if (throwOnStop[0]) throw new IllegalStateException("stop-boom");
                return OpisProfiler.aggregate(Collections.<OpisProfiler.Sample>emptyList(), topLimit);
            }
        };

        MiaoTestCommand cmd = new MiaoTestCommand(tempDir.resolve("receipts"), bridge, holdHook);
        RecordingSender sender = new RecordingSender(2);

        // Normal start -> hold stays active until stop
        cmd.processCommand(sender, new String[] { "opis", "start" });
        assertEquals(1, acquired.get());
        assertEquals(0, released.get());

        // Stop throwing must still release hold in finally
        throwOnStop[0] = true;
        cmd.processCommand(sender, new String[] { "opis", "stop" });
        assertEquals(1, released.get());

        // Failed start must immediately release hold in finally
        startOk[0] = false;
        cmd.processCommand(sender, new String[] { "opis", "start" });
        assertEquals(2, acquired.get());
        assertEquals(2, released.get());
    }

    private static final class DimInfoModule implements LabModule {

        private final String id;
        private final int dimId;

        DimInfoModule(String id, int dimId) {
            this.id = id;
            this.dimId = dimId;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public boolean enabled() {
            return true;
        }

        @Override
        public List<LabCase> cases() {
            return Collections.emptyList();
        }

        @Override
        public void execute(ICommandSender sender, String[] args) {}

        @Override
        public String status() {
            return "IDLE";
        }

        @Override
        public Map<String, Object> dimensionInfo() {
            return DimensionSnapshot.builder()
                .dimensionId(dimId)
                .build()
                .toMap();
        }

        @Override
        public boolean ownsWorld(World world) {
            return false;
        }
    }

    @Test
    void gracefulDegradationWhenServerIsNullOrOpisMissing() {
        assertFalse(OpisProfiler.isOpisInstalled());
        assertFalse(OpisProfiler.start(null));

        OpisProfiler.Snapshot nullServerSnap = OpisProfiler.stopAndCollect(null, 10);
        assertNotNull(nullServerSnap);
        assertFalse(nullServerSnap.available());
        assertEquals("no_server", nullServerSnap.status());
        assertEquals("", nullServerSnap.teCommandOutput());
        assertTrue(
            nullServerSnap.byKind()
                .isEmpty());
        assertTrue(
            nullServerSnap.topN()
                .isEmpty());
        assertTrue(
            nullServerSnap.summaryLine()
                .contains("no_server"));

        MinecraftServer inertServer = FakeServerWorld.allocateOffline(InertServer.class);
        assertFalse(OpisProfiler.start(inertServer));

        OpisProfiler.Snapshot missingOpisSnap = OpisProfiler.stopAndCollect(inertServer, 10);
        assertNotNull(missingOpisSnap);
        assertFalse(missingOpisSnap.available());
        assertEquals("opis_unavailable", missingOpisSnap.status());
        assertEquals("", missingOpisSnap.teCommandOutput());
        assertTrue(
            missingOpisSnap.byKind()
                .isEmpty());
        assertTrue(
            missingOpisSnap.topN()
                .isEmpty());

        JsonObject parsed = new JsonParser().parse(missingOpisSnap.toJson())
            .getAsJsonObject();
        assertFalse(
            parsed.get("available")
                .getAsBoolean());
        assertEquals(
            "opis_unavailable",
            parsed.get("status")
                .getAsString());
        assertEquals(
            0,
            parsed.get("totalSamples")
                .getAsInt());
        assertEquals(
            0,
            parsed.getAsJsonArray("topN")
                .size());
    }

    @Test
    void aggregateComputesKindStatsAndTopNSorting() {
        List<OpisProfiler.Sample> samples = Arrays.asList(
            new OpisProfiler.Sample("MTEAssemblyLine", 0, 10, 72, -20, 42.5D),
            new OpisProfiler.Sample("MatrixHatch", 0, 11, 74, -19, 12.0D),
            new OpisProfiler.Sample("MTEAssemblyLine", 0, 10, 72, -11, 57.5D),
            new OpisProfiler.Sample("MatrixHatch", 0, 12, 74, -19, 30.0D),
            new OpisProfiler.Sample("MatrixHatch", 0, 13, 74, -19, 18.0D),
            new OpisProfiler.Sample("TileController", -1, 0, 64, 0, 5.0D),
            null);

        OpisProfiler.Snapshot snap = OpisProfiler.aggregate(samples, 3);
        assertTrue(snap.available());
        assertEquals("ok", snap.status());
        assertEquals(6, snap.totalSamples());
        assertEquals(165.0D, snap.totalUs(), 0.0001D);

        assertEquals(
            3,
            snap.byKind()
                .size());
        OpisProfiler.KindStats al = snap.byKind()
            .get("MTEAssemblyLine");
        assertNotNull(al);
        assertEquals(2, al.count());
        assertEquals(100.0D, al.sumUs(), 0.0001D);
        assertEquals(50.0D, al.avgUs(), 0.0001D);
        assertEquals(57.5D, al.maxUs(), 0.0001D);

        OpisProfiler.KindStats hatch = snap.byKind()
            .get("MatrixHatch");
        assertNotNull(hatch);
        assertEquals(3, hatch.count());
        assertEquals(60.0D, hatch.sumUs(), 0.0001D);
        assertEquals(20.0D, hatch.avgUs(), 0.0001D);
        assertEquals(30.0D, hatch.maxUs(), 0.0001D);

        OpisProfiler.KindStats ctrl = snap.byKind()
            .get("TileController");
        assertNotNull(ctrl);
        assertEquals(1, ctrl.count());
        assertEquals(5.0D, ctrl.sumUs(), 0.0001D);
        assertEquals(5.0D, ctrl.avgUs(), 0.0001D);
        assertEquals(5.0D, ctrl.maxUs(), 0.0001D);

        // TopN must be sorted strictly descending by timingUs and truncated to topLimit=3.
        assertEquals(
            3,
            snap.topN()
                .size());
        assertEquals(
            57.5D,
            snap.topN()
                .get(0)
                .timingUs(),
            0.0001D);
        assertEquals(
            "MTEAssemblyLine",
            snap.topN()
                .get(0)
                .kind());
        assertEquals(
            42.5D,
            snap.topN()
                .get(1)
                .timingUs(),
            0.0001D);
        assertEquals(
            30.0D,
            snap.topN()
                .get(2)
                .timingUs(),
            0.0001D);
        assertEquals(
            "MatrixHatch",
            snap.topN()
                .get(2)
                .kind());

        // Snapshot collections must be immutable.
        assertThrows(
            UnsupportedOperationException.class,
            () -> snap.byKind()
                .clear());
        assertThrows(
            UnsupportedOperationException.class,
            () -> snap.topN()
                .clear());

        assertTrue(
            snap.summaryLine()
                .contains("MTEAssemblyLine:[n=2,sum=100.00,avg=50.00,max=57.50]"));
        assertTrue(
            snap.summaryLine()
                .contains("MTEAssemblyLine@(d0,10,72,-11)=57.50us"));
    }

    @Test
    void aggregateHandlesEmptyAndZeroTopLimit() {
        OpisProfiler.Snapshot empty = OpisProfiler.aggregate(Collections.<OpisProfiler.Sample>emptyList(), 5);
        assertTrue(empty.available());
        assertEquals("empty", empty.status());
        assertEquals(0, empty.totalSamples());
        assertEquals(0.0D, empty.totalUs(), 0.0001D);
        assertTrue(
            empty.byKind()
                .isEmpty());
        assertTrue(
            empty.topN()
                .isEmpty());

        OpisProfiler.Snapshot zeroTop = OpisProfiler
            .aggregate(Collections.singletonList(new OpisProfiler.Sample("OnlyOne", 0, 1, 2, 3, 9.25D)), 0);
        assertEquals(1, zeroTop.totalSamples());
        assertEquals(
            1,
            zeroTop.byKind()
                .size());
        assertTrue(
            zeroTop.topN()
                .isEmpty());
    }

    @Test
    void toJsonProducesValidStructuredPayload() {
        List<OpisProfiler.Sample> samples = Arrays.asList(
            new OpisProfiler.Sample("Kind\"Quoted", 0, 1, 64, 2, 25.5D, "25.50 us"),
            new OpisProfiler.Sample("Kind\"Quoted", 0, 2, 64, 3, 14.5D));
        OpisProfiler.Snapshot snap = OpisProfiler.aggregate(samples, 2, true, "ok", "line1 | line2");

        String json = snap.toJson();
        assertNotNull(json);
        JsonObject root = new JsonParser().parse(json)
            .getAsJsonObject();

        assertTrue(
            root.get("available")
                .getAsBoolean());
        assertEquals(
            "ok",
            root.get("status")
                .getAsString());
        assertEquals(
            "line1 | line2",
            root.get("teCommandOutput")
                .getAsString());
        assertEquals(
            snap.summaryLine(),
            root.get("summaryLine")
                .getAsString());
        assertEquals(
            2,
            root.get("totalSamples")
                .getAsInt());
        assertEquals(
            40.0D,
            root.get("totalUs")
                .getAsDouble(),
            0.0001D);

        JsonObject byKind = root.getAsJsonObject("byKind");
        assertTrue(byKind.has("Kind\"Quoted"));
        JsonObject quotedStats = byKind.getAsJsonObject("Kind\"Quoted");
        assertEquals(
            2,
            quotedStats.get("count")
                .getAsInt());
        assertEquals(
            40.0D,
            quotedStats.get("sumUs")
                .getAsDouble(),
            0.0001D);
        assertEquals(
            20.0D,
            quotedStats.get("avgUs")
                .getAsDouble(),
            0.0001D);
        assertEquals(
            25.5D,
            quotedStats.get("maxUs")
                .getAsDouble(),
            0.0001D);

        JsonArray topN = root.getAsJsonArray("topN");
        assertEquals(2, topN.size());
        JsonObject first = topN.get(0)
            .getAsJsonObject();
        assertEquals(
            "Kind\"Quoted",
            first.get("kind")
                .getAsString());
        assertEquals(
            0,
            first.get("dim")
                .getAsInt());
        assertEquals(
            1,
            first.get("x")
                .getAsInt());
        assertEquals(
            64,
            first.get("y")
                .getAsInt());
        assertEquals(
            2,
            first.get("z")
                .getAsInt());
        assertEquals(
            25.5D,
            first.get("timingUs")
                .getAsDouble(),
            0.0001D);
        assertEquals(
            "25.50 us",
            first.get("rawTiming")
                .getAsString());
    }

    @Test
    void miaoTestOpisStartAndStopDefaultAndAtomicWrite(@TempDir Path tempDir) throws Exception {
        final List<OpisProfiler.Sample> samples = Arrays.asList(
            new OpisProfiler.Sample("MTEAssemblyLine", 0, 10, 72, -11, 57.5D),
            new OpisProfiler.Sample("MatrixHatch", 0, 12, 74, -19, 30.0D),
            new OpisProfiler.Sample("TileController", -1, 0, 64, 0, 5.0D));
        final AtomicInteger lastTopLimit = new AtomicInteger(-1);
        final boolean[] startResult = new boolean[] { true };

        MiaoTestCommand.OpisBridge stubBridge = new MiaoTestCommand.OpisBridge() {

            @Override
            public boolean start() {
                return startResult[0];
            }

            @Override
            public OpisProfiler.Snapshot stopAndCollect(int topLimit) {
                lastTopLimit.set(topLimit);
                return OpisProfiler.aggregate(samples, topLimit, true, "ok", "te_ok");
            }
        };

        MiaoTestCommand command = new MiaoTestCommand(tempDir.resolve("receipts"), stubBridge);
        RecordingSender sender = new RecordingSender(2);

        // 1. start ok=true
        command.processCommand(sender, new String[] { "opis", "start" });
        assertEquals("[MIAOTEST][OPIS] start ok=true", sender.lastMessage());

        // 2. start ok=false
        startResult[0] = false;
        command.processCommand(sender, new String[] { "opis", "start" });
        assertEquals("[MIAOTEST][OPIS] start ok=false", sender.lastMessage());

        // 3. stop without outPath uses default topLimit=15 and path=none
        command.processCommand(sender, new String[] { "opis", "stop" });
        assertEquals(15, lastTopLimit.get());
        String stopNoPath = sender.lastMessage();
        assertTrue(stopNoPath.startsWith("[MIAOTEST][OPIS] stop available=true status=ok path=none"));
        assertTrue(stopNoPath.contains("summary="));
        assertFalse(stopNoPath.contains("\n"));

        // 4. stop with forward-slash nested outPath and custom topLimit=2
        Path expectedOut = tempDir.resolve("nested")
            .resolve("sub")
            .resolve("opis-report.json");
        String forwardSlashPath = expectedOut.toAbsolutePath()
            .toString()
            .replace('\\', '/');
        command.processCommand(sender, new String[] { "opis", "stop", forwardSlashPath, "2" });
        assertEquals(2, lastTopLimit.get());
        String stopWithPath = sender.lastMessage();
        assertTrue(
            stopWithPath.startsWith("[MIAOTEST][OPIS] stop available=true status=ok path=" + forwardSlashPath),
            "Unexpected stop output: " + stopWithPath);
        assertTrue(Files.isRegularFile(expectedOut));

        String rawJson = new String(Files.readAllBytes(expectedOut), StandardCharsets.UTF_8);
        JsonObject parsed = new JsonParser().parse(rawJson)
            .getAsJsonObject();
        assertTrue(
            parsed.get("available")
                .getAsBoolean());
        assertEquals(
            "ok",
            parsed.get("status")
                .getAsString());
        assertEquals(
            3,
            parsed.get("totalSamples")
                .getAsInt());
        assertEquals(
            2,
            parsed.getAsJsonArray("topN")
                .size());

        // 5. atomic overwrite of existing file with topLimit=1
        command.processCommand(sender, new String[] { "opis", "stop", forwardSlashPath, "1" });
        assertEquals(1, lastTopLimit.get());
        String overwrittenJson = new String(Files.readAllBytes(expectedOut), StandardCharsets.UTF_8);
        JsonObject overwritten = new JsonParser().parse(overwrittenJson)
            .getAsJsonObject();
        assertEquals(
            1,
            overwritten.getAsJsonArray("topN")
                .size());

        // 6. stop with only numeric topLimit -> path=none and parsed topLimit
        command.processCommand(sender, new String[] { "opis", "stop", "7" });
        assertEquals(7, lastTopLimit.get());
        assertTrue(
            sender.lastMessage()
                .startsWith("[MIAOTEST][OPIS] stop available=true status=ok path=none"));

        // 7. stop with invalid topLimit -> falls back to default 15 and still writes JSON
        Path fallbackOut = tempDir.resolve("fallback-report.json");
        String fallbackPath = fallbackOut.toAbsolutePath()
            .toString()
            .replace('\\', '/');
        command.processCommand(sender, new String[] { "opis", "stop", fallbackPath, "notanumber" });
        assertEquals(15, lastTopLimit.get());
        assertTrue(
            sender.lastMessage()
                .contains("warning=invalid_topLimit=notanumber"));
        assertTrue(Files.isRegularFile(fallbackOut));
    }

    @Test
    void miaoTestOpisDegradesGracefullyOnErrorsAndHeadlessDefault(@TempDir Path tempDir) throws Exception {
        // 1. Default bridge in headless test environment (MinecraftServer.getServer() == null)
        MiaoTestCommand defaultCmd = new MiaoTestCommand(tempDir.resolve("receipts"));
        RecordingSender sender = new RecordingSender(2);

        defaultCmd.processCommand(sender, new String[] { "opis", "start" });
        assertEquals("[MIAOTEST][OPIS] start ok=false", sender.lastMessage());

        Path headlessOut = tempDir.resolve("headless")
            .resolve("opis.json");
        String headlessPath = headlessOut.toAbsolutePath()
            .toString()
            .replace('\\', '/');
        defaultCmd.processCommand(sender, new String[] { "opis", "stop", headlessPath });
        assertTrue(
            sender.lastMessage()
                .startsWith("[MIAOTEST][OPIS] stop available=false status=no_server path=" + headlessPath),
            "Unexpected headless output: " + sender.lastMessage());
        assertTrue(Files.isRegularFile(headlessOut));
        JsonObject headlessJson = new JsonParser()
            .parse(new String(Files.readAllBytes(headlessOut), StandardCharsets.UTF_8))
            .getAsJsonObject();
        assertFalse(
            headlessJson.get("available")
                .getAsBoolean());
        assertEquals(
            "no_server",
            headlessJson.get("status")
                .getAsString());

        // 2. Writing to an existing directory path must not crash the server
        Path dirAsFile = tempDir.resolve("existing-dir");
        Files.createDirectories(dirAsFile);
        defaultCmd.processCommand(sender, new String[] { "opis", "stop", dirAsFile.toString() });
        assertTrue(
            sender.lastMessage()
                .startsWith("[MIAOTEST][OPIS] stop available=false status=no_server path=none"));
        assertTrue(
            sender.lastMessage()
                .contains("writeError="));

        // 3. Unknown or missing opis subcommand must not crash
        defaultCmd.processCommand(sender, new String[] { "opis" });
        assertTrue(
            sender.lastMessage()
                .startsWith("[MIAOTEST][OPIS] error "));
        defaultCmd.processCommand(sender, new String[] { "opis", "bogus" });
        assertTrue(
            sender.lastMessage()
                .contains("unknown_subcommand=bogus"));

        // 4. Bridge throwing runtime exceptions must not crash
        MiaoTestCommand throwingCmd = new MiaoTestCommand(
            tempDir.resolve("receipts"),
            new MiaoTestCommand.OpisBridge() {

                @Override
                public boolean start() {
                    throw new IllegalStateException("boom-start");
                }

                @Override
                public OpisProfiler.Snapshot stopAndCollect(int topLimit) {
                    throw new IllegalStateException("boom-stop");
                }
            });
        throwingCmd.processCommand(sender, new String[] { "opis", "start" });
        assertTrue(
            sender.lastMessage()
                .startsWith("[MIAOTEST][OPIS] start ok=false error=IllegalStateException:boom-start"));
        throwingCmd.processCommand(sender, new String[] { "opis", "stop" });
        assertTrue(
            sender.lastMessage()
                .startsWith(
                    "[MIAOTEST][OPIS] stop available=false status=opis_error path=none error=IllegalStateException:boom-stop"));
    }

    @Test
    void nanosToMicrosConvertsAndSanitizesTimings() {
        assertEquals(60.228D, OpisProfiler.nanosToMicros(60228.0D), 0.0001D);
        assertEquals(0.001D, OpisProfiler.nanosToMicros(1.0D), 0.00001D);
        assertEquals(0.0D, OpisProfiler.nanosToMicros(0.0D), 0.0001D);
        assertEquals(0.0D, OpisProfiler.nanosToMicros(-500.0D), 0.0001D);
        assertEquals(0.0D, OpisProfiler.nanosToMicros(Double.NaN), 0.0001D);
        assertEquals(0.0D, OpisProfiler.nanosToMicros(Double.POSITIVE_INFINITY), 0.0001D);
        assertEquals(0.0D, OpisProfiler.nanosToMicros(Double.NEGATIVE_INFINITY), 0.0001D);
    }

    @Test
    void extractSampleConvertsNanosAndSanitizesUnloadedDimensionLabels() {
        FakeOpisEntry unloadedEntry = new FakeOpisEntry(
            new FakeOpisUpdate(60228.0D, "60.228 \u00B5s"),
            new FakeOpisPos(1048577, 16, 64, -32));
        MinecraftServer inertServer = FakeServerWorld.allocateOffline(InertServer.class);

        OpisProfiler.Sample fromNullServer = OpisProfiler.extractSample(null, unloadedEntry);
        assertNotNull(fromNullServer);
        assertEquals(60.228D, fromNullServer.timingUs(), 0.0001D);
        assertEquals("60.228 \u00B5s", fromNullServer.rawTiming());
        assertEquals("UnknownTileEntity(d1048577)", fromNullServer.kind());
        assertFalse(
            fromNullServer.kind()
                .contains("@"));
        assertFalse(
            fromNullServer.kind()
                .contains("DataBlockTileEntity"));

        OpisProfiler.Sample fromInertServer = OpisProfiler.extractSample(inertServer, unloadedEntry);
        assertNotNull(fromInertServer);
        assertEquals("UnknownTileEntity(d1048577)", fromInertServer.kind());
        assertEquals(60.228D, fromInertServer.timingUs(), 0.0001D);

        OpisProfiler.Snapshot snap = OpisProfiler.aggregate(Collections.singletonList(fromInertServer), 5);
        OpisProfiler.KindStats stats = snap.byKind()
            .get("UnknownTileEntity(d1048577)");
        assertNotNull(stats);
        assertEquals(60.228D, stats.sumUs(), 0.0001D);
        assertEquals(60.228D, stats.avgUs(), 0.0001D);
        assertEquals(60.228D, stats.maxUs(), 0.0001D);

        FakeOpisEntryWithIdMeta entryWithIdMeta = new FakeOpisEntryWithIdMeta(
            new FakeOpisUpdate(12500.0D, "12.500 \u00B5s"),
            new FakeOpisPos(1048577, 1, 70, 2),
            4095,
            7);
        OpisProfiler.Sample idMetaSample = OpisProfiler.extractSample(inertServer, entryWithIdMeta);
        assertNotNull(idMetaSample);
        assertEquals(12.5D, idMetaSample.timingUs(), 0.0001D);
        assertEquals("TileEntity(id=4095,meta=7,d1048577)", idMetaSample.kind());
        assertFalse(
            idMetaSample.kind()
                .contains("@"));
    }

    public static final class FakeOpisUpdate {

        public final double timing;
        private final String formatted;

        FakeOpisUpdate(double timing, String formatted) {
            this.timing = timing;
            this.formatted = formatted;
        }

        @Override
        public String toString() {
            return formatted;
        }
    }

    public static final class FakeOpisPos {

        public final int dim;
        public final int x;
        public final int y;
        public final int z;

        FakeOpisPos(int dim, int x, int y, int z) {
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static class FakeOpisEntry {

        public final FakeOpisUpdate update;
        public final FakeOpisPos pos;

        FakeOpisEntry(FakeOpisUpdate update, FakeOpisPos pos) {
            this.update = update;
            this.pos = pos;
        }

        @Override
        public String toString() {
            return "mcp.mobius.opis.data.holders.newtypes.DataBlockTileEntity@1a2b3c4d";
        }
    }

    public static final class FakeOpisEntryWithIdMeta extends FakeOpisEntry {

        public final int id;
        public final int meta;

        FakeOpisEntryWithIdMeta(FakeOpisUpdate update, FakeOpisPos pos, int id, int meta) {
            super(update, pos);
            this.id = id;
            this.meta = meta;
        }
    }

    private static final class RecordingSender implements ICommandSender {

        private final int opLevel;
        private final List<String> messages = new ArrayList<String>();

        RecordingSender(int opLevel) {
            this.opLevel = opLevel;
        }

        String lastMessage() {
            return messages.isEmpty() ? "" : messages.get(messages.size() - 1);
        }

        @Override
        public String getCommandSenderName() {
            return "TestConsole";
        }

        @Override
        public IChatComponent func_145748_c_() {
            return new net.minecraft.util.ChatComponentText("TestConsole");
        }

        @Override
        public void addChatMessage(IChatComponent component) {
            if (component != null) {
                messages.add(component.getUnformattedText());
            }
        }

        @Override
        public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
            return opLevel >= permLevel;
        }

        @Override
        public ChunkCoordinates getPlayerCoordinates() {
            return new ChunkCoordinates(0, 64, 0);
        }

        @Override
        public World getEntityWorld() {
            return null;
        }
    }

    private abstract static class AbstractServerBase extends MinecraftServer {

        AbstractServerBase() {
            super(null, null);
        }
    }

    private static final class InertServer extends AbstractServerBase {

        @Override
        protected boolean startServer() {
            return false;
        }

        @Override
        public boolean canStructuresSpawn() {
            return false;
        }

        @Override
        public net.minecraft.world.WorldSettings.GameType getGameType() {
            return net.minecraft.world.WorldSettings.GameType.SURVIVAL;
        }

        @Override
        public net.minecraft.world.EnumDifficulty func_147135_j() {
            return net.minecraft.world.EnumDifficulty.NORMAL;
        }

        @Override
        public boolean isHardcore() {
            return false;
        }

        @Override
        public int getOpPermissionLevel() {
            return 4;
        }

        @Override
        public boolean func_152363_m() {
            return false;
        }

        @Override
        public boolean isDedicatedServer() {
            return true;
        }

        @Override
        public boolean isCommandBlockEnabled() {
            return false;
        }

        @Override
        public String shareToLAN(net.minecraft.world.WorldSettings.GameType type, boolean allowCheats) {
            return "";
        }
    }
}

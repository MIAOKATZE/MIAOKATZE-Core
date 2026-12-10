// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.block.Block;
import net.minecraft.command.ICommandManager;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.miaokatze.miaokatzecore.api.testlab.LabModule;
import com.miaokatze.miaokatzecore.api.testlab.LabRegistry;

/**
 * Shared server-safe OPIS profiler utility for {@code testlab} benchmarks and scenarios.
 * <p>
 * Drives OPIS via server commands ({@code opis_reset}, {@code opis_start}, {@code opis_stop}, {@code opis_te})
 * and reflects {@code mcp.mobius.opis.data.managers.TileEntityManager.INSTANCE.getWorses(500)} to aggregate
 * per-kind statistics, per-dimension test/ambient buckets, and Top-N tile entity hotspots. Degrades gracefully when
 * OPIS is not installed.
 */
public final class OpisProfiler {

    private static final String OPIS_TILE_ENTITY_MANAGER = "mcp.mobius.opis.data.managers.TileEntityManager";
    private static final int DEFAULT_WORSE_LIMIT = 500;
    private static final int DEFAULT_TOP_LIMIT = 15;
    private static final double NANOS_PER_MICRO = 1000.0D;

    private static final Comparator<Sample> SAMPLE_DESC_ORDER = new Comparator<Sample>() {

        @Override
        public int compare(Sample a, Sample b) {
            int cmp = Double.compare(b.timingUs, a.timingUs);
            if (cmp != 0) return cmp;
            cmp = a.kind.compareTo(b.kind);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(a.dim, b.dim);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(a.x, b.x);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(a.y, b.y);
            if (cmp != 0) return cmp;
            return Integer.compare(a.z, b.z);
        }
    };

    private static final Comparator<KindStats> KIND_DESC_ORDER = new Comparator<KindStats>() {

        @Override
        public int compare(KindStats a, KindStats b) {
            int cmp = Double.compare(b.sumUs, a.sumUs);
            if (cmp != 0) return cmp;
            return a.kind.compareTo(b.kind);
        }
    };

    private static final Comparator<DimensionStats> DIM_DESC_ORDER = new Comparator<DimensionStats>() {

        @Override
        public int compare(DimensionStats a, DimensionStats b) {
            int cmp = Double.compare(b.sumUs, a.sumUs);
            if (cmp != 0) return cmp;
            return Integer.compare(a.dim, b.dim);
        }
    };

    private OpisProfiler() {}

    /**
     * Collects all numeric {@code dimensionId} values declared in {@link LabModule#dimensionInfo()}
     * across currently registered enabled modules.
     */
    public static Set<Integer> collectRegisteredTestDimensions() {
        Set<Integer> dims = new TreeSet<Integer>();
        for (LabModule module : LabRegistry.modules()) {
            if (module == null || !module.enabled()) continue;
            Map<String, Object> info = module.dimensionInfo();
            if (info == null || info.isEmpty()) continue;
            Object dimVal = info.get("dimensionId");
            if (dimVal instanceof Number) {
                dims.add(Integer.valueOf(((Number) dimVal).intValue()));
            }
        }
        return dims.isEmpty() ? Collections.<Integer>emptySet() : Collections.unmodifiableSet(dims);
    }

    /**
     * Checks whether the OPIS {@code TileEntityManager} class is present on the current classpath.
     */
    public static boolean isOpisInstalled() {
        try {
            Class.forName(OPIS_TILE_ENTITY_MANAGER, false, OpisProfiler.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Resets and starts OPIS profiling via {@code opis_reset} and {@code opis_start}.
     * Never throws an uncaught exception; returns {@code false} if {@code server} is null,
     * OPIS is not installed, or command execution fails.
     */
    public static boolean start(MinecraftServer server) {
        if (server == null) return false;
        try {
            if (!isOpisInstalled()) return false;
            ICommandManager commandManager = server.getCommandManager();
            if (commandManager == null) return false;
            if (!hasCommand(commandManager, "opis_reset") || !hasCommand(commandManager, "opis_start")) {
                return false;
            }
            List<String> ignored = new ArrayList<String>();
            ICommandSender sender = createCaptureSender(server, ignored);
            commandManager.executeCommand(sender, "opis_reset");
            commandManager.executeCommand(sender, "opis_start");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Stops OPIS profiling and collects up to 15 Top-N hotspots, automatically bucketing test dimensions
     * discovered from {@link LabRegistry#modules()}.
     */
    public static Snapshot stopAndCollect(MinecraftServer server) {
        return stopAndCollect(server, DEFAULT_TOP_LIMIT, collectRegisteredTestDimensions());
    }

    /**
     * Stops OPIS profiling and collects up to {@code topLimit} Top-N hotspots, automatically bucketing
     * test dimensions discovered from {@link LabRegistry#modules()}.
     */
    public static Snapshot stopAndCollect(MinecraftServer server, int topLimit) {
        return stopAndCollect(server, topLimit, collectRegisteredTestDimensions());
    }

    /**
     * Stops OPIS profiling ({@code opis_stop}), captures {@code opis_te} chat output using a custom
     * {@link ICommandSender}, reflects {@code TileEntityManager.INSTANCE.getWorses(500)}, and aggregates
     * per-kind statistics, per-dimension test/ambient buckets, and Top-N hotspots into an immutable {@link Snapshot}.
     * <p>
     * Never throws an uncaught exception; returns an unavailable snapshot if OPIS is absent or reflection fails.
     */
    public static Snapshot stopAndCollect(MinecraftServer server, int topLimit, Set<Integer> testDimensions) {
        int clampedLimit = Math.max(0, topLimit);
        Set<Integer> normalizedTestDims = normalizeTestDimensions(testDimensions);
        if (server == null) {
            return unavailable("no_server", "", normalizedTestDims);
        }
        try {
            if (!isOpisInstalled()) {
                return unavailable("opis_unavailable", "", normalizedTestDims);
            }
            ICommandManager commandManager = server.getCommandManager();
            if (commandManager == null) {
                return unavailable("no_command_manager", "", normalizedTestDims);
            }
            if (!hasCommand(commandManager, "opis_stop") || !hasCommand(commandManager, "opis_te")) {
                return unavailable("opis_commands_unavailable", "", normalizedTestDims);
            }

            List<String> stopCaptured = new ArrayList<String>();
            commandManager.executeCommand(createCaptureSender(server, stopCaptured), "opis_stop");

            List<String> teCaptured = new ArrayList<String>();
            commandManager.executeCommand(createCaptureSender(server, teCaptured), "opis_te");
            String teOutput = joinLines(teCaptured);

            Class<?> mgrClass = Class.forName(OPIS_TILE_ENTITY_MANAGER);
            Field instanceField = mgrClass.getField("INSTANCE");
            Object instance = instanceField.get(null);
            if (instance == null) {
                return unavailable("opis_instance_null", teOutput, normalizedTestDims);
            }
            Method getWorses = mgrClass.getMethod("getWorses", int.class);
            @SuppressWarnings("unchecked")
            List<Object> stats = (List<Object>) getWorses.invoke(instance, Integer.valueOf(DEFAULT_WORSE_LIMIT));
            if (stats == null || stats.isEmpty()) {
                return aggregate(
                    Collections.<Sample>emptyList(),
                    clampedLimit,
                    true,
                    "empty",
                    teOutput,
                    normalizedTestDims);
            }

            List<Sample> samples = new ArrayList<Sample>(stats.size());
            for (Object entry : stats) {
                if (entry == null) continue;
                Sample sample = extractSample(server, entry);
                if (sample != null) {
                    samples.add(sample);
                }
            }
            String status = samples.isEmpty() ? "empty" : "ok";
            return aggregate(samples, clampedLimit, true, status, teOutput, normalizedTestDims);
        } catch (Throwable t) {
            String msg = t.getMessage();
            String reason = "opis_error:" + t.getClass()
                .getSimpleName() + (msg == null || msg.isEmpty() ? "" : ":" + msg);
            return unavailable(reason, "", normalizedTestDims);
        }
    }

    /**
     * Pure aggregation entry point for offline unit testing and custom sample pipelines.
     * Automatically collects test dimensions from {@link LabRegistry#modules()}.
     */
    public static Snapshot aggregate(List<Sample> samples, int topLimit) {
        boolean empty = samples == null || samples.isEmpty();
        return aggregate(samples, topLimit, true, empty ? "empty" : "ok", "", collectRegisteredTestDimensions());
    }

    /**
     * Pure aggregation entry point with explicit test dimension IDs for dimension bucketing.
     */
    public static Snapshot aggregate(List<Sample> samples, int topLimit, Set<Integer> testDimensions) {
        boolean empty = samples == null || samples.isEmpty();
        return aggregate(samples, topLimit, true, empty ? "empty" : "ok", "", testDimensions);
    }

    /**
     * Pure aggregation entry point with explicit availability, status, and command output metadata.
     * Automatically collects test dimensions from {@link LabRegistry#modules()}.
     */
    public static Snapshot aggregate(List<Sample> samples, int topLimit, boolean available, String status,
        String teCommandOutput) {
        return aggregate(samples, topLimit, available, status, teCommandOutput, collectRegisteredTestDimensions());
    }

    /**
     * Pure aggregation entry point with explicit availability, status, command output, and test dimension IDs.
     */
    public static Snapshot aggregate(List<Sample> samples, int topLimit, boolean available, String status,
        String teCommandOutput, Set<Integer> testDimensions) {
        int clampedLimit = Math.max(0, topLimit);
        String safeStatus = (status == null || status.isEmpty()) ? (available ? "ok" : "unavailable") : status;
        String safeTeOutput = teCommandOutput == null ? "" : teCommandOutput;
        Set<Integer> normalizedTestDims = normalizeTestDimensions(testDimensions);

        List<Sample> cleanSamples = new ArrayList<Sample>();
        if (samples != null) {
            for (Sample s : samples) {
                if (s != null) {
                    cleanSamples.add(s);
                }
            }
        }

        if (cleanSamples.isEmpty()) {
            return new Snapshot(
                available,
                safeStatus,
                safeTeOutput,
                0,
                0.0D,
                Collections.<String, KindStats>emptyMap(),
                Collections.<Sample>emptyList(),
                normalizedTestDims,
                0.0D,
                0.0D,
                Collections.<Integer, DimensionStats>emptyMap());
        }

        Map<String, KindAccumulator> accMap = new HashMap<String, KindAccumulator>();
        Map<Integer, DimensionAccumulator> dimMap = new HashMap<Integer, DimensionAccumulator>();
        double totalUs = 0.0D;
        double testDimUs = 0.0D;
        double ambientDimUs = 0.0D;
        for (Sample s : cleanSamples) {
            double us = sanitizeTiming(s.timingUs);
            totalUs += us;
            Integer dimKey = Integer.valueOf(s.dim);
            boolean isTestDim = normalizedTestDims.contains(dimKey);
            if (isTestDim) {
                testDimUs += us;
            } else {
                ambientDimUs += us;
            }

            KindAccumulator acc = accMap.get(s.kind);
            if (acc == null) {
                acc = new KindAccumulator(s.kind);
                accMap.put(s.kind, acc);
            }
            acc.add(us);

            DimensionAccumulator dimAcc = dimMap.get(dimKey);
            if (dimAcc == null) {
                dimAcc = new DimensionAccumulator(s.dim, isTestDim);
                dimMap.put(dimKey, dimAcc);
            }
            dimAcc.add(us);
        }

        List<KindStats> sortedKinds = new ArrayList<KindStats>(accMap.size());
        for (KindAccumulator acc : accMap.values()) {
            sortedKinds.add(acc.toKindStats());
        }
        Collections.sort(sortedKinds, KIND_DESC_ORDER);

        Map<String, KindStats> byKind = new LinkedHashMap<String, KindStats>(sortedKinds.size());
        for (KindStats ks : sortedKinds) {
            byKind.put(ks.kind, ks);
        }

        List<DimensionStats> sortedDims = new ArrayList<DimensionStats>(dimMap.size());
        for (DimensionAccumulator dimAcc : dimMap.values()) {
            sortedDims.add(dimAcc.toDimensionStats());
        }
        Collections.sort(sortedDims, DIM_DESC_ORDER);

        Map<Integer, DimensionStats> byDimension = new LinkedHashMap<Integer, DimensionStats>(sortedDims.size());
        for (DimensionStats ds : sortedDims) {
            byDimension.put(Integer.valueOf(ds.dim), ds);
        }

        List<Sample> sortedSamples = new ArrayList<Sample>(cleanSamples);
        Collections.sort(sortedSamples, SAMPLE_DESC_ORDER);
        List<Sample> topN;
        if (clampedLimit == 0) {
            topN = Collections.emptyList();
        } else if (sortedSamples.size() <= clampedLimit) {
            topN = Collections.unmodifiableList(sortedSamples);
        } else {
            topN = Collections.unmodifiableList(new ArrayList<Sample>(sortedSamples.subList(0, clampedLimit)));
        }

        return new Snapshot(
            available,
            safeStatus,
            safeTeOutput,
            cleanSamples.size(),
            totalUs,
            Collections.unmodifiableMap(byKind),
            topN,
            normalizedTestDims,
            testDimUs,
            ambientDimUs,
            Collections.unmodifiableMap(byDimension));
    }

    private static Snapshot unavailable(String status, String teCommandOutput, Set<Integer> testDimensions) {
        return new Snapshot(
            false,
            status,
            teCommandOutput == null ? "" : teCommandOutput,
            0,
            0.0D,
            Collections.<String, KindStats>emptyMap(),
            Collections.<Sample>emptyList(),
            testDimensions,
            0.0D,
            0.0D,
            Collections.<Integer, DimensionStats>emptyMap());
    }

    private static Set<Integer> normalizeTestDimensions(Set<Integer> testDimensions) {
        if (testDimensions == null || testDimensions.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Integer> sorted = new TreeSet<Integer>();
        for (Integer dim : testDimensions) {
            if (dim != null) sorted.add(dim);
        }
        return sorted.isEmpty() ? Collections.<Integer>emptySet() : Collections.unmodifiableSet(sorted);
    }

    private static boolean hasCommand(ICommandManager manager, String name) {
        Map<?, ?> commands = manager.getCommands();
        return commands != null && commands.containsKey(name);
    }

    private static ICommandSender createCaptureSender(final MinecraftServer server, final List<String> captured) {
        return new ICommandSender() {

            @Override
            public String getCommandSenderName() {
                return "Server";
            }

            @Override
            public IChatComponent func_145748_c_() {
                return server.func_145748_c_();
            }

            @Override
            public void addChatMessage(IChatComponent component) {
                if (component != null) {
                    captured.add(component.getUnformattedText());
                }
            }

            @Override
            public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
                return true;
            }

            @Override
            public ChunkCoordinates getPlayerCoordinates() {
                return server.getPlayerCoordinates();
            }

            @Override
            public World getEntityWorld() {
                return server.getEntityWorld();
            }
        };
    }

    /**
     * Converts an OPIS timing measurement from nanoseconds to microseconds.
     * Non-finite or negative values are clamped to {@code 0.0D}.
     */
    public static double nanosToMicros(double nanos) {
        return sanitizeTiming(nanos) / NANOS_PER_MICRO;
    }

    /**
     * Extracts a normalized {@link Sample} (converting OPIS {@code update.timing} from nanoseconds to microseconds)
     * from a reflected OPIS {@code DataBlockTileEntity} entry.
     */
    public static Sample extractSample(MinecraftServer server, Object entry) {
        if (entry == null) return null;
        try {
            Class<?> ec = entry.getClass();
            Object updateObj = ec.getField("update")
                .get(entry);
            Object posObj = ec.getField("pos")
                .get(entry);
            if (updateObj == null || posObj == null) return null;

            Object timingVal = updateObj.getClass()
                .getField("timing")
                .get(updateObj);
            double rawNanos = timingVal instanceof Number ? ((Number) timingVal).doubleValue() : 0.0D;
            double us = nanosToMicros(rawNanos);

            Class<?> pc = posObj.getClass();
            int x = pc.getField("x")
                .getInt(posObj);
            int y = pc.getField("y")
                .getInt(posObj);
            int z = pc.getField("z")
                .getInt(posObj);
            int dim = pc.getField("dim")
                .getInt(posObj);

            String label = resolveLabel(server, dim, x, y, z, entry);
            return new Sample(label, dim, x, y, z, us, updateObj.toString());
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Resolves a human-readable TileEntity label for the given coordinates, falling back to a clean label
     * derived from {@code entry.id}/{@code entry.meta} or {@code UnknownTileEntity(d<dim>)} when the
     * dimension is unloaded or no TileEntity exists.
     */
    public static String resolveLabel(MinecraftServer server, int dim, int x, int y, int z, Object entry) {
        String fallback = resolveFallbackLabel(entry, dim);
        if (server == null) return fallback;
        try {
            World world = server.worldServerForDimension(dim);
            if (world == null || !world.blockExists(x, y, z)) return fallback;
            TileEntity te = world.getTileEntity(x, y, z);
            if (te == null) return fallback;
            // Support GregTech BaseMetaTileEntity without hard compile-time coupling.
            try {
                Method getMte = te.getClass()
                    .getMethod("getMetaTileEntity");
                Object mte = getMte.invoke(te);
                if (mte != null) {
                    String mteName = mte.getClass()
                        .getSimpleName();
                    if (mteName != null && !mteName.isEmpty()) {
                        return mteName;
                    }
                }
            } catch (NoSuchMethodException ignored) {
                // Standard TileEntity
            } catch (Throwable ignored) {
                // Fall back to TileEntity simple name
            }
            String teName = te.getClass()
                .getSimpleName();
            return (teName == null || teName.isEmpty()) ? fallback : teName;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /**
     * Builds a clean fallback label when a TileEntity cannot be resolved from a live world (e.g. an
     * unloaded dimension). Never falls back to {@code Object.toString()} class-hash strings.
     */
    public static String resolveFallbackLabel(Object entry, int dim) {
        if (entry != null) {
            Integer blockId = readIntField(entry, "id");
            if (blockId != null && blockId.intValue() > 0) {
                Integer meta = readIntField(entry, "meta");
                String blockName = resolveBlockName(blockId.intValue());
                if (blockName != null) {
                    if (meta != null) {
                        return blockName + ":" + meta.intValue() + "(d" + dim + ")";
                    }
                    return blockName + "(d" + dim + ")";
                }
                if (meta != null) {
                    return "TileEntity(id=" + blockId.intValue() + ",meta=" + meta.intValue() + ",d" + dim + ")";
                }
                return "TileEntity(id=" + blockId.intValue() + ",d" + dim + ")";
            }
        }
        return "UnknownTileEntity(d" + dim + ")";
    }

    private static Integer readIntField(Object target, String fieldName) {
        try {
            Object val = target.getClass()
                .getField(fieldName)
                .get(target);
            if (val instanceof Number) {
                return Integer.valueOf(((Number) val).intValue());
            }
        } catch (Throwable ignored) {
            // Field absent or inaccessible
        }
        return null;
    }

    private static String resolveBlockName(int blockId) {
        try {
            Block block = Block.getBlockById(blockId);
            if (block == null) return null;
            String regName = Block.blockRegistry != null ? Block.blockRegistry.getNameForObject(block) : null;
            if (regName != null && !regName.isEmpty()) {
                return regName;
            }
            String unloc = block.getUnlocalizedName();
            if (unloc != null && !unloc.isEmpty()) {
                return unloc;
            }
        } catch (Throwable ignored) {
            // Block registry may be uninitialized in headless test runs
        }
        return null;
    }

    private static double sanitizeTiming(double timingUs) {
        if (Double.isNaN(timingUs) || Double.isInfinite(timingUs) || timingUs < 0.0D) {
            return 0.0D;
        }
        return timingUs;
    }

    private static String joinLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append(" | ");
            sb.append(lines.get(i));
        }
        return sb.toString();
    }

    private static final class KindAccumulator {

        final String kind;
        int count;
        double sumUs;
        double maxUs;

        KindAccumulator(String kind) {
            this.kind = kind;
        }

        void add(double us) {
            count++;
            sumUs += us;
            if (count == 1 || us > maxUs) {
                maxUs = us;
            }
        }

        KindStats toKindStats() {
            double avg = count > 0 ? sumUs / count : 0.0D;
            return new KindStats(kind, count, sumUs, avg, maxUs);
        }
    }

    private static final class DimensionAccumulator {

        final int dim;
        final boolean testDimension;
        int count;
        double sumUs;
        double maxUs;

        DimensionAccumulator(int dim, boolean testDimension) {
            this.dim = dim;
            this.testDimension = testDimension;
        }

        void add(double us) {
            count++;
            sumUs += us;
            if (count == 1 || us > maxUs) {
                maxUs = us;
            }
        }

        DimensionStats toDimensionStats() {
            double avg = count > 0 ? sumUs / count : 0.0D;
            return new DimensionStats(dim, testDimension, count, sumUs, avg, maxUs);
        }
    }

    /** Immutable single TileEntity timing sample. */
    public static final class Sample {

        private final String kind;
        private final int dim;
        private final int x;
        private final int y;
        private final int z;
        private final double timingUs;
        private final String rawTiming;

        public Sample(String kind, int dim, int x, int y, int z, double timingUs) {
            this(kind, dim, x, y, z, timingUs, null);
        }

        public Sample(String kind, int dim, int x, int y, int z, double timingUs, String rawTiming) {
            this.kind = (kind == null || kind.isEmpty()) ? "unknown" : kind;
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
            this.timingUs = sanitizeTiming(timingUs);
            this.rawTiming = rawTiming;
        }

        public String kind() {
            return kind;
        }

        public int dim() {
            return dim;
        }

        public int x() {
            return x;
        }

        public int y() {
            return y;
        }

        public int z() {
            return z;
        }

        public double timingUs() {
            return timingUs;
        }

        public String rawTiming() {
            return rawTiming;
        }

        String displayTiming() {
            if (rawTiming != null && !rawTiming.isEmpty()) {
                return rawTiming;
            }
            return String.format(Locale.ROOT, "%.2fus", Double.valueOf(timingUs));
        }
    }

    /** Immutable per-kind aggregated timing statistics. */
    public static final class KindStats {

        private final String kind;
        private final int count;
        private final double sumUs;
        private final double avgUs;
        private final double maxUs;

        public KindStats(String kind, int count, double sumUs, double avgUs, double maxUs) {
            this.kind = (kind == null || kind.isEmpty()) ? "unknown" : kind;
            this.count = Math.max(0, count);
            this.sumUs = sanitizeTiming(sumUs);
            this.avgUs = sanitizeTiming(avgUs);
            this.maxUs = sanitizeTiming(maxUs);
        }

        public String kind() {
            return kind;
        }

        public int count() {
            return count;
        }

        public double sumUs() {
            return sumUs;
        }

        public double avgUs() {
            return avgUs;
        }

        public double maxUs() {
            return maxUs;
        }
    }

    /** Immutable per-dimension aggregated timing statistics. */
    public static final class DimensionStats {

        private final int dim;
        private final boolean testDimension;
        private final int count;
        private final double sumUs;
        private final double avgUs;
        private final double maxUs;

        public DimensionStats(int dim, boolean testDimension, int count, double sumUs, double avgUs, double maxUs) {
            this.dim = dim;
            this.testDimension = testDimension;
            this.count = Math.max(0, count);
            this.sumUs = sanitizeTiming(sumUs);
            this.avgUs = sanitizeTiming(avgUs);
            this.maxUs = sanitizeTiming(maxUs);
        }

        public int dim() {
            return dim;
        }

        public boolean isTestDimension() {
            return testDimension;
        }

        public int count() {
            return count;
        }

        public double sumUs() {
            return sumUs;
        }

        public double avgUs() {
            return avgUs;
        }

        public double maxUs() {
            return maxUs;
        }
    }

    /** Immutable OPIS profiling snapshot. */
    public static final class Snapshot {

        private final boolean available;
        private final String status;
        private final String teCommandOutput;
        private final int totalSamples;
        private final double totalUs;
        private final Map<String, KindStats> byKind;
        private final List<Sample> topN;
        private final Set<Integer> testDimensions;
        private final double testDimUs;
        private final double ambientDimUs;
        private final Map<Integer, DimensionStats> byDimension;
        private final String summaryLine;

        Snapshot(boolean available, String status, String teCommandOutput, int totalSamples, double totalUs,
            Map<String, KindStats> byKind, List<Sample> topN, Set<Integer> testDimensions, double testDimUs,
            double ambientDimUs, Map<Integer, DimensionStats> byDimension) {
            this.available = available;
            this.status = status;
            this.teCommandOutput = teCommandOutput;
            this.totalSamples = totalSamples;
            this.totalUs = sanitizeTiming(totalUs);
            this.byKind = byKind;
            this.topN = topN;
            this.testDimensions = testDimensions;
            this.testDimUs = sanitizeTiming(testDimUs);
            this.ambientDimUs = sanitizeTiming(ambientDimUs);
            this.byDimension = byDimension;
            this.summaryLine = buildSummaryLine(available, status, byKind, topN);
        }

        public boolean available() {
            return available;
        }

        public String status() {
            return status;
        }

        public String teCommandOutput() {
            return teCommandOutput;
        }

        public int totalSamples() {
            return totalSamples;
        }

        public double totalUs() {
            return totalUs;
        }

        public Map<String, KindStats> byKind() {
            return byKind;
        }

        public List<Sample> topN() {
            return topN;
        }

        public Set<Integer> testDimensions() {
            return testDimensions;
        }

        public double testDimUs() {
            return testDimUs;
        }

        public double ambientDimUs() {
            return ambientDimUs;
        }

        public Map<Integer, DimensionStats> byDimension() {
            return byDimension;
        }

        public String summaryLine() {
            return summaryLine;
        }

        /** Serializes this snapshot to a deterministic JSON object string (100% backward-compatible fields). */
        public String toJson() {
            JsonObject root = new JsonObject();
            root.addProperty("available", Boolean.valueOf(available));
            root.addProperty("status", status);
            root.addProperty("teCommandOutput", teCommandOutput);
            root.addProperty("summaryLine", summaryLine);
            root.addProperty("totalSamples", Integer.valueOf(totalSamples));
            root.addProperty("totalUs", Double.valueOf(totalUs));

            JsonArray testDimsArray = new JsonArray();
            for (Integer dim : testDimensions) {
                testDimsArray.add(new com.google.gson.JsonPrimitive(dim));
            }
            root.add("testDimensions", testDimsArray);
            root.addProperty("testDimUs", Double.valueOf(testDimUs));
            root.addProperty("ambientDimUs", Double.valueOf(ambientDimUs));

            JsonObject byDimJson = new JsonObject();
            for (Map.Entry<Integer, DimensionStats> entry : byDimension.entrySet()) {
                DimensionStats ds = entry.getValue();
                JsonObject dimObj = new JsonObject();
                dimObj.addProperty("dim", Integer.valueOf(ds.dim));
                dimObj.addProperty("testDimension", Boolean.valueOf(ds.testDimension));
                dimObj.addProperty("count", Integer.valueOf(ds.count));
                dimObj.addProperty("sumUs", Double.valueOf(ds.sumUs));
                dimObj.addProperty("avgUs", Double.valueOf(ds.avgUs));
                dimObj.addProperty("maxUs", Double.valueOf(ds.maxUs));
                byDimJson.add(String.valueOf(ds.dim), dimObj);
            }
            root.add("byDimension", byDimJson);

            JsonObject byKindJson = new JsonObject();
            for (Map.Entry<String, KindStats> entry : byKind.entrySet()) {
                KindStats ks = entry.getValue();
                JsonObject kindObj = new JsonObject();
                kindObj.addProperty("count", Integer.valueOf(ks.count));
                kindObj.addProperty("sumUs", Double.valueOf(ks.sumUs));
                kindObj.addProperty("avgUs", Double.valueOf(ks.avgUs));
                kindObj.addProperty("maxUs", Double.valueOf(ks.maxUs));
                byKindJson.add(entry.getKey(), kindObj);
            }
            root.add("byKind", byKindJson);

            JsonArray topArray = new JsonArray();
            for (Sample s : topN) {
                JsonObject sampleObj = new JsonObject();
                sampleObj.addProperty("kind", s.kind);
                sampleObj.addProperty("dim", Integer.valueOf(s.dim));
                sampleObj.addProperty("x", Integer.valueOf(s.x));
                sampleObj.addProperty("y", Integer.valueOf(s.y));
                sampleObj.addProperty("z", Integer.valueOf(s.z));
                sampleObj.addProperty("timingUs", Double.valueOf(s.timingUs));
                if (s.rawTiming != null && !s.rawTiming.isEmpty()) {
                    sampleObj.addProperty("rawTiming", s.rawTiming);
                }
                topArray.add(sampleObj);
            }
            root.add("topN", topArray);
            return root.toString();
        }

        private static String buildSummaryLine(boolean available, String status, Map<String, KindStats> byKind,
            List<Sample> topN) {
            if (!available) {
                return "opis_unavailable(" + status + ")";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("byKind={");
            for (KindStats ks : byKind.values()) {
                sb.append(
                    String.format(
                        Locale.ROOT,
                        "%s:[n=%d,sum=%.2f,avg=%.2f,max=%.2f]; ",
                        ks.kind,
                        Integer.valueOf(ks.count),
                        Double.valueOf(ks.sumUs),
                        Double.valueOf(ks.avgUs),
                        Double.valueOf(ks.maxUs)));
            }
            sb.append("} topN=[");
            for (int i = 0; i < topN.size(); i++) {
                if (i > 0) sb.append(", ");
                Sample s = topN.get(i);
                sb.append(
                    String.format(
                        Locale.ROOT,
                        "%s@(d%d,%d,%d,%d)=%s",
                        s.kind,
                        Integer.valueOf(s.dim),
                        Integer.valueOf(s.x),
                        Integer.valueOf(s.y),
                        Integer.valueOf(s.z),
                        s.displayTiming()));
            }
            sb.append("]");
            return sb.toString();
        }
    }
}

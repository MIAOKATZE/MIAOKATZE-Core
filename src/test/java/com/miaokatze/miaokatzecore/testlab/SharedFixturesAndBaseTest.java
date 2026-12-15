// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miaokatze.miaokatzecore.api.testlab.LabCase;
import com.miaokatze.miaokatzecore.api.testlab.LabModule;
import com.miaokatze.miaokatzecore.api.testlab.LabRegistry;
import com.miaokatze.miaokatzecore.testlab.base.DimensionSnapshot;
import com.miaokatze.miaokatzecore.testlab.base.PlayerAccessPolicy;
import com.miaokatze.miaokatzecore.testlab.base.TestLabDimensionBase;
import com.miaokatze.miaokatzecore.testlab.base.TestLabWorldProviderBase;
import com.miaokatze.miaokatzecore.testlab.fixtures.FakePlayer;
import com.miaokatze.miaokatzecore.testlab.fixtures.FakeServerWorld;
import com.miaokatze.miaokatzecore.testlab.fixtures.FakeTileEntity;
import com.miaokatze.miaokatzecore.testlab.fixtures.NbtFixtures;

/**
 * Offline headless JUnit 5 tests for shared testlab fixtures and probe base classes.
 */
public final class SharedFixturesAndBaseTest {

    @AfterEach
    void cleanupRegistry() {
        LabRegistry.clear();
    }

    @Test
    void nbtFixturesFluentBuilderAndRoundTrip() {
        UUID id = UUID.fromString("12345678-1234-5678-9abc-def012345678");
        NBTTagCompound nested = NbtFixtures.compound()
            .putString("kind", "hatch")
            .putInt("tier", 5)
            .build();
        NBTTagList tags = NbtFixtures.listOf(nested);
        NbtFixtures.CompoundBuilder builder = NbtFixtures.compound()
            .putInt("count", 42)
            .putLong("energy", 9876543210L)
            .putString("name", "probe-machine")
            .putBoolean("active", true)
            .putUuid("owner", id)
            .putTag("nested", nested)
            .putList("items", tags)
            .putList("labels", NbtFixtures.listOfStrings("alpha", "beta"));

        NBTTagCompound built = builder.build();
        // Subsequent mutation must not affect the previously built defensive copy.
        builder.putInt("count", 99);
        assertEquals(42, built.getInteger("count"));

        NBTTagCompound decoded = NbtFixtures.roundTrip(built);
        assertEquals(42, decoded.getInteger("count"));
        assertEquals(9876543210L, decoded.getLong("energy"));
        assertEquals("probe-machine", decoded.getString("name"));
        assertTrue(decoded.getBoolean("active"));
        assertEquals(id.getMostSignificantBits(), decoded.getLong("ownerMost"));
        assertEquals(id.getLeastSignificantBits(), decoded.getLong("ownerLeast"));
        assertEquals(
            "hatch",
            decoded.getCompoundTag("nested")
                .getString("kind"));
        assertEquals(
            1,
            decoded.getTagList("items", 10)
                .tagCount());
        assertEquals(
            "beta",
            decoded.getTagList("labels", 8)
                .getStringTagAt(1));
    }

    @Test
    void fakeServerWorldAndTileEntityOfflineCoordinatesAndNbt() {
        FakeServerWorld world = FakeServerWorld.create(-77);
        assertFalse(world.isRemote);
        assertEquals(-77, world.dimensionId());
        assertTrue(world.isAirBlock(10, 64, -5));

        Block dummyBlock = FakeServerWorld.allocateOffline(Block.class);
        assertTrue(world.setBlock(10, 64, -5, dummyBlock, 7, 3));
        assertSame(dummyBlock, world.getBlock(10, 64, -5));
        assertEquals(7, world.getBlockMetadata(10, 64, -5));
        assertFalse(world.isAirBlock(10, 64, -5));
        assertEquals(1, world.blockCount());

        FakeTileEntity te = FakeTileEntity.create(world, 10, 64, -5);
        te.payload()
            .setString("mode", "benchmark");
        te.payload()
            .setInteger("eu", 2048);
        assertSame(te, world.getTileEntity(10, 64, -5));
        assertSame(world, te.getWorldObj());
        assertEquals(1, world.tileEntityCount());

        te.markDirty();
        te.updateEntity();
        assertEquals(1, te.getDirtyCount());
        assertEquals(1, world.dirtyCount());
        assertEquals(1, te.getTickCount());

        FakeTileEntity restored = te.roundTripNbt();
        assertEquals(FakeTileEntity.DEFAULT_MAPPING_ID, restored.getMappingId());
        assertEquals(10, restored.xCoord);
        assertEquals(64, restored.yCoord);
        assertEquals(-5, restored.zCoord);
        assertEquals(
            "benchmark",
            restored.payload()
                .getString("mode"));
        assertEquals(
            2048,
            restored.payload()
                .getInteger("eu"));

        world.advanceTicks(20L);
        assertEquals(20L, world.getTotalWorldTime());
        assertEquals(20L, world.getWorldTime());

        assertTrue(world.setBlockToAir(10, 64, -5));
        assertTrue(world.isAirBlock(10, 64, -5));
        assertNull(world.getTileEntity(10, 64, -5));
        assertTrue(te.isInvalid());
    }

    @Test
    void fakePlayerIdentityCommandSenderAndInventory() {
        FakeServerWorld world = FakeServerWorld.create(42);
        FakePlayer player = FakePlayer.create("LabTester")
            .withWorld(world)
            .withPosition(12.75, 65.0, -3.25)
            .withOpLevel(2);

        assertEquals("LabTester", player.getName());
        assertEquals("LabTester", player.getCommandSenderName());
        assertNotNull(player.getUuid());
        assertEquals(
            player.getUuid(),
            player.getGameProfile()
                .getId());
        assertTrue(player.isOp());
        assertTrue(player.canCommandSenderUseCommand(2, "miaotest"));
        assertFalse(player.canCommandSenderUseCommand(3, "stop"));
        assertSame(world, player.getEntityWorld());
        ChunkCoordinates coords = player.getPlayerCoordinates();
        assertEquals(12, coords.posX);
        assertEquals(65, coords.posY);
        assertEquals(-4, coords.posZ);

        player.addChatMessage(new ChatComponentText("[MIAO-TESTLAB] ok"));
        assertEquals("[MIAO-TESTLAB] ok", player.getLastChatMessage());
        assertEquals(
            1,
            player.getChatMessages()
                .size());

        ItemStack stackA = FakeServerWorld.allocateOffline(ItemStack.class);
        ItemStack stackB = FakeServerWorld.allocateOffline(ItemStack.class);
        assertEquals(0, player.addToInventory(stackA));
        player.setSlot(5, stackB)
            .setSelectedSlot(5);
        assertSame(stackB, player.getHeldItem());
        assertEquals(2, player.countNonEmptySlots());
        assertEquals(1, player.findFirstEmptySlot());

        assertSame(stackB, player.clearSlot(5));
        assertNull(player.getHeldItem());
        player.clearInventory();
        assertEquals(0, player.countNonEmptySlots());
    }

    @Test
    void testLabDimensionBaseRegistrationConflictAndOwnership() {
        InMemoryDimensionBridge bridge = new InMemoryDimensionBridge();
        TestLabDimensionBase dim = new TestLabDimensionBase(
            -900,
            SampleWorldProvider.class,
            false,
            "SAMPLE-LAB",
            bridge);

        assertFalse(dim.register(false));
        assertEquals("disabled", dim.problem());
        assertFalse(dim.isRegistered());

        assertTrue(dim.register(true));
        assertTrue(dim.isRegistered());
        assertNull(dim.problem());
        // Idempotent repeat registration succeeds.
        assertTrue(dim.register(true));

        // Conflict on an already-registered dimension ID is rejected safely.
        TestLabDimensionBase conflicting = new TestLabDimensionBase(
            -900,
            SampleWorldProvider.class,
            false,
            "CONFLICT-LAB",
            bridge);
        assertFalse(conflicting.register(true));
        assertFalse(conflicting.isRegistered());
        assertNotNull(conflicting.problem());
        assertTrue(
            conflicting.problem()
                .contains("-900"));

        SampleWorldProvider provider = new SampleWorldProvider();
        provider.dimensionId = -900;
        FakeServerWorld labWorld = FakeServerWorld.create(provider);
        FakeServerWorld foreignWorld = FakeServerWorld.create(-901);

        assertTrue(dim.isLab(labWorld));
        assertFalse(dim.isLab(foreignWorld));
        // Exact ownership requires matching the DimensionManager-registered WorldServer instance.
        assertFalse(dim.ownsWorld(labWorld));

        WorldServer fakeServerInstance = FakeServerWorld.allocateOffline(WorldServer.class);
        bindProvider(fakeServerInstance, provider);
        bridge.worlds.put(Integer.valueOf(-900), fakeServerInstance);
        assertTrue(dim.ownsWorld(fakeServerInstance));
        assertSame(fakeServerInstance, dim.world());
    }

    @Test
    void testLabWorldProviderBaseWeatherDaylightAndVoidSpawns() {
        SampleWorldProvider provider = new SampleWorldProvider();
        FakeServerWorld world = FakeServerWorld.create(provider);

        assertEquals("Sample TestLab", provider.getDimensionName());
        assertEquals("SAMPLE-TESTLAB", provider.getSaveFolder());
        assertFalse(provider.canRespawnHere());
        assertFalse(provider.canDoLightning(null));
        assertFalse(provider.canDoRainSnowIce(null));
        provider.updateWeather();
        provider.resetRainAndThunder();

        // Fixed celestial angle by default.
        assertEquals(0.0F, provider.calculateCelestialAngle(12000L, 0.5F), 0.0001F);
        provider.setFixedCelestialAngle(Float.valueOf(0.25F));
        assertEquals(0.25F, provider.calculateCelestialAngle(0L, 0.0F), 0.0001F);
        provider.setFixedCelestialAngle(null);
        assertNotEquals(0.25F, provider.calculateCelestialAngle(6000L, 0.0F));

        provider.setSpawnCoordinates(8, 70, -8);
        ChunkCoordinates spawn = provider.getSpawnPoint();
        assertEquals(8, spawn.posX);
        assertEquals(70, spawn.posY);
        assertEquals(-8, spawn.posZ);

        IChunkProvider chunkProvider = provider.createChunkGenerator();
        assertTrue(chunkProvider instanceof TestLabWorldProviderBase.VoidChunkProvider);
        assertTrue(chunkProvider.chunkExists(0, 0));
        assertTrue(
            chunkProvider.getPossibleCreatures(EnumCreatureType.monster, 0, 64, 0)
                .isEmpty());
        assertEquals("Sample TestLab void", chunkProvider.makeString());
        assertSame(world, provider.worldObj);
    }

    @Test
    void dimensionSnapshotPlayerAccessPolicyAndMiaoTestHandshake(@TempDir java.nio.file.Path tempDir) {
        UUID probeUuid = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID allowedUuid = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID strangerUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
        Set<UUID> allowlist = Collections.singleton(allowedUuid);

        assertFalse(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.DENY_ALL_REAL, probeUuid, true, allowlist, probeUuid));
        assertFalse(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.DENY_ALL_REAL, allowedUuid, true, allowlist, probeUuid));

        assertTrue(
            LabWorldPolicy
                .isPlayerAllowed(PlayerAccessPolicy.ALLOWLIST_ONLY, allowedUuid, false, allowlist, probeUuid));
        assertFalse(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.ALLOWLIST_ONLY, probeUuid, true, allowlist, probeUuid));

        // ALLOW_PROBES recognizes probe actor UUID in managed saves, and falls back to allowlist/deny in non-managed
        // saves
        assertTrue(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.ALLOW_PROBES, probeUuid, true, allowlist, probeUuid));
        assertFalse(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.ALLOW_PROBES, probeUuid, false, allowlist, probeUuid));
        assertTrue(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.ALLOW_PROBES, allowedUuid, false, allowlist, probeUuid));
        assertFalse(
            LabWorldPolicy.isPlayerAllowed(PlayerAccessPolicy.ALLOW_PROBES, strangerUuid, true, allowlist, probeUuid));

        DimensionSnapshot dimSnap = DimensionSnapshot.builder()
            .dimensionId(-777)
            .providerId(-778)
            .saveFolder("DIM_TEST_777")
            .registered(true)
            .loaded(true)
            .accessPolicy(PlayerAccessPolicy.ALLOW_PROBES)
            .spawnPos(4, 65, -4)
            .activeTickets(2)
            .cleanupPending(false)
            .enterCommand("/miaotest dim_mod enter")
            .build();
        Map<String, Object> dimMap = dimSnap.toMap();
        assertEquals(-777, ((Integer) dimMap.get("dimensionId")).intValue());
        assertEquals(-778, ((Integer) dimMap.get("providerId")).intValue());
        assertEquals("DIM_TEST_777", dimMap.get("saveFolder"));
        assertEquals("ALLOW_PROBES", dimMap.get("accessPolicy"));
        assertEquals(Boolean.TRUE, dimMap.get("allowsRealPlayer"));
        assertEquals(2, ((Integer) dimMap.get("activeTickets")).intValue());
        assertEquals("/miaotest dim_mod enter", dimMap.get("enterCommand"));

        LabRegistry.register(new StubModule("dim_mod", dimMap));
        assertEquals(PlayerAccessPolicy.ALLOW_PROBES, LabWorldPolicy.resolveAccessPolicy(LabRegistry.find("dim_mod")));

        MiaoTestCommand command = new MiaoTestCommand(tempDir.resolve("receipts"));
        FakePlayer op = FakePlayer.create("OpRunner")
            .withOpLevel(2);

        command.processCommand(op, new String[] { "dim_mod", "status" });
        JsonObject single = new JsonParser().parse(
            op.getLastChatMessage()
                .substring("[MIAO-TESTLAB] ".length()))
            .getAsJsonObject();
        assertTrue(single.has("dimInfo"));
        assertEquals(
            -777,
            single.getAsJsonObject("dimInfo")
                .get("dimensionId")
                .getAsInt());

        command.processCommand(op, new String[] { "*", "status" });
        JsonObject wildcard = new JsonParser().parse(
            op.getLastChatMessage()
                .substring("[MIAO-TESTLAB] ".length()))
            .getAsJsonObject();
        assertTrue(wildcard.has("dimensions"));
        assertEquals(
            -777,
            wildcard.getAsJsonObject("dimensions")
                .getAsJsonObject("dim_mod")
                .get("dimensionId")
                .getAsInt());
        assertEquals(
            -778,
            wildcard.getAsJsonObject("snapshot")
                .getAsJsonObject("dimensions")
                .getAsJsonObject("dim_mod")
                .get("providerId")
                .getAsInt());
    }

    @Test
    void testLabWorldProviderBaseNewHooks() {
        HookedWorldProvider provider = new HookedWorldProvider();
        provider.dimensionId = -42;
        assertEquals("DIM-42", provider.getSaveFolder());
        ChunkCoordinates portal = provider.getEntrancePortalLocation();
        assertNotNull(portal);
        assertEquals(12, portal.posX);
        assertEquals(80, portal.posY);
        assertEquals(-6, portal.posZ);
        TestLabWorldProviderBase.VoidChunkProvider generator = (TestLabWorldProviderBase.VoidChunkProvider) provider
            .createChunkGenerator();
        assertTrue(generator.initializesBiomes());
    }

    private static void bindProvider(World world, WorldProvider provider) {
        try {
            java.lang.reflect.Field field = World.class.getDeclaredField("provider");
            field.setAccessible(true);
            field.set(world, provider);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static final class SampleWorldProvider extends TestLabWorldProviderBase {

        @Override
        public String getDimensionName() {
            return "Sample TestLab";
        }

        @Override
        public String getSaveFolder() {
            return "SAMPLE-TESTLAB";
        }
    }

    private static final class HookedWorldProvider extends TestLabWorldProviderBase {

        @Override
        public String getDimensionName() {
            return "Hooked TestLab";
        }

        @Override
        protected boolean initializeVoidBiomes() {
            return true;
        }

        @Override
        protected float defaultRainfall() {
            return 0.25F;
        }

        @Override
        protected ChunkCoordinates entrancePortalLocation() {
            return new ChunkCoordinates(12, 80, -6);
        }
    }

    private static final class InMemoryDimensionBridge implements TestLabDimensionBase.DimensionBridge {

        final Map<Integer, Class<? extends WorldProvider>> providers = new HashMap<Integer, Class<? extends WorldProvider>>();
        final Map<Integer, Integer> dimensions = new HashMap<Integer, Integer>();
        final Map<Integer, WorldServer> worlds = new HashMap<Integer, WorldServer>();

        @Override
        public boolean isDimensionRegistered(int dimensionId) {
            return dimensions.containsKey(Integer.valueOf(dimensionId));
        }

        @Override
        public boolean registerProviderType(int providerId, Class<? extends WorldProvider> providerClass,
            boolean keepLoaded) {
            Integer key = Integer.valueOf(providerId);
            if (providers.containsKey(key)) return false;
            providers.put(key, providerClass);
            return true;
        }

        @Override
        public void unregisterProviderType(int providerId) {
            providers.remove(Integer.valueOf(providerId));
        }

        @Override
        public void registerDimension(int dimensionId, int providerId) {
            dimensions.put(Integer.valueOf(dimensionId), Integer.valueOf(providerId));
        }

        @Override
        public void unregisterDimension(int dimensionId) {
            dimensions.remove(Integer.valueOf(dimensionId));
        }

        @Override
        public int getProviderType(int dimensionId) {
            Integer type = dimensions.get(Integer.valueOf(dimensionId));
            if (type == null) throw new IllegalArgumentException("Unregistered dimension: " + dimensionId);
            return type.intValue();
        }

        @Override
        public WorldServer getWorld(int dimensionId) {
            return worlds.get(Integer.valueOf(dimensionId));
        }

        @Override
        public void initDimension(int dimensionId) {}
    }

    private static final class StubModule implements LabModule {

        private final String id;
        private final Map<String, Object> dimInfo;

        StubModule(String id, Map<String, Object> dimInfo) {
            this.id = id;
            this.dimInfo = dimInfo;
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
        public Map<String, Object> snapshot() {
            return Collections.<String, Object>singletonMap("state", "IDLE");
        }

        @Override
        public Map<String, Object> dimensionInfo() {
            return dimInfo;
        }

        @Override
        public boolean ownsWorld(World world) {
            return false;
        }
    }
}

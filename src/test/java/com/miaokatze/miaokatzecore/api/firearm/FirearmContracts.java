// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderFlat;
import net.minecraft.world.storage.ISaveHandler;

import com.miaokatze.miaokatzecore.ForgeServerFixture;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.DummyModContainer;
import cpw.mods.fml.common.LoadController;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;
import cpw.mods.fml.common.ModMetadata;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Two independent providers exercising native registration, use packets' item entry point, inventory and ray tracing.
 */
public final class FirearmContracts {

    public static void main(String[] args) throws Exception {
        if (!ForgeServerFixture.bootstrap(FirearmContracts.class, args)) return;
        LoadController controller = new LoadController(Loader.instance());
        set(Loader.instance(), "modController", controller);
        set(controller, "state", LoaderState.PREINITIALIZATION);
        Firearms kit = register(controller, "first");
        Firearms other = register(controller, "second");
        assertThrows(
            IllegalStateException.class,
            () -> Firearms.builder("first")
                .ammo("extra")
                .register());
        assertThrows(
            IllegalArgumentException.class,
            () -> Firearms.builder("second")
                .ammo("extra")
                .ammo("round")
                .register());
        assertThrows(
            IllegalArgumentException.class,
            () -> Firearms.builder("second")
                .ammo("extra")
                .gun("bad", "extra", 5, 60, 10, 12)
                .attachment("huge", "slot", 1, Float.MAX_VALUE)
                .allow("bad", "huge")
                .register());
        assertNull(GameRegistry.findItem("second", "extra"));
        set(controller, "state", LoaderState.INITIALIZATION);
        assertThrows(
            IllegalStateException.class,
            () -> Firearms.builder("second")
                .ammo("extra")
                .register());

        Arena world = new Arena();
        Player user = new Player(world, "user", 4.5);
        Player near = new Player(world, "near", 10.5);
        Player far = new Player(world, "far", 14.5);
        world.getChunkFromBlockCoords(4, 10)
            .addEntity(near);
        world.getChunkFromBlockCoords(4, 14)
            .addEntity(far);
        user.inventory.currentItem = 8;
        ItemStack[] slots = user.inventory.mainInventory;
        slots[8] = new ItemStack(kit.item("carbine"));
        slots[0] = new ItemStack(other.item("barrel"));
        slots[1] = new ItemStack(other.item("round"), 10);
        user.use(1, true);
        user.use(2, false);
        assertEquals(0, kit.loaded(slots[8]));
        assertSame(other.item("barrel"), slots[0].getItem());

        slots[0] = new ItemStack(kit.item("barrel")).setStackDisplayName("serial-1");
        slots[2] = new ItemStack(kit.item("round"), 2);
        slots[3] = new ItemStack(kit.item("round"), 7);
        user.openContainer.detectAndSendChanges();
        world.isRemote = true;
        user.use(3, true);
        user.use(4, false);
        assertEquals(0, kit.loaded(slots[8]));
        assertSame(kit.item("barrel"), slots[0].getItem());
        world.isRemote = false;
        user.use(10, true);
        user.use(14, true);
        user.use(18, true);
        assertNull(slots[0]);
        assertNull(user.snapshot(0));
        assertEquals("barrel", kit.installed(slots[8], "muzzle"));
        user.use(20, false);
        assertEquals(10, slots[1].stackSize);
        assertNull(slots[2]);
        assertEquals(3, slots[3].stackSize);
        assertNull(user.snapshot(2));
        assertEquals(3, user.snapshot(3).stackSize);
        slots[8] = ItemStack.loadItemStackFromNBT(slots[8].writeToNBT(new NBTTagCompound()));
        user.use(39, false);
        assertEquals(6, kit.loaded(slots[8]));
        user.use(40, false);
        assertEquals(9.5, near.getHealth());
        assertEquals(40, kit.actionTick(slots[8], Firearms.Action.HIT));
        assertEquals(20, far.getHealth());
        user.use(43, false);
        assertEquals(5, kit.loaded(slots[8]));
        world.setBlock(4, 65, 7, Blocks.stone);
        near.hurtResistantTime = 0;
        user.use(44, false);
        assertEquals(44, kit.actionTick(slots[8], Firearms.Action.SHOT));
        assertEquals(40, kit.actionTick(slots[8], Firearms.Action.HIT));
        assertEquals(4, kit.loaded(slots[8]));
        assertEquals(9.5, near.getHealth());
        user.use(50, true);
        assertEquals("serial-1", slots[0].getDisplayName());
        assertEquals(
            "serial-1",
            user.snapshot(0)
                .getDisplayName());
        assertEquals(5, kit.damage(slots[8]));
        world.diagonal = true;
        user.rotationYaw = -45;
        Player diagonal = new Player(world, "diagonal", 31.5);
        diagonal.setPosition(31.5, 64, 31.5);
        world.getChunkFromBlockCoords(31, 31)
            .addEntity(diagonal);
        user.use(60, false);
        assertEquals(15, diagonal.getHealth());
        automaticSupply(world, kit);
        scripted(world, kit);
        System.out.println("FirearmContracts PASS");
    }

    private static void scripted(Arena world, Firearms kit) {
        Player user = new Player(world, "script", 4);
        ItemStack gun = kit.stack("compact");
        user.inventory.mainInventory[0] = gun;
        user.inventory.mainInventory[1] = new ItemStack(kit.item("compact_round"), 9);
        assertEquals(-1, kit.actionTick(gun, Firearms.Action.SHOT));
        user.use(200, false);
        assertEquals(200, kit.actionTick(gun, Firearms.Action.RELOAD));
        assertEquals(7, kit.loaded(gun));
        assertEquals(2, kit.reserve(gun, user.inventory));
        user.use(228, false);
        assertEquals(7, kit.loaded(gun));
        user.use(229, false);
        assertEquals(6, kit.loaded(gun));
        assertEquals(229, kit.actionTick(gun, Firearms.Action.SHOT));
    }

    private static void automaticSupply(Arena world, Firearms kit) {
        Player user = new Player(world, "automatic", 3.5);
        ItemStack[] slots = user.inventory.mainInventory;
        ItemStack gun = kit.stack("sprayer");
        slots[0] = gun;
        slots[1] = new ItemStack(Items.dye, 32, 4);
        slots[2] = kit.stack("pigment");
        slots[2].setItemDamage(7);
        slots[3] = kit.stack("pigment");
        slots[3].stackSize = 29;
        assertEquals(4, slots[3].getItemDamage());
        assertSame(Items.dye, kit.item("pigment"));
        assertEquals(29, kit.reserve(gun, user.inventory));
        user.use(100, false);
        assertEquals(24, kit.loaded(gun));
        assertEquals(32, slots[1].stackSize);
        assertEquals(1, slots[2].stackSize);
        assertEquals(5, slots[3].stackSize);
        assertEquals(5, kit.reserve(gun, user.inventory));
        for (int tick = 101; tick < 152; tick++) {
            world.getWorldInfo()
                .incrementTotalWorldTime(tick);
            gun.getItem()
                .onUsingTick(gun, user, 72000 + 100 - tick);
            gun.getItem()
                .onUsingTick(gun, user, 72000 + 100 - tick);
            int shots = tick < 120 ? 0 : 1 + (tick - 120) * 5 / 8;
            assertEquals(24 - shots, kit.loaded(gun));
        }
        user.stopUsingItem();
        assertFalse(user.isUsingItem());
        world.getWorldInfo()
            .incrementTotalWorldTime(160);
        gun.getItem()
            .onUsingTick(gun, user, 71940);
        assertEquals(4, kit.loaded(gun));
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass()
            .getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Firearms register(LoadController controller, String owner) throws Exception {
        ModMetadata data = new ModMetadata();
        data.modId = owner;
        set(controller, "activeContainer", new DummyModContainer(data));
        Firearms.Builder builder = Firearms.builder(owner);
        if (owner.equals("first")) {
            assertThrows(IllegalArgumentException.class, () -> builder.standard("missing"));
            assertThrows(IllegalArgumentException.class, () -> builder.standard("duplicated"));
            assertThrows(IllegalArgumentException.class, () -> builder.standard("traversal"));
            builder.standard("compact");
        }
        Firearms kit = builder.ammo("round")
            .ammo("pigment", new ItemStack(Items.dye, 8, 4).setStackDisplayName("sample"))
            .gun("sprayer", "pigment", 24, 750, 1, 5)
            .automatic("sprayer")
            .attachment("barrel", "muzzle", 2, 1.5)
            .gun("carbine", "round", 6, 300, 5, 40)
            .allow("carbine", "barrel")
            .register();
        assertSame(kit.item("carbine"), GameRegistry.findItem(owner, "carbine"));
        assertNull(GameRegistry.findItem(owner, "pigment"));
        assertEquals(1, kit.stack("pigment").stackSize);
        return kit;
    }

    private static final class Arena extends World {

        boolean diagonal;

        Arena() {
            super(
                (ISaveHandler) Proxy.newProxyInstance(
                    Arena.class.getClassLoader(),
                    new Class<?>[] { ISaveHandler.class },
                    (proxy, method, args) -> null),
                "offline",
                new WorldSettings(42L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT),
                new WorldProviderSurface(),
                new Profiler());
        }

        protected int func_152379_p() {
            return 0;
        }

        public Entity getEntityByID(int id) {
            return null;
        }

        protected IChunkProvider createChunkProvider() {
            return new ChunkProviderFlat(this, 42L, false, null) {

                final Map<Long, Chunk> chunks = new HashMap<>();

                public boolean chunkExists(int x, int z) {
                    return diagonal ? x != 0 || z != 2 : z != 1;
                }

                public Chunk provideChunk(int x, int z) {
                    if (!chunkExists(x, z)) throw new AssertionError("Loaded missing chunk");
                    return chunks
                        .computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), k -> new Chunk(Arena.this, x, z));
                }
            };
        }
    }

    private static final class Player extends EntityPlayer {

        Player(Arena world, String name, double z) {
            super(world, new GameProfile(UUID.randomUUID(), name));
            yOffset = 0;
            setPositionAndRotation(4.5, 64, z, 0, 0);
        }

        ItemStack snapshot(int index) {
            int slot = openContainer.getSlotFromInventory(inventory, index).slotNumber;
            return openContainer.inventoryItemStacks.get(slot);
        }

        void use(long tick, boolean sneak) {
            worldObj.getWorldInfo()
                .incrementTotalWorldTime(tick);
            setSneaking(sneak);
            getHeldItem().useItemRightClick(worldObj, this);
        }

        public float getDefaultEyeHeight() {
            return 1.62F;
        }

        public void addChatMessage(IChatComponent message) {}

        public boolean canCommandSenderUseCommand(int level, String command) {
            return false;
        }

        public ChunkCoordinates getPlayerCoordinates() {
            return new ChunkCoordinates((int) posX, (int) posY, (int) posZ);
        }
    }
}

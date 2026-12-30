// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityCow;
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
import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;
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
        // Forge injects event constructors before the loader resolves any FML event classes.
        if (!ForgeServerFixture.bootstrap(
            FirearmContracts.class,
            args,
            "cpw.mods.fml.common.asm.transformers.EventSubscriptionTransformer")) return;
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

        mobActions(kit, other);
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
        Player defaults = new Player(world, "defaults", 4);
        ItemStack gun = other.stack("defaults");
        defaults.inventory.mainInventory[0] = gun;
        defaults.input(290, Button.PRESS, Button.RELEASE);
        assertEquals(290, other.actionTick(gun, Firearms.Action.DRY));
        defaults.inventory.mainInventory[1] = other.stack("defaults_round");
        defaults.input(291, Button.RELOAD);
        assertEquals(291, other.actionTick(gun, Firearms.Action.RELOAD));
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .post(new cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent(defaults));
        assertEquals(-1, other.actionTick(gun, Firearms.Action.RELOAD));
        fps(world, kit);
        feed(world, kit);
        enchantedShots(kit);
        System.out.println("FirearmContracts PASS");
    }

    private static void enchantedShots(Firearms kit) throws Exception {
        // This server fixture has no GT startup or book registry. Use isolated native enchantment slots.
        for (int i = 240; i <= 243; i++) assertNull(Enchantment.enchantmentsList[i]);
        try {
            FirearmEnchantments.piercing = new FirearmEnchantments(240, "piercing");
            FirearmEnchantments.incendiary = new FirearmEnchantments(241, "incendiary");
            FirearmEnchantments.hollowPoint = new FirearmEnchantments(242, "hollowPoint");
            FirearmEnchantments.economy = new FirearmEnchantments(243, "economy");
            enchantedPlayerShots(kit);
            enchantedMobShots(kit);
        } finally {
            for (int i = 240; i <= 243; i++) Enchantment.enchantmentsList[i] = null;
            FirearmEnchantments.piercing = FirearmEnchantments.incendiary = null;
            FirearmEnchantments.hollowPoint = FirearmEnchantments.economy = null;
        }
    }

    private static void enchantedPlayerShots(Firearms kit) {
        Arena world = new Arena();
        Player user = new Player(world, "shooter", 4.5);
        Player target = new Player(world, "target", 8.5);
        world.getChunkFromBlockCoords(4, 8)
            .addEntity(target);
        target.setCurrentItemOrArmor(3, new ItemStack(Items.diamond_chestplate));
        assertEquals(8, target.getTotalArmorValue());
        ItemStack[] slots = user.inventory.mainInventory;
        ItemStack gun = slots[0] = kit.stack("carbine");
        assertTrue(gun.isItemEnchantable());
        assertEquals(
            16,
            gun.getItem()
                .getItemEnchantability());
        assertTrue(FirearmEnchantments.piercing.canApplyAtEnchantingTable(gun));
        assertFalse(FirearmEnchantments.piercing.canApply(kit.stack("round")));
        assertFalse(FirearmEnchantments.piercing.canApply(kit.stack("barrel")));
        gun.addEnchantment(FirearmEnchantments.piercing, 2);
        gun.addEnchantment(FirearmEnchantments.economy, 5);
        slots[1] = kit.stack("round");
        user.use(1, false);
        assertNull(slots[1]);
        assertEquals(1, kit.loaded(gun));
        // Random seeds 4096 and 0 produce first rolls below and above the 50% threshold, respectively.
        world.rand.setSeed(4096);
        user.use(21, false);
        assertEquals(1, kit.loaded(gun));
        assertEquals(0, FirearmEnchantments.penetration(gun, 0), .001);
        assertEquals(7, FirearmEnchantments.penetration(gun, 5), .001);
        assertEquals(20 - 5.5 * (25 - 8) / 25, target.getHealth(), .001);
        world.rand.setSeed(0);
        user.use(25, false);
        assertEquals(0, kit.loaded(gun));
        world.rand.setSeed(4096);
        user.use(29, false);
        assertEquals(25, kit.actionTick(gun, Firearms.Action.SHOT));

        ItemStack feed = slots[0] = kit.stack("feed");
        feed.addEnchantment(FirearmEnchantments.incendiary, 1);
        feed.addEnchantment(FirearmEnchantments.economy, 5);
        slots[1] = kit.stack("service_round");
        target.hurtResistantTime = 0;
        user.pvp = false;
        world.rand.setSeed(4096);
        user.input(40, Button.PRESS, Button.RELEASE);
        assertEquals(40, kit.actionTick(feed, Firearms.Action.SHOT));
        assertEquals(-1, kit.actionTick(feed, Firearms.Action.HIT));
        assertFalse(target.isBurning());
        assertEquals(1, slots[1].stackSize);
        assertEquals(0, kit.loaded(feed));
        user.pvp = true;
        world.rand.setSeed(0);
        user.input(50, Button.PRESS, Button.RELEASE);
        assertEquals(50, kit.actionTick(feed, Firearms.Action.HIT));
        assertTrue(target.isBurning());
        assertNull(slots[1]);
        world.rand.setSeed(4096);
        user.input(60, Button.PRESS, Button.RELEASE);
        assertEquals(60, kit.actionTick(feed, Firearms.Action.DRY));
    }

    private static void enchantedMobShots(Firearms kit) {
        ItemStack gun = kit.stack("carbine");
        gun.addEnchantment(FirearmEnchantments.economy, 5);
        gun.addEnchantment(FirearmEnchantments.incendiary, 2);
        ItemStack reserve = kit.stack("round");
        assertFalse(
            MobFirearms.prepare(gun, reserve, 1)
                .fired());
        assertEquals(0, reserve.stackSize);
        MobFirearms.Use shot = MobFirearms.prepare(gun, null, 21, new Random(4096));
        assertEquals(1, MobFirearms.loaded(gun));
        gun.getTagCompound()
            .removeTag("ench");
        Arena world = new Arena();
        EntityCow shooter = new EntityCow(world);
        EntityCow target = new EntityCow(world);
        shooter.setPosition(4.5, 64, 4.5);
        target.setPosition(4.5, 64, 8.5);
        world.getChunkFromBlockCoords(4, 8)
            .addEntity(target);
        float health = target.getHealth();
        assertTrue(shot.apply(shooter, target, 1));
        assertEquals(health - 5.5, target.getHealth(), .001);
        assertTrue(target.isBurning());
        assertFalse(shot.apply(shooter, target, 1));

        gun.addEnchantment(FirearmEnchantments.piercing, 3);
        target.setCurrentItemOrArmor(3, new ItemStack(Items.diamond_chestplate));
        target.hurtResistantTime = 0;
        health = target.getHealth();
        assertEquals(8, target.getTotalArmorValue());
        assertEquals(0, FirearmEnchantments.penetration(gun, 0), .001);
        assertEquals(12.8, FirearmEnchantments.penetration(gun, 8), .001);
        assertTrue(
            MobFirearms.prepare(gun, null, 60)
                .apply(shooter, target, 1));
        assertEquals(health - 5.75 * (25 - 8) / 25, target.getHealth(), .001);

        ItemStack feed = kit.stack("feed");
        feed.addEnchantment(FirearmEnchantments.economy, 5);
        feed.addEnchantment(FirearmEnchantments.hollowPoint, 3);
        assertEquals(1.75 * kit.damage(kit.stack("feed")), kit.damage(feed), .001);
        ItemStack supply = kit.stack("service_round");
        assertTrue(
            MobFirearms.prepare(feed, supply, 100, new Random(4096))
                .fired());
        assertEquals(1, supply.stackSize);
        assertEquals(0, kit.loaded(feed));
        assertTrue(
            MobFirearms.prepare(feed, supply, 120, new Random(0))
                .fired());
        assertEquals(0, supply.stackSize);
        assertNull(MobFirearms.prepare(feed, supply, 140, new Random(4096)));
    }

    private static void fps(Arena world, Firearms kit) {
        Player player = new Player(world, "fps", 4);
        ItemStack gun = kit.stack("service");
        ItemStack[] slots = player.inventory.mainInventory;
        slots[0] = gun;
        slots[2] = new ItemStack(kit.item("service_round"), 11);
        slots[3] = new ItemStack(kit.item("training"), 9);
        assertEquals(FireMode.SEMI, kit.mode(gun));
        assertEquals(5, kit.capacity(gun));
        player.use(300, false);
        assertEquals(-1, kit.actionTick(gun, Firearms.Action.RELOAD));
        player.input(301, Button.PRESS, Button.RELEASE);
        assertEquals(301, kit.actionTick(gun, Firearms.Action.DRY));
        player.input(302, Button.RELOAD);
        assertEquals(302, kit.actionTick(gun, Firearms.Action.RELOAD));
        assertEquals(0, kit.loaded(gun));
        player.inventory.currentItem = 3;
        player.input(303);
        player.inventory.currentItem = 0;
        player.input(306);
        assertEquals(-1, kit.actionTick(gun, Firearms.Action.RELOAD));
        assertEquals(11, kit.reserve(gun, player.inventory));
        player.setSneaking(true);
        for (String part : new String[] { "handle", "sight", "brake", "large" }) {
            slots[1] = kit.stack(part);
            player.input(307, Button.FIT);
            assertNull(slots[1]);
        }
        assertEquals(2f, kit.zoom(gun));
        assertEquals(.65f, kit.recoil(gun));
        assertEquals(14, kit.damage(gun));
        assertEquals(7, kit.capacity(gun));
        player.input(308, Button.RELOAD);
        player.input(309, Button.PRESS, Button.RELEASE, Button.AMMO, Button.FIT);
        assertNull(slots[1]);
        player.input(312);
        assertEquals(7, kit.loaded(gun));
        assertEquals(4, kit.reserve(gun, player.inventory));
        player.input(313, Button.FIT);
        assertNull(slots[1]); // Removing the extension would silently destroy two paid rounds.
        player.setSneaking(false);
        player.input(314, Button.PRESS, Button.PRESS);
        player.input(316, Button.PRESS);
        assertEquals(6, kit.loaded(gun));
        player.input(317, Button.RELEASE, Button.AMMO, Button.MODE);
        assertEquals("service_round", kit.ammunition(gun));
        assertEquals(FireMode.AUTO, kit.mode(gun));
        player.input(318, Button.PRESS);
        player.input(319);
        player.input(320, Button.KEEP);
        player.input(321, Button.RELEASE, Button.MODE);
        assertEquals(4, kit.loaded(gun));
        assertEquals(FireMode.BURST, kit.mode(gun));
        player.input(322, Button.PRESS, Button.RELEASE);
        for (int tick = 323; tick < 330; tick++) player.input(tick);
        assertEquals(1, kit.loaded(gun));
        player.input(330, Button.PRESS, Button.RELEASE);
        player.input(332);
        assertEquals(332, kit.actionTick(gun, Firearms.Action.DRY));
        player.input(333, Button.AMMO);
        assertEquals("training", kit.ammunition(gun));
        assertEquals(9, kit.reserve(gun, player.inventory));
        player.input(334, Button.RELOAD);
        slots[3].stackSize = 2;
        player.input(338);
        assertEquals(2, kit.loaded(gun));
        assertNull(slots[3]);
        assertEquals(4, slots[2].stackSize);
        player.setSneaking(true);
        player.input(339, Button.FIT);
        assertSame(kit.item("large"), slots[1].getItem());
        assertEquals(5, kit.capacity(gun));
        assertEquals(2, kit.loaded(gun));
    }

    private static void mobActions(Firearms kit, Firearms other) {
        ItemStack gun = kit.stack("carbine");
        ItemStack reserve = new ItemStack(kit.item("round"), 10);
        assertTrue(MobFirearms.isGun(gun));
        assertEquals(40, MobFirearms.range(gun));
        assertTrue(MobFirearms.isAmmo(reserve));
        assertTrue(MobFirearms.accepts(gun, reserve));
        assertFalse(MobFirearms.accepts(gun, other.stack("round")));
        assertNull(MobFirearms.prepare(gun, other.stack("round"), 1));
        assertFalse(gun.hasTagCompound());
        assertTrue(MobFirearms.windup(gun, null, 1) < 0);
        MobFirearms.Use reload = MobFirearms.prepare(gun, reserve, 1);
        assertFalse(reload.fired());
        assertEquals(20, reload.waitTicks());
        assertEquals(4, reserve.stackSize);
        assertEquals(6, kit.loaded(gun));
        assertNull(MobFirearms.prepare(gun, null, 20));
        for (int i = 0; i < 6; i++) {
            int tick = 21 + 4 * i;
            MobFirearms.Use shot = MobFirearms.prepare(gun, null, tick);
            assertTrue(shot.fired());
            assertEquals(4, shot.waitTicks());
            assertEquals(5 - i, MobFirearms.loaded(gun));
            assertEquals(tick, kit.actionTick(gun, Firearms.Action.SHOT));
            assertNull(MobFirearms.prepare(gun, reserve, tick));
            assertEquals(4, reserve.stackSize);
        }
        assertNull(MobFirearms.prepare(gun, null, 50));
        assertFalse(
            MobFirearms.prepare(gun, reserve, 50)
                .fired());
        assertEquals(0, reserve.stackSize);
        assertEquals(4, MobFirearms.loaded(gun));

        ItemStack sample = kit.stack("pigment");
        ItemStack sprayer = kit.stack("sprayer");
        assertTrue(MobFirearms.isAmmo(sample));
        assertTrue(MobFirearms.accepts(sprayer, sample));
        assertFalse(MobFirearms.isAmmo(new ItemStack(Items.dye, 1, 4)));
        sample.setItemDamage(3);
        assertFalse(MobFirearms.accepts(sprayer, sample));
        assertNull(MobFirearms.prepare(sprayer, sample, 50));

        ItemStack direct = kit.stack("feed");
        ItemStack supply = new ItemStack(kit.item("service_round"), 3);
        assertTrue(
            MobFirearms.prepare(direct, supply, 100)
                .fired());
        assertEquals(2, supply.stackSize);
        assertEquals(0, MobFirearms.loaded(direct));
        assertNull(MobFirearms.prepare(direct, null, 500));
    }

    private static void feed(Arena world, Firearms kit) {
        Player player = new Player(world, "belt", 4);
        ItemStack gun = kit.stack("feed");
        player.inventory.mainInventory[0] = gun;
        player.inventory.mainInventory[1] = new ItemStack(kit.item("service_round"), 18);
        assertTrue(kit.allows("feed", "handle"));
        assertFalse(kit.allows("feed", "sight"));
        player.input(400, Button.RELOAD);
        assertEquals(18, kit.reserve(gun, player.inventory));
        player.input(401, Button.PRESS);
        for (int tick = 402; tick < 425; tick++) player.input(tick);
        assertEquals(12, kit.reserve(gun, player.inventory));
        assertEquals(0, kit.loaded(gun));
        player.input(425, Button.KEEP);
        assertEquals(12, kit.reserve(gun, player.inventory));
        player.input(427, Button.PRESS, Button.RELEASE);
        assertEquals(11, kit.reserve(gun, player.inventory));
        player.input(428, Button.PRESS);
        player.input(429, Button.CANCEL);
        assertEquals(11, kit.reserve(gun, player.inventory));
        player.input(430, Button.AIM);
        player.input(432, Button.PRESS, Button.RELEASE);
        assertEquals(1.125f, kit.lastSpread(gun));
        player.input(435, Button.KEEP, Button.PRESS, Button.RELEASE);
        assertEquals(.25f, kit.lastSpread(gun));
        player.input(438, Button.LOWER, Button.PRESS, Button.RELEASE);
        assertEquals(2f, kit.lastSpread(gun));
        player.input(440, Button.AIM);
        player.input(451, Button.PRESS, Button.RELEASE);
        assertEquals(2f, kit.lastSpread(gun));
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
        Firearms.Builder builder = owner.equals("second") ? MiaoGun.builder(owner)
            .standard("defaults") : Firearms.builder(owner);
        if (owner.equals("first")) {
            assertThrows(IllegalArgumentException.class, () -> builder.standard("missing"));
            assertThrows(IllegalArgumentException.class, () -> builder.standard("duplicated"));
            assertThrows(IllegalArgumentException.class, () -> builder.standard("traversal"));
            assertThrows(IllegalArgumentException.class, () -> builder.standard("badmode"));
            assertThrows(
                IllegalArgumentException.class,
                () -> MiaoGun.builder(owner)
                    .standard("badslot")
                    .register());
            assertNull(GameRegistry.findItem(owner, "badslot"));
            builder.standard("compact")
                .standard("service")
                .standard("feed");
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

        boolean pvp = true;

        Player(Arena world, String name, double z) {
            super(world, new GameProfile(UUID.randomUUID(), name));
            yOffset = 0;
            setPositionAndRotation(4.5, 64, z, 0, 0);
        }

        @Override
        public boolean canAttackPlayer(EntityPlayer other) {
            return pvp && super.canAttackPlayer(other);
        }

        ItemStack snapshot(int index) {
            int slot = openContainer.getSlotFromInventory(inventory, index).slotNumber;
            return openContainer.inventoryItemStacks.get(slot);
        }

        void input(long tick, Button... buttons) {
            worldObj.getWorldInfo()
                .incrementTotalWorldTime(tick);
            for (Button button : buttons) MiaoGun.control(this, button);
            MiaoGun.tick(this);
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

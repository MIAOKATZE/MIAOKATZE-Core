// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Vec3;

/**
 * Single trigger pulls for server-controlled living entities. The owner of the inventory selects
 * stacks, prepares the action on copies, validates and commits both copies, then applies it once.
 * No player input, fake player, owner inventory or client classes are involved.
 */
public final class MobFirearms {

    private static final Map<Item, List<Predicate<ItemStack>>> AMMO = new IdentityHashMap<>();

    private MobFirearms() {}

    static void bind(Firearms kit, String id, Item item) {
        AMMO.computeIfAbsent(item, ignored -> new ArrayList<>())
            .add(s -> kit.accepts(id, s));
    }

    public static boolean isGun(ItemStack gun) {
        return gun != null && gun.stackSize == 1
            && gun.getItem() instanceof StandardGun
            && ((StandardGun) gun.getItem()).kit != null;
    }

    /** Includes external samples with the exact metadata and tag registered by the kit. */
    public static boolean isAmmo(ItemStack stack) {
        if (stack == null || stack.stackSize < 1) return false;
        List<Predicate<ItemStack>> tests = AMMO.get(stack.getItem());
        if (tests != null) for (Predicate<ItemStack> test : tests) if (test.test(stack)) return true;
        return false;
    }

    public static boolean accepts(ItemStack gun, ItemStack supply) {
        if (!isGun(gun) || gun == supply) return false;
        StandardGun g = (StandardGun) gun.getItem();
        return g.kit.accepts(g.ammunition(gun), supply);
    }

    public static int loaded(ItemStack gun) {
        if (!isGun(gun)) return 0;
        StandardGun g = (StandardGun) gun.getItem();
        return direct(g) ? 0
            : g.magazine(gun)
                .total();
    }

    public static double range(ItemStack gun) {
        return isGun(gun) ? ((StandardGun) gun.getItem()).range : 0;
    }

    private static boolean direct(StandardGun gun) {
        return gun.fps() && gun.script.direct;
    }

    private static int reload(StandardGun gun) {
        return gun.script == null ? 20 : gun.script.reloadTicks;
    }

    private static double due(StandardGun gun, ItemStack weapon, long tick) {
        double next = StandardGun.state(weapon)
            .getDouble("due");
        return Double.isFinite(next) && next <= tick + Math.max(gun.interval, reload(gun)) ? next : tick;
    }

    /** Negative for no usable ammunition. Returning a delay does not change the stack. */
    public static int windup(ItemStack gun, ItemStack ammo, long worldTime) {
        if (!isGun(gun) || (loaded(gun) == 0 && !accepts(gun, ammo))) return -1;
        StandardGun g = (StandardGun) gun.getItem();
        int aim = g.fps() ? g.script.aimTicks : 1;
        return Math.max(aim, (int) Math.ceil(due(g, gun, worldTime) - worldTime));
    }

    /** Reserves at most one magazine from one matching stack. A reload never also counts as a hit. */
    public static Use prepare(ItemStack gun, ItemStack ammo, long worldTime) {
        return prepare(gun, ammo, worldTime, ThreadLocalRandom.current());
    }

    static Use prepare(ItemStack gun, ItemStack ammo, long worldTime, Random random) {
        if (!isGun(gun) || gun == ammo) return null;
        StandardGun g = (StandardGun) gun.getItem();
        ShotClock clock = new ShotClock(due(g, gun, worldTime));
        if (!clock.ready(worldTime)) return null;
        boolean direct = direct(g);
        Magazine magazine = direct ? null : g.magazine(gun);
        boolean fired = direct || magazine.total() > 0;
        if (direct || !fired) {
            if (!accepts(gun, ammo)) return null;
            if (!direct) ammo.stackSize -= magazine.load(ammo.stackSize);
            else if (!FirearmEnchantments.saveRound(gun, random)) ammo.stackSize--;
        }
        if (fired) {
            if (!direct && !StandardGun.fire(gun, magazine, random)) return null;
            clock.advance(worldTime, g.interval);
        } else clock.delayUntil(worldTime + reload(g));

        long last = g.actionTick(gun, Firearms.Action.SHOT);
        float age = last < 0 || last > worldTime ? Float.POSITIVE_INFINITY : worldTime - last;
        double spread = g.fps() ? ShotSpread.angle(g.script.hipSpread, g.script.aimSpread, 1, age) : 0;
        NBTTagCompound state = StandardGun.state(gun);
        state.setDouble("due", clock.nextShot());
        state.setInteger("rounds", direct ? 0 : magazine.total());
        state.setLong((fired ? Firearms.Action.SHOT : Firearms.Action.RELOAD).name(), worldTime);
        if (fired) state.setFloat("spread", (float) spread);
        StandardGun.save(gun, state);
        int wait = Math.max(1, (int) Math.ceil(clock.nextShot() - worldTime));
        return new Use(g, gun, fired, wait, spread);
    }

    /** One paid effect. The caller decides hostility. The trace cannot hit another entity in front. */
    public static final class Use {

        private final StandardGun gun;
        private final boolean fired;
        private final int wait;
        private final double damage, spread;
        private final float penetration;
        private final int fireSeconds;
        private boolean applied;

        private Use(StandardGun gun, ItemStack stack, boolean fired, int wait, double spread) {
            this.gun = gun;
            this.fired = fired;
            this.wait = wait;
            this.damage = fired ? gun.damage(stack) : 0;
            this.penetration = fired ? FirearmEnchantments.penetration(stack, 1) : 1;
            this.fireSeconds = fired ? FirearmEnchantments.fireSeconds(stack) : 0;
            this.spread = spread;
        }

        public boolean fired() {
            return fired;
        }

        public int waitTicks() {
            return wait;
        }

        /** A null target plays sound only, for encounters which apply their own damage. */
        public boolean apply(EntityLivingBase shooter, EntityLivingBase target, float multiplier) {
            if (applied || shooter == null
                || shooter instanceof EntityPlayer
                || shooter.worldObj == null
                || shooter.worldObj.isRemote
                || !shooter.isEntityAlive()) return false;
            applied = true;
            if (gun.script != null) shooter.worldObj.playSoundAtEntity(
                shooter,
                fired ? gun.script.fireSound : gun.script.reloadSound,
                fired ? .65f : .5f,
                fired ? 1.8f : .8f);
            if (!fired || target == null
                || target == shooter
                || target.worldObj != shooter.worldObj
                || !target.isEntityAlive()
                || !(multiplier > 0)
                || !Float.isFinite(multiplier)
                || damage <= 0) return false;
            Vec3 aim = Vec3.createVectorHelper(
                target.posX - shooter.posX,
                target.posY + target.height * .55 - shooter.posY - shooter.getEyeHeight(),
                target.posZ - shooter.posZ);
            if (aim.lengthVector() < .001 || gun.trace(shooter.worldObj, shooter, aim.normalize(), spread) != target)
                return false;
            return StandardGun.hit(
                target,
                DamageSource.causeMobDamage(shooter),
                (float) Math.min(Float.MAX_VALUE, damage * multiplier),
                penetration,
                fireSeconds);
        }
    }
}

// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;
import com.miaokatze.miaokatzecore.internal.firearm.AutomaticUse;
import com.miaokatze.miaokatzecore.internal.firearm.GunControls.Input;
import com.miaokatze.miaokatzecore.internal.firearm.GunScript;

/** Paid rounds, cooldown and equipped objects travel with the individual stack. */
final class StandardGun extends Item implements EnchantableGun {

    private static final String KEY = "miaokatzecore:firearm";
    final String name, ammo;
    final int capacity, rpm;
    GunScript script;
    final double damage;
    final double interval, range;
    private final Map<EntityPlayer, Long> refitInputs = new WeakHashMap<>();
    Firearms kit;
    boolean automatic;

    StandardGun(String name, String ammo, int capacity, int rpm, double damage, double range) {
        this.name = name;
        this.ammo = ammo;
        this.capacity = capacity;
        this.rpm = rpm;
        this.interval = ShotClock.interval(rpm);
        this.damage = damage;
        this.range = range;
        setMaxStackSize(1);
    }

    @Override
    public int getItemEnchantability() {
        return 16;
    }

    @Override
    public boolean isItemTool(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (fps() || player.worldObj != world || !held(stack, player)) return stack;
        if (player.isSneaking()) {
            if (world.isRemote || player.isUsingItem()) return stack;
            // Vanilla repeats a held click every four ticks. Wait for a quiet gap before the next swap.
            long tick = world.getTotalWorldTime();
            Long last = refitInputs.put(player, tick);
            if (last != null && tick >= last && tick - last <= 6) return stack;
            NBTTagCompound data = state(stack);
            if (refit(player.inventory, data)) save(stack, data, player, true);
            return stack;
        }
        if (automatic) {
            player.setItemInUse(stack, getMaxItemUseDuration(stack));
            if (!player.isUsingItem()) return stack;
            if (world.isRemote) AutomaticUse.begin(player, this);
        }
        if (!world.isRemote) operate(stack, player);
        return stack;
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return automatic ? 72000 : 0;
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityPlayer player, int count) {
        if (!fps() && automatic && !player.worldObj.isRemote && player.isUsingItem() && held(stack, player))
            operate(stack, player);
    }

    private boolean held(ItemStack stack, EntityPlayer player) {
        return stack != null && stack.getItem() == this
            && stack.stackSize == 1
            && player.isEntityAlive()
            && player.getHeldItem() == stack;
    }

    boolean fps() {
        return script != null && script.fps;
    }

    FireMode mode(ItemStack stack) {
        if (!fps()) return automatic ? FireMode.AUTO : FireMode.SEMI;
        int index = state(stack).getInteger("mode");
        return script.modes.get(index >= 0 && index < script.modes.size() ? index : 0);
    }

    String ammunition(ItemStack stack) {
        if (!fps()) return ammo;
        int index = state(stack).getInteger("variant");
        return index > 0 && index <= script.variants.size() ? script.variants.get(index - 1) : ammo;
    }

    int capacity(ItemStack stack) {
        if (kit == null) return capacity;
        int result = capacity;
        NBTTagList parts = state(stack).getTagList("parts", 10);
        if (parts.tagCount() == 0) return result;
        Set<String> slots = new HashSet<>();
        for (int i = 0; i < parts.tagCount(); i++) {
            Firearms.Part part = fitting(parts, i);
            if (part != null && part.script != null && slots.add(part.slot)) result += part.script.capacityBonus;
        }
        return result;
    }

    float modifier(ItemStack stack, boolean zoom) {
        float result = zoom && fps() ? script.zoom : 1;
        NBTTagList parts = state(stack).getTagList("parts", 10);
        if (parts.tagCount() == 0) return result;
        Set<String> slots = new HashSet<>();
        for (int i = 0; i < parts.tagCount(); i++) {
            Firearms.Part part = fitting(parts, i);
            if (part == null || part.script == null || !slots.add(part.slot)) continue;
            if (zoom) {
                if (part.script.zoom > 0) result = part.script.zoom;
            } else result = Math.min(4, result * part.script.recoilMultiplier);
        }
        return result;
    }

    private void operate(ItemStack stack, EntityPlayer player) {
        World world = player.worldObj;
        long tick = world.getTotalWorldTime();
        NBTTagCompound data = state(stack);
        int reloadTicks = script == null ? 20 : script.reloadTicks;
        double due = data.getDouble("due");
        ShotClock clock = new ShotClock(
            Double.isFinite(due) && due <= tick + Math.max(interval, reloadTicks) ? due : tick);
        if (!clock.ready(tick)) return;
        Magazine magazine = magazine(stack);
        boolean fired = fire(stack, magazine, world.rand);
        if (fired) {
            clock.advance(tick, interval);
        } else {
            reload(player.inventory, magazine, ammo);
            if (magazine.total() == 0) return;
            clock.delayUntil(tick + reloadTicks);
        }
        data.setDouble("due", clock.nextShot());
        data.setInteger("rounds", magazine.total());
        data.setLong((fired ? Firearms.Action.SHOT : Firearms.Action.RELOAD).name(), tick);
        save(stack, data, player, !fired);
        if (script != null) world.playSoundAtEntity(
            player,
            fired ? script.fireSound : script.reloadSound,
            fired ? .65f : .5f,
            fired ? 1.8f : .8f);
        if (fired && shoot(world, player, stack, 0)) data.setLong(Firearms.Action.HIT.name(), tick);
    }

    long actionTick(ItemStack stack, Firearms.Action action) {
        if (!stack.hasTagCompound()) return -1;
        NBTTagCompound data = state(stack);
        return data.hasKey(action.name(), 4) ? data.getLong(action.name()) : -1;
    }

    static NBTTagCompound state(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getCompoundTag(KEY) : new NBTTagCompound();
    }

    static void save(ItemStack stack, NBTTagCompound data) {
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound()
            .setTag(KEY, data);
    }

    private static void save(ItemStack stack, NBTTagCompound data, EntityPlayer player, boolean inventoryChanged) {
        save(stack, data);
        player.inventory.markDirty();
        // C08 later snapshots the entire container while suppressing packets for non-held slots.
        if (inventoryChanged) player.openContainer.detectAndSendChanges();
    }

    Magazine magazine(ItemStack stack) {
        Magazine magazine = new Magazine(capacity(stack), state(stack).getInteger("rounds"), false);
        magazine.chamberRound();
        return magazine;
    }

    static boolean fire(ItemStack stack, Magazine magazine, Random random) {
        return magazine.total() > 0
            && (FirearmEnchantments.saveRound(stack, random) || magazine.fire(Magazine.Bolt.CLOSED));
    }

    private boolean fireDirect(ItemStack stack, EntityPlayer player) {
        String ammo = ammunition(stack);
        InventoryPlayer inventory = player.inventory;
        for (int i = 0; i < inventory.mainInventory.length; i++) {
            if (!kit.accepts(ammo, inventory.mainInventory[i])) continue;
            if (!FirearmEnchantments.saveRound(stack, player.worldObj.rand)) inventory.decrStackSize(i, 1);
            return true;
        }
        return false;
    }

    private void reload(InventoryPlayer inventory, Magazine magazine, String ammo) {
        for (int i = 0; i < inventory.mainInventory.length && magazine.missing() > 0; i++) {
            ItemStack reserve = inventory.mainInventory[i];
            if (!kit.accepts(ammo, reserve)) continue;
            int paid = magazine.load(reserve.stackSize);
            inventory.decrStackSize(i, paid);
        }
    }

    private Firearms.Part fitting(NBTTagList list, int index) {
        return kit.fitting(
            name,
            list.getCompoundTagAt(index)
                .getString("part"));
    }

    String installed(ItemStack stack, String slot) {
        NBTTagList list = state(stack).getTagList("parts", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            Firearms.Part part = fitting(list, i);
            if (part != null && part.slot.equals(slot)) return part.name;
        }
        return "";
    }

    float lastSpread(ItemStack stack) {
        return state(stack).getFloat("spread");
    }

    double damage(ItemStack stack) {
        NBTTagList list = state(stack).getTagList("parts", 10);
        Modifiers result = new Modifiers(damage);
        Set<String> slots = new HashSet<>();
        for (int i = 0; i < list.tagCount(); i++) {
            Firearms.Part part = fitting(list, i);
            if (part != null && slots.add(part.slot)) result.add(part.addend, 0, part.multiplier);
        }
        double base = Math.max(0, Math.min(Float.MAX_VALUE, result.value()));
        return stack.isItemEnchanted() ? Math.min(Float.MAX_VALUE, FirearmEnchantments.damage(stack, (float) base))
            : base;
    }

    private boolean refit(InventoryPlayer inventory, NBTTagCompound data) {
        int index = (inventory.currentItem + 1) % InventoryPlayer.getHotbarSize();
        ItemStack incoming = inventory.mainInventory[index];
        NBTTagList list = data.getTagList("parts", 10);
        if (incoming == null) {
            int last = list.tagCount() - 1;
            if (last < 0) return false;
            Firearms.Part part = fitting(list, last);
            if (part == null) return false;
            if (part.script != null
                && data.getInteger("rounds") > capacity(inventory.getCurrentItem()) - part.script.capacityBonus)
                return false;
            NBTTagCompound saved = list.getCompoundTagAt(last);
            ItemStack returned = new ItemStack(part, 1, saved.getInteger("meta"));
            if (saved.hasKey("tag", 10)) returned.setTagCompound(saved.getCompoundTag("tag"));
            list.removeTag(last);
            inventory.setInventorySlotContents(index, returned);
        } else {
            if (!(incoming.getItem() instanceof Firearms.Part) || incoming.stackSize != 1) return false;
            Firearms.Part part = (Firearms.Part) incoming.getItem();
            if (kit.fitting(name, part.name) != part || !installed(inventory.getCurrentItem(), part.slot).isEmpty())
                return false;
            NBTTagCompound saved = new NBTTagCompound();
            saved.setString("part", part.name);
            saved.setInteger("meta", incoming.getItemDamage());
            if (incoming.hasTagCompound()) saved.setTag(
                "tag",
                incoming.getTagCompound()
                    .copy());
            list.appendTag(saved);
            inventory.setInventorySlotContents(index, null);
        }
        data.setTag("parts", list);
        return true;
    }

    private static final Map<EntityPlayer, Session> ACTIVE = new WeakHashMap<>();

    /** A press is serviced immediately, including taps whose release arrived in the same network batch. */
    static void tick(EntityPlayer player, List<Input> messages) {
        Session session = ACTIVE.get(player);
        if (messages != null && messages.isEmpty() && session == null) return;
        ItemStack stack = player.getHeldItem();
        long tick = player.worldObj.getTotalWorldTime();
        boolean valid = messages != null && stack != null
            && stack.getItem() instanceof StandardGun
            && player.openContainer == player.inventoryContainer
            && !player.isPlayerSleeping()
            && !player.isUsingItem()
            && !player.worldObj.isRemote
            && player.isEntityAlive()
            && stack.stackSize == 1;
        if (session != null && (!valid || session.stack != stack
            || session.slot != player.inventory.currentItem
            || session.dimension != player.dimension
            || session.trigger.stale(tick, 10))) {
            session.cancel();
            ACTIVE.remove(player);
            session = null;
        }
        if (!valid) return;
        StandardGun gun = (StandardGun) stack.getItem();
        if (!gun.fps()) return;
        for (Input input : messages) {
            if (input.slot != player.inventory.currentItem || input.dimension != player.dimension
                || input.item != Item.getIdFromItem(gun)) continue;
            if (input.button == Button.CANCEL) {
                if (session != null) session.cancel();
                session = null;
                continue;
            }
            if (session == null) {
                if (input.button == Button.KEEP || input.button == Button.RELEASE) continue;
                session = gun.new Session(player, stack, tick);
            }
            session.input(player, tick, input.button);
        }
        if (session != null) session.advance(player, tick);
        if (session != null
            && (session.aiming || session.finish >= 0 || session.trigger.held() || session.trigger.wantsShot()))
            ACTIVE.put(player, session);
        else ACTIVE.remove(player);
    }

    private final class Session {

        final ItemStack stack;
        final int slot, dimension;
        final ShotClock clock;
        Trigger trigger;
        long finish = -1;
        boolean dry, aiming;
        long raised, lastAim;

        Session(EntityPlayer player, ItemStack stack, long tick) {
            this.stack = stack;
            slot = player.inventory.currentItem;
            dimension = player.dimension;
            trigger = new Trigger(mode(stack), script.burst, false);
            double due = state(stack).getDouble("due");
            clock = new ShotClock(Double.isFinite(due) && due <= tick + interval ? due : tick);
        }

        void cancel() {
            trigger.cancel();
            if (finish >= 0) state(stack).removeTag("RELOAD");
            finish = -1;
        }

        void input(EntityPlayer player, long tick, Button action) {
            NBTTagCompound data = state(stack);
            switch (action) {
                case AIM:
                    if (!aiming) raised = tick;
                    aiming = true;
                    lastAim = tick;
                    break;
                case LOWER:
                    aiming = false;
                    break;
                case PRESS:
                    if (finish >= 0 || trigger.held()) return;
                    dry = false;
                    trigger.press(tick, clock.ready(tick));
                    advance(player, tick);
                    break;
                case KEEP:
                    trigger.heartbeat(tick);
                    if (aiming) lastAim = tick;
                    break;
                case RELEASE:
                    trigger.release(clock.nextShot());
                    break;
                case RELOAD:
                    if (finish >= 0 || script.direct
                        || kit.loaded(stack) >= capacity(stack)
                        || kit.reserve(stack, player.inventory) == 0) return;
                    trigger.cancel();
                    finish = tick + script.reloadTicks;
                    data.setLong("RELOAD", tick);
                    save(stack, data, player, false);
                    player.worldObj.playSoundAtEntity(player, script.reloadSound, .5f, .8f);
                    break;
                case MODE:
                    if (finish >= 0 || script.modes.size() < 2) return;
                    data.setInteger("mode", (script.modes.indexOf(mode(stack)) + 1) % script.modes.size());
                    save(stack, data, player, false);
                    trigger = new Trigger(mode(stack), script.burst, false);
                    break;
                case AMMO:
                    if (finish >= 0 || script.variants.isEmpty() || kit.loaded(stack) > 0) return;
                    trigger.cancel();
                    int next = script.variants.indexOf(ammunition(stack)) + 2;
                    data.setInteger("variant", next > script.variants.size() ? 0 : next);
                    save(stack, data, player, false);
                    break;
                case FIT:
                    if (finish >= 0 || !player.isSneaking()) return;
                    trigger.cancel();
                    if (refit(player.inventory, data)) save(stack, data, player, true);
                    break;
                default:
                    cancel();
            }
        }

        void advance(EntityPlayer player, long tick) {
            if (tick - lastAim > 10) aiming = false;
            if (finish >= 0) {
                if (tick < finish) return;
                finish = -1;
                NBTTagCompound data = state(stack);
                data.removeTag("RELOAD");
                raised = tick;
                // The standard capacity includes the chamber. Debit only at completion, from live inventory.
                Magazine paid = new Magazine(capacity(stack), data.getInteger("rounds"), false);
                reload(player.inventory, paid, ammunition(stack));
                data.setInteger("rounds", paid.total());
                save(stack, data, player, true);
                return;
            }
            if (dry || !trigger.wantsShot() || !clock.ready(tick)) return;
            NBTTagCompound data = state(stack);
            Magazine paid = script.direct ? null : magazine(stack);
            boolean fired = script.direct ? fireDirect(stack, player) : fire(stack, paid, player.worldObj.rand);
            if (!fired) {
                dry = true;
                trigger.discard();
                data.setLong("DRY", tick);
                save(stack, data, player, false);
                player.worldObj.playSoundAtEntity(player, script.drySound, .4f, 1);
                return;
            }
            long last = actionTick(stack, Firearms.Action.SHOT);
            float age = last < 0 || last > tick ? Float.POSITIVE_INFINITY : tick - last;
            float focus = aiming ? (float) (tick - raised) / script.aimTicks : 0;
            double spread = ShotSpread.angle(script.hipSpread, script.aimSpread, focus, age);
            trigger.paid();
            clock.advance(tick, interval);
            data.setDouble("due", clock.nextShot());
            data.setLong("SHOT", tick);
            data.setInteger("rounds", script.direct ? 0 : paid.total());
            save(stack, data, player, false);
            player.worldObj.playSoundAtEntity(player, script.fireSound, .65f, 1.8f);
            data.setFloat("spread", (float) spread);
            if (shoot(player.worldObj, player, stack, spread)) data.setLong("HIT", tick);
        }
    }

    private boolean shoot(World world, EntityPlayer player, ItemStack stack, double spread) {
        Entity hit = trace(world, player, player.getLookVec(), spread);
        if (hit == null) return false;
        if (hit instanceof EntityPlayer && !player.canAttackPlayer((EntityPlayer) hit)) return false;
        return hit(
            hit,
            DamageSource.causePlayerDamage(player),
            (float) damage(stack),
            FirearmEnchantments.penetration(stack, 1),
            FirearmEnchantments.fireSeconds(stack));
    }

    static boolean hit(Entity target, DamageSource source, float amount, float penetration, int fireSeconds) {
        if (amount <= 0) return false;
        if (penetration > 1 && target instanceof EntityLivingBase) {
            // With no built-in penetration, ignore a fraction of vanilla armor. Keep Forge armor hooks active.
            int armor = Math.max(0, Math.min(20, ((EntityLivingBase) target).getTotalArmorValue()));
            amount = Math.min(Float.MAX_VALUE, amount * (1 + (penetration - 1) * armor / (25 - armor)));
        }
        boolean accepted = target.attackEntityFrom(source.setProjectile(), amount);
        if (accepted && fireSeconds > 0 && target instanceof EntityLivingBase) target.setFire(fireSeconds);
        return accepted;
    }

    Entity trace(World world, EntityLivingBase shooter, Vec3 look, double spread) {
        Vec3 start = Vec3.createVectorHelper(shooter.posX, shooter.posY + shooter.getEyeHeight(), shooter.posZ);
        if (spread > 0) look = ShotSpread.direction(look, world.rand, spread);
        Vec3 end = loadedEnd(world, start, look);
        if (end == start) return null;
        // The native 1.7.10 block tracer moves its first argument as it walks the ray.
        MovingObjectPosition block = world.rayTraceBlocks(start.addVector(0, 0, 0), end);
        if (block != null) end = block.hitVec;
        double nearest = start.squareDistanceTo(end);
        AxisAlignedBB query = AxisAlignedBB
            .getBoundingBox(start.xCoord, start.yCoord, start.zCoord, start.xCoord, start.yCoord, start.zCoord)
            .addCoord(end.xCoord - start.xCoord, end.yCoord - start.yCoord, end.zCoord - start.zCoord)
            .expand(1, 1, 1);
        Entity target = null;
        for (Object candidate : world.getEntitiesWithinAABBExcludingEntity(shooter, query)) {
            Entity entity = (Entity) candidate;
            if (entity == shooter || entity == shooter.ridingEntity
                || !entity.isEntityAlive()
                || !entity.canBeCollidedWith()) continue;
            AxisAlignedBB box = entity.boundingBox;
            MovingObjectPosition contact = box.calculateIntercept(start, end);
            boolean inside = box.isVecInside(start);
            if (!inside && contact == null) continue;
            double distance = inside ? 0 : start.squareDistanceTo(contact.hitVec);
            if (distance < nearest) {
                nearest = distance;
                target = entity;
            }
        }
        return target;
    }

    /** Only missing chunks intersected by the ray can stop a shot. No terrain is loaded for the trace. */
    private Vec3 loadedEnd(World world, Vec3 start, Vec3 look) {
        Vec3 end = start.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
        int x0 = (int) Math.floor(start.xCoord), z0 = (int) Math.floor(start.zCoord);
        int x1 = (int) Math.floor(end.xCoord), z1 = (int) Math.floor(end.zCoord);
        int minX = Math.min(x0, x1), maxX = Math.max(x0, x1);
        int minZ = Math.min(z0, z1), maxZ = Math.max(z0, z1);
        if (world.checkChunksExist(minX, 0, minZ, maxX, 0, maxZ)) return end;
        if (!world.blockExists(x0, 0, z0)) return start;
        double distance = range;
        for (int x = minX & ~15; x <= maxX; x += 16) {
            for (int z = minZ & ~15; z <= maxZ; z += 16) {
                if (world.blockExists(x, 0, z)) continue;
                AxisAlignedBB chunk = AxisAlignedBB
                    .getBoundingBox(x, start.yCoord - range - 1, z, x + 16, start.yCoord + range + 1, z + 16);
                MovingObjectPosition contact = chunk.calculateIntercept(start, end);
                if (contact != null) distance = Math.min(distance, start.distanceTo(contact.hitVec) - .001);
            }
        }
        if (distance <= 0) return start;
        return start.addVector(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance);
    }
}

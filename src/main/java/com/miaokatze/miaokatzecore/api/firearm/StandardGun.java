// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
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

import com.miaokatze.miaokatzecore.internal.firearm.AutomaticUse;
import com.miaokatze.miaokatzecore.internal.firearm.GunScript;

/** Paid rounds, cooldown and equipped objects travel with the individual stack. */
final class StandardGun extends Item {

    private static final String KEY = "miaokatzecore:firearm";
    final String name, ammo;
    final int capacity, rpm;
    GunScript script;
    final double damage;
    private final double interval, range;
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
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (player.worldObj != world || !held(stack, player)) return stack;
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
        if (automatic && !player.worldObj.isRemote && player.isUsingItem() && held(stack, player))
            operate(stack, player);
    }

    private boolean held(ItemStack stack, EntityPlayer player) {
        return stack != null && stack.getItem() == this
            && stack.stackSize == 1
            && player.isEntityAlive()
            && player.getHeldItem() == stack;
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
        boolean fired = magazine.fire(Magazine.Bolt.CLOSED);
        if (fired) {
            clock.advance(tick, interval);
        } else {
            reload(player.inventory, magazine);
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
        if (fired && shoot(world, player, (float) damage(stack))) data.setLong(Firearms.Action.HIT.name(), tick);
    }

    long actionTick(ItemStack stack, Firearms.Action action) {
        if (!stack.hasTagCompound()) return -1;
        NBTTagCompound data = state(stack);
        return data.hasKey(action.name(), 4) ? data.getLong(action.name()) : -1;
    }

    private static NBTTagCompound state(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getCompoundTag(KEY) : new NBTTagCompound();
    }

    private static void save(ItemStack stack, NBTTagCompound data, EntityPlayer player, boolean inventoryChanged) {
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound()
            .setTag(KEY, data);
        player.inventory.markDirty();
        // C08 later snapshots the entire container while suppressing packets for non-held slots.
        if (inventoryChanged) player.openContainer.detectAndSendChanges();
    }

    Magazine magazine(ItemStack stack) {
        Magazine magazine = new Magazine(capacity, state(stack).getInteger("rounds"), false);
        magazine.chamberRound();
        return magazine;
    }

    private void reload(InventoryPlayer inventory, Magazine magazine) {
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

    double damage(ItemStack stack) {
        NBTTagList list = state(stack).getTagList("parts", 10);
        Modifiers result = new Modifiers(damage);
        Set<String> slots = new HashSet<>();
        for (int i = 0; i < list.tagCount(); i++) {
            Firearms.Part part = fitting(list, i);
            if (part != null && slots.add(part.slot)) result.add(part.addend, 0, part.multiplier);
        }
        return Math.max(0, Math.min(Float.MAX_VALUE, result.value()));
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

    private boolean shoot(World world, EntityPlayer player, float amount) {
        Vec3 start = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3 look = player.getLookVec();
        Vec3 end = loadedEnd(world, start, look);
        if (end == start) return false;
        // The native 1.7.10 block tracer moves its first argument as it walks the ray.
        MovingObjectPosition block = world.rayTraceBlocks(start.addVector(0, 0, 0), end);
        if (block != null) end = block.hitVec;
        double nearest = start.squareDistanceTo(end);
        AxisAlignedBB query = AxisAlignedBB
            .getBoundingBox(start.xCoord, start.yCoord, start.zCoord, start.xCoord, start.yCoord, start.zCoord)
            .addCoord(end.xCoord - start.xCoord, end.yCoord - start.yCoord, end.zCoord - start.zCoord)
            .expand(1, 1, 1);
        Entity target = null;
        for (Object candidate : world.getEntitiesWithinAABBExcludingEntity(player, query)) {
            Entity entity = (Entity) candidate;
            if (entity == player || entity == player.ridingEntity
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
        if (target == null || amount <= 0) return false;
        if (target instanceof EntityPlayer && !player.canAttackPlayer((EntityPlayer) target)) return false;
        return target.attackEntityFrom(
            DamageSource.causePlayerDamage(player)
                .setProjectile(),
            amount);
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

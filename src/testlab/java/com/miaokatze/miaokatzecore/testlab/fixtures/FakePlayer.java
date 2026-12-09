// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.fixtures;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.command.ICommandSender;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;

import com.mojang.authlib.GameProfile;

/**
 * Lightweight offline player identity, command sender, and inventory double.
 * Constructible in a headless JVM without Minecraft bootstrap or client classes.
 */
public final class FakePlayer implements ICommandSender {

    public static final int DEFAULT_INVENTORY_SIZE = 36;

    private UUID uuid;
    private String name;
    private World world;
    private double posX;
    private double posY;
    private double posZ;
    private float rotationYaw;
    private float rotationPitch;
    private int opLevel;
    private int selectedSlot;
    private final ItemStack[] slots;
    private final List<String> chatMessages = new ArrayList<String>();

    private FakePlayer(UUID uuid, String name, int inventorySize) {
        if (inventorySize < 1) throw new IllegalArgumentException("inventorySize must be >= 1");
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.name = Objects.requireNonNull(name, "name");
        this.slots = new ItemStack[inventorySize];
    }

    /** Creates an offline player with a deterministic offline UUID derived from {@code name}. */
    public static FakePlayer create(String name) {
        Objects.requireNonNull(name, "name");
        UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return new FakePlayer(offlineUuid, name, DEFAULT_INVENTORY_SIZE);
    }

    /** Creates an offline player with an explicit UUID, name, and inventory slot count. */
    public static FakePlayer create(UUID uuid, String name, int inventorySize) {
        return new FakePlayer(uuid, name, inventorySize);
    }

    public FakePlayer withUuid(UUID uuid) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        return this;
    }

    public FakePlayer withName(String name) {
        this.name = Objects.requireNonNull(name, "name");
        return this;
    }

    public FakePlayer withWorld(World world) {
        this.world = world;
        return this;
    }

    public FakePlayer withPosition(double x, double y, double z) {
        this.posX = x;
        this.posY = y;
        this.posZ = z;
        return this;
    }

    public FakePlayer withRotation(float yaw, float pitch) {
        this.rotationYaw = yaw;
        this.rotationPitch = pitch;
        return this;
    }

    public FakePlayer withOpLevel(int opLevel) {
        if (opLevel < 0 || opLevel > 4) throw new IllegalArgumentException("opLevel must be in [0, 4]");
        this.opLevel = opLevel;
        return this;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public GameProfile getGameProfile() {
        return new GameProfile(uuid, name);
    }

    public double getPosX() {
        return posX;
    }

    public double getPosY() {
        return posY;
    }

    public double getPosZ() {
        return posZ;
    }

    public float getRotationYaw() {
        return rotationYaw;
    }

    public float getRotationPitch() {
        return rotationPitch;
    }

    public int getOpLevel() {
        return opLevel;
    }

    /** Returns {@code true} when OP permission level is at least 2 (command/operator threshold). */
    public boolean isOp() {
        return opLevel >= 2;
    }

    public int getSlotCount() {
        return slots.length;
    }

    public int getSelectedSlot() {
        return selectedSlot;
    }

    public FakePlayer setSelectedSlot(int slot) {
        checkSlotIndex(slot);
        this.selectedSlot = slot;
        return this;
    }

    public ItemStack getHeldItem() {
        return slots[selectedSlot];
    }

    public ItemStack getStackInSlot(int slot) {
        checkSlotIndex(slot);
        return slots[slot];
    }

    public FakePlayer setSlot(int slot, ItemStack stack) {
        checkSlotIndex(slot);
        slots[slot] = stack;
        return this;
    }

    public ItemStack clearSlot(int slot) {
        checkSlotIndex(slot);
        ItemStack previous = slots[slot];
        slots[slot] = null;
        return previous;
    }

    /** Inserts {@code stack} into the first empty slot; returns the slot index or {@code -1} if full. */
    public int addToInventory(ItemStack stack) {
        if (stack == null) return -1;
        int empty = findFirstEmptySlot();
        if (empty < 0) return -1;
        slots[empty] = stack;
        return empty;
    }

    public int findFirstEmptySlot() {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == null) return i;
        }
        return -1;
    }

    public int countNonEmptySlots() {
        int count = 0;
        for (ItemStack slot : slots) {
            if (slot != null) count++;
        }
        return count;
    }

    public void clearInventory() {
        for (int i = 0; i < slots.length; i++) slots[i] = null;
    }

    public List<String> getChatMessages() {
        return Collections.unmodifiableList(new ArrayList<String>(chatMessages));
    }

    public String getLastChatMessage() {
        return chatMessages.isEmpty() ? null : chatMessages.get(chatMessages.size() - 1);
    }

    public void clearChatMessages() {
        chatMessages.clear();
    }

    private void checkSlotIndex(int slot) {
        if (slot < 0 || slot >= slots.length) {
            throw new IndexOutOfBoundsException("Slot " + slot + " out of range [0, " + slots.length + ")");
        }
    }

    // --- ICommandSender ---

    @Override
    public String getCommandSenderName() {
        return name;
    }

    @Override
    public IChatComponent func_145748_c_() {
        return new ChatComponentText(name);
    }

    @Override
    public void addChatMessage(IChatComponent message) {
        chatMessages.add(message == null ? "" : message.getUnformattedText());
    }

    @Override
    public boolean canCommandSenderUseCommand(int permissionLevel, String commandName) {
        return this.opLevel >= permissionLevel;
    }

    @Override
    public ChunkCoordinates getPlayerCoordinates() {
        return new ChunkCoordinates((int) Math.floor(posX), (int) Math.floor(posY), (int) Math.floor(posZ));
    }

    @Override
    public World getEntityWorld() {
        return world;
    }
}

// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.holo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

import com.cleanroommc.modularui.factory.GuiData;
import com.cleanroommc.modularui.factory.GuiManager;
import com.cleanroommc.modularui.factory.SimpleGuiFactory;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Admin-only factory. Editing stays local until an explicit load, save or delete. */
final class HoloEditor extends SyncHandler<HoloEditor> {

    static final String PANEL = "miaokatzecore:holo";
    static final String KEY = "miaokatzecore.holo.";
    static final int LOAD = 1, PREVIOUS = 2, NEXT = 3, SAVE = 4, REMOVE = 5;
    private static final int REPLY = 0;

    private static final SimpleGuiFactory FACTORY = new SimpleGuiFactory(PANEL, (data, manager, settings) -> {
        if (!manager.isClient() && !(data instanceof EditorData)) return new ModularPanel(PANEL);
        HoloEditor handler = new HoloEditor();
        manager.syncValue("edit", handler.allowC2S());
        if (manager.isClient()) return HoloEditorPanel.create(handler);
        handler.initial = ((EditorData) data).initial;
        return new ModularPanel(PANEL);
    }) {

        @Override
        public GuiData readGuiData(EntityPlayer player, PacketBuffer buffer) {
            // Only a command running on the server can construct an authorized EditorData session.
            return new GuiData(player);
        }

        @Override
        public boolean canInteractWith(EntityPlayer player, GuiData data) {
            return player == data.getPlayer() && (!(player instanceof EntityPlayerMP)
                || data instanceof EditorData && Holograms.canEdit((EntityPlayerMP) player));
        }
    };

    private static final class EditorData extends GuiData {

        final HoloView initial;

        EditorData(EntityPlayerMP player, HoloView initial) {
            super(player);
            this.initial = initial;
        }
    }

    private HoloView initial;
    BiConsumer<String, HoloView> response;

    static void register() {
        FACTORY.init();
    }

    static void open(EntityPlayerMP player, HoloView view) {
        if (Holograms.canEdit(player)) GuiManager.open(FACTORY, new EditorData(player, view), player);
    }

    @Override
    public void detectAndSendChanges(boolean init) {
        if (init && initial != null) {
            reply("", initial);
            initial = null;
        }
    }

    private void reply(String message, HoloView view) {
        syncToClient(REPLY, buf -> {
            buf.writeStringToBuffer(message);
            buf.writeBoolean(view != null);
            if (view != null) buf.writeNBTTagCompoundToBuffer(view.encode());
        });
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readOnClient(int action, PacketBuffer buf) throws IOException {
        if (action != REPLY) return;
        String message = buf.readStringFromBuffer(128);
        HoloView result = buf.readBoolean() ? HoloView.decode(buf.readNBTTagCompoundFromBuffer()) : null;
        response.accept(message, result);
    }

    @Override
    public void readOnServer(int action, PacketBuffer buf) {
        // Decode bounded fields before handing off. Do not retain the network buffer or accept client coordinates.
        Request request;
        try {
            request = new Request(action, buf);
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            request = null;
        }
        Request command = request;
        ServerThreadUtil.addScheduledTask(() -> apply(command));
    }

    private void apply(Request request) {
        if (!isValid()) return;
        EntityPlayerMP player = (EntityPlayerMP) getSyncManager().getPlayer();
        if (player.openContainer != getSyncManager().getContainer()) return;
        try {
            if (!Holograms.canEdit(player)) throw new IllegalArgumentException(KEY + "denied");
            if (request == null) throw new IllegalArgumentException(HoloView.INVALID);
            String id = request.id;
            if (request.action == REMOVE) {
                Holograms.remove(player, id, request.revision);
                reply(KEY + "removed", null);
            } else if (request.action == SAVE) {
                HoloView saved = Holograms.save(
                    player,
                    id,
                    request.revision,
                    request.kind,
                    request.lines,
                    request.range,
                    request.value,
                    request.max,
                    request.yes,
                    request.no,
                    request.here);
                reply(KEY + "saved", saved);
            } else {
                if (request.action != LOAD) {
                    List<String> ids = Holograms.ids();
                    if (ids.isEmpty()) throw new IllegalArgumentException(KEY + "empty");
                    int index = ids.indexOf(id);
                    int step = request.action == NEXT ? 1 : -1;
                    if (index < 0) index = step > 0 ? -1 : 0;
                    id = ids.get(Math.floorMod(index + step, ids.size()));
                }
                HoloView found = Holograms.find(id);
                if (found == null) throw new IllegalArgumentException(KEY + "missing");
                reply("", found);
            }
        } catch (IllegalArgumentException e) {
            String error = e.getMessage();
            reply(error != null && error.startsWith(KEY) ? error : HoloView.INVALID, null);
        }
    }

    private static final class Request {

        final int action;
        final String id;
        long revision;
        String kind, yes, no;
        List<String> lines;
        int range;
        long value, max;
        boolean here;

        Request(int action, PacketBuffer buf) throws IOException {
            HoloView.check(action >= LOAD && action <= REMOVE && buf.readableBytes() <= 2048);
            this.action = action;
            id = buf.readStringFromBuffer(32);
            if (action == REMOVE || action == SAVE) {
                revision = buf.readLong();
                HoloView.check(revision >= 0 && (action != REMOVE || revision > 0));
            }
            if (action == SAVE) {
                kind = buf.readStringFromBuffer(12);
                int n = buf.readUnsignedByte();
                HoloView.check(n > 0 && n <= HoloView.LINE_LIMIT);
                lines = new ArrayList<>(n);
                for (int i = 0; i < n; i++) lines.add(buf.readStringFromBuffer(64));
                range = buf.readUnsignedByte();
                value = buf.readLong();
                max = buf.readLong();
                yes = buf.readStringFromBuffer(8);
                no = buf.readStringFromBuffer(8);
                here = buf.readBoolean();
            }
            HoloView.check(!buf.isReadable());
        }
    }
}

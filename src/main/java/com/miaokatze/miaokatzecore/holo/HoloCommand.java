// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.holo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;

final class HoloCommand extends CommandBase {

    private static final String[] COMMANDS = { "ui", "help", "list", "create", "line", "range", "move", "remove",
        "text", "notice", "log", "progress", "clock", "gameclock", "countdown", "timer", "vote" };

    @Override
    public String getCommandName() {
        return "miaoholo";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "miaokatzecore.holo.usage";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return Holograms.authorized(sender);
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (!canCommandSenderUseCommand(sender)) return null;
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, COMMANDS);
        if (args.length == 2 && !"create".equals(args[0])) return getListOfStringsMatchingLastWord(
            args,
            Holograms.ids()
                .toArray(new String[0]));
        if (args.length == 3 && ("create".equals(args[0]) || "move".equals(args[0])))
            return getListOfStringsMatchingLastWord(args, "here");
        return null;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (!canCommandSenderUseCommand(sender)) throw new CommandException("miaokatzecore.holo.denied");
        try {
            dispatch(sender, args);
        } catch (NumberFormatException invalid) {
            throw new CommandException(HoloView.INVALID);
        } catch (IllegalArgumentException invalid) {
            throw new CommandException(invalid.getMessage());
        }
    }

    private static HoloView require(String id) {
        HoloView view = Holograms.find(id);
        if (view == null) throw new CommandException("miaokatzecore.holo.missing");
        return view;
    }

    private static void dispatch(ICommandSender sender, String[] args) {
        String action = args.length == 0 ? "ui" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "ui":
                HoloView.check(args.length <= 2);
                HoloEditor.open(getCommandSenderAsPlayer(sender), args.length == 2 ? require(args[1]) : null);
                return;
            case "help":
                for (String row : new String[] { "ui [id] | list | remove <id>", "create <id> here <text>",
                    "create <id> <dim> <x> <y> <z> <text>", "move <id> here | move <id> <dim> <x> <y> <z>",
                    "line <id> <1..6> <text> | range <id> <4..96>", "text | notice | log  <id> <text>",
                    "progress <id> <value> <max> | countdown <id> <seconds>", "clock | gameclock | timer  <id>",
                    "vote <id> <option A> <option B>" })
                    sender.addChatMessage(new ChatComponentText("/miaoholo " + row));
                return;
            case "list":
                List<String> ids = Holograms.ids();
                if (ids.isEmpty()) sender.addChatMessage(new ChatComponentTranslation("miaokatzecore.holo.empty"));
                for (String name : ids) {
                    HoloView view = require(name);
                    sender.addChatMessage(
                        new ChatComponentText(
                            String.format(
                                Locale.ROOT,
                                "%s  [%s]  DIM %d  (%.1f, %.1f, %.1f)  r%d",
                                name,
                                view.kind,
                                view.dimension,
                                view.x,
                                view.y,
                                view.z,
                                view.revision)));
                }
                return;
            default:
                break;
        }
        HoloView.check(args.length >= 2);
        String id = args[1];
        if ("create".equals(action)) {
            position(sender, args, null);
        } else {
            HoloView view = require(id);
            if ("remove".equals(action)) {
                HoloView.check(args.length == 2);
                Holograms.delete(sender, id, view.revision);
                sender.addChatMessage(new ChatComponentTranslation("miaokatzecore.holo.removed", id));
                return;
            }
            if ("move".equals(action)) position(sender, args, view);
            else edit(sender, args, action, view);
        }
        sender.addChatMessage(new ChatComponentTranslation("miaokatzecore.holo.saved", id));
    }

    private static void position(ICommandSender sender, String[] args, HoloView old) {
        HoloView.check(args.length >= 3);
        boolean here = "here".equalsIgnoreCase(args[2]);
        int end = here ? 3 : 6;
        HoloView.check(old == null ? args.length > end : args.length == end);
        EntityPlayerMP player = here ? getCommandSenderAsPlayer(sender) : null;
        int dim = here ? player.dimension : Integer.parseInt(args[2]);
        double x = here ? player.posX : Double.parseDouble(args[3]);
        double y = here ? player.posY + player.getEyeHeight() : Double.parseDouble(args[4]);
        double z = here ? player.posZ : Double.parseDouble(args[5]);
        if (old == null) {
            Holograms.change(
                sender,
                args[1],
                0,
                dim,
                x,
                y,
                z,
                "text",
                Collections.singletonList(text(args, end)),
                24,
                0,
                0,
                "",
                "");
        } else {
            Holograms.change(
                sender,
                old.id,
                old.revision,
                dim,
                x,
                y,
                z,
                old.kind,
                old.lines,
                old.range,
                "progress".equals(old.kind) ? old.value : 0,
                old.max,
                old.yes,
                old.no);
        }
    }

    private static void edit(ICommandSender sender, String[] args, String action, HoloView old) {
        String kind = HoloView.KINDS.contains(action) ? action : old.kind;
        List<String> lines = new ArrayList<>(old.lines);
        int range = old.range;
        long value = "progress".equals(old.kind) ? old.value : 0, max = old.max;
        String yes = old.yes, no = old.no;
        switch (action) {
            case "range":
                HoloView.check(args.length == 3);
                range = Integer.parseInt(args[2]);
                break;
            case "line":
                HoloView.check(args.length >= 4);
                int index = Integer.parseInt(args[2]) - 1;
                HoloView.check(index >= 0 && index <= lines.size());
                if (index == lines.size()) lines.add(text(args, 3));
                else lines.set(index, text(args, 3));
                break;
            case "text":
            case "notice":
                lines = Collections.singletonList(text(args, 2));
                break;
            case "log":
                if (lines.size() == HoloView.LINE_LIMIT) lines.remove(1);
                lines.add(text(args, 2));
                break;
            case "progress":
                HoloView.check(args.length == 4);
                value = Long.parseLong(args[2]);
                max = Long.parseLong(args[3]);
                break;
            case "countdown":
                HoloView.check(args.length == 3);
                value = Long.parseLong(args[2]);
                HoloView.check(value > 0);
                break;
            case "timer":
                HoloView.check(args.length == 2);
                value = 1;
                break;
            case "clock":
            case "gameclock":
                HoloView.check(args.length == 2);
                break;
            case "vote":
                HoloView.check(args.length == 4);
                yes = args[2];
                no = args[3];
                break;
            default:
                throw new CommandException("miaokatzecore.holo.usage");
        }
        Holograms.change(
            sender,
            old.id,
            old.revision,
            old.dimension,
            old.x,
            old.y,
            old.z,
            kind,
            lines,
            range,
            value,
            max,
            yes,
            no);
    }

    private static String text(String[] args, int start) {
        HoloView.check(args.length > start);
        StringBuilder joined = new StringBuilder(args[start]);
        for (int i = start + 1; i < args.length; i++) joined.append(' ')
            .append(args[i]);
        String text = joined.toString()
            .trim();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\""))
            return text.substring(1, text.length() - 1);
        return text;
    }
}

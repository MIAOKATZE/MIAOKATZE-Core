// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.miaokatze.miaokatzecore.api.io.AtomicFilePublisher;
import com.miaokatze.miaokatzecore.api.testlab.ArtifactIdentity;
import com.miaokatze.miaokatzecore.api.testlab.LabEvents;
import com.miaokatze.miaokatzecore.api.testlab.LabModule;
import com.miaokatze.miaokatzecore.api.testlab.LabRegistry;
import com.miaokatze.miaokatzecore.testlab.base.OpisProfiler;

/** OP2 entry. One machine-readable acknowledgement follows each request; accepted never means completed. */
public final class MiaoTestCommand extends CommandBase {

    private static final int DEFAULT_OPIS_TOP_LIMIT = 15;
    private static final String OPIS_PREFIX = "[MIAOTEST][OPIS] ";

    interface OpisBridge {

        boolean start();

        OpisProfiler.Snapshot stopAndCollect(int topLimit);
    }

    /** Hook invoked around {@code /miaotest opis start|stop} to keep test dimensions loaded during profiling. */
    public interface OpisHoldHook {

        void acquireHold(String reason);

        void releaseHold(String reason);
    }

    private static final Map<String, OpisHoldHook> REGISTERED_OPIS_HOLD_HOOKS = new ConcurrentHashMap<String, OpisHoldHook>();

    public static void registerOpisHoldHook(String key, OpisHoldHook hook) {
        if (key == null || key.trim()
            .isEmpty() || hook == null) return;
        REGISTERED_OPIS_HOLD_HOOKS.put(key.trim(), hook);
    }

    public static void unregisterOpisHoldHook(String key) {
        if (key == null) return;
        REGISTERED_OPIS_HOLD_HOOKS.remove(key.trim());
    }

    public static void clearOpisHoldHooks() {
        REGISTERED_OPIS_HOLD_HOOKS.clear();
    }

    private static final OpisBridge DEFAULT_OPIS_BRIDGE = new OpisBridge() {

        @Override
        public boolean start() {
            return OpisProfiler.start(MinecraftServer.getServer());
        }

        @Override
        public OpisProfiler.Snapshot stopAndCollect(int topLimit) {
            return OpisProfiler.stopAndCollect(MinecraftServer.getServer(), topLimit);
        }
    };

    private static final Gson JSON = new GsonBuilder().serializeNulls()
        .create();
    private final Path receiptDirectory;
    private final OpisBridge opisBridge;
    private final OpisHoldHook instanceHoldHook;
    private final List<OpisHoldHook> activeOpisHolds = new ArrayList<OpisHoldHook>();

    public MiaoTestCommand() {
        this(Paths.get("logs", "miao-testlab"), DEFAULT_OPIS_BRIDGE, null);
    }

    public MiaoTestCommand(Path receiptDirectory) {
        this(receiptDirectory, DEFAULT_OPIS_BRIDGE, null);
    }

    MiaoTestCommand(Path receiptDirectory, OpisBridge opisBridge) {
        this(receiptDirectory, opisBridge, null);
    }

    MiaoTestCommand(Path receiptDirectory, OpisBridge opisBridge, OpisHoldHook instanceHoldHook) {
        this.receiptDirectory = receiptDirectory;
        this.opisBridge = opisBridge == null ? DEFAULT_OPIS_BRIDGE : opisBridge;
        this.instanceHoldHook = instanceHoldHook;
    }

    public String getCommandName() {
        return "miaotest";
    }

    public String getCommandUsage(ICommandSender sender) {
        return "/miaotest <module> list|status|run|stop|reset|report [args] [--request UUID] | /miaotest opis start|stop [outPath] [topLimit]";
    }

    public int getRequiredPermissionLevel() {
        return 2;
    }

    public void processCommand(ICommandSender sender, String[] rawArgs) {
        if (!canCommandSenderUseCommand(sender))
            throw new net.minecraft.command.CommandException("commands.generic.permission");
        String requestId = UUID.randomUUID()
            .toString();
        String[] args = rawArgs == null ? new String[0] : rawArgs;
        if (args.length >= 2 && "--request".equals(args[args.length - 2])) {
            try {
                requestId = UUID.fromString(args[args.length - 1])
                    .toString();
            } catch (IllegalArgumentException invalid) {
                throw new net.minecraft.command.CommandException("Invalid request UUID");
            }
            args = Arrays.copyOf(args, args.length - 2);
        }
        String moduleId = args.length == 0 ? "*" : args[0].toLowerCase(Locale.ROOT);
        if ("opis".equals(moduleId)) {
            handleOpisCommand(sender, args);
            return;
        }
        String action = args.length < 2 ? "status" : args[1].toLowerCase(Locale.ROOT);
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("schema", 1);
        response.put("requestId", requestId);
        response.put("module", moduleId);
        response.put("action", action);
        response.put("accepted", false);
        response.put("snapshot", null);
        response.put("events", java.util.Collections.emptyList());
        response.put("eventStats", LabEvents.stats(moduleId));
        Map<String, Object> artifact = new LinkedHashMap<String, Object>();
        artifact.put(
            "core",
            ArtifactIdentity.capture(LabRegistry.class)
                .asMap());
        response.put("artifact", artifact);
        LabModule module = LabRegistry.find(moduleId);
        try {
            if ("*".equals(moduleId)) {
                List<String> ids = new ArrayList<String>();
                Map<String, Object> dimensions = new LinkedHashMap<String, Object>();
                for (LabModule registered : LabRegistry.modules()) {
                    if (registered.enabled()) {
                        ids.add(registered.id());
                        Map<String, Object> dimInfo = registered.dimensionInfo();
                        if (dimInfo != null && !dimInfo.isEmpty()) {
                            dimensions.put(registered.id(), dimInfo);
                        }
                    }
                }
                Map<String, Object> wildcardSnapshot = new LinkedHashMap<String, Object>();
                wildcardSnapshot.put("modules", ids);
                wildcardSnapshot.put("dimensions", dimensions);
                response.put("snapshot", wildcardSnapshot);
                response.put("dimensions", dimensions);
                response.put("accepted", true);
            } else if (module == null || !module.enabled()) {
                response.put("error", "BLOCKED: unknown or disabled module");
            } else {
                artifact.put(
                    "module",
                    ArtifactIdentity.capture(module.getClass())
                        .asMap());
                if ("list".equals(action)) {
                    response.put("cases", module.cases());
                    response.put("accepted", true);
                } else if ("status".equals(action)) response.put("accepted", true);
                else if (Arrays.asList("run", "stop", "reset", "report")
                    .contains(action)) {
                        String[] tail = Arrays.copyOfRange(args, 1, args.length);
                        tail[0] = action;
                        module.execute(sender, tail, requestId);
                        response.put("accepted", true);
                    } else response.put("error", getCommandUsage(sender));
                response.put("snapshot", module.snapshot());
                Map<String, Object> dimInfo = module.dimensionInfo();
                if (dimInfo != null && !dimInfo.isEmpty()) {
                    response.put("dimInfo", dimInfo);
                }
                response.put("events", LabEvents.snapshot(module.id()));
            }
        } catch (RuntimeException failure) {
            response.put("accepted", false);
            response.put(
                "error",
                failure.getClass()
                    .getSimpleName() + ": "
                    + failure.getMessage());
            if (module != null) response.put("events", LabEvents.snapshot(module.id()));
        }
        response.put("eventStats", LabEvents.stats(moduleId));
        // UUID validation keeps every acknowledgement inside this fixed receipt directory.
        try {
            Path directory = receiptDirectory;
            Files.createDirectories(directory);
            Path target = directory.resolve(requestId + ".json");
            response.put("receiptPath", target.toString());
            AtomicFilePublisher.publishAtomic(
                target,
                JSON.toJson(response)
                    .getBytes(StandardCharsets.UTF_8));
        } catch (java.io.IOException failure) {
            response.put(
                "receiptError",
                failure.getClass()
                    .getSimpleName() + ": "
                    + failure.getMessage());
        }
        sender.addChatMessage(new ChatComponentText("[MIAO-TESTLAB] " + JSON.toJson(response)));
    }

    private void handleOpisCommand(ICommandSender sender, String[] args) {
        try {
            if (args.length < 2 || args[1] == null
                || args[1].trim()
                    .isEmpty()) {
                sendOpisMessage(sender, "error usage=/miaotest opis start|stop [outPath] [topLimit]");
                return;
            }
            String subAction = args[1].trim()
                .toLowerCase(Locale.ROOT);
            if ("start".equals(subAction)) {
                boolean ok = false;
                acquireOpisHolds();
                try {
                    ok = opisBridge.start();
                } catch (Throwable failure) {
                    sendOpisMessage(sender, "start ok=false error=" + formatThrowable(failure));
                    return;
                } finally {
                    if (!ok) {
                        releaseOpisHolds();
                    }
                }
                sendOpisMessage(sender, "start ok=" + ok);
                return;
            }
            if ("stop".equals(subAction)) {
                handleOpisStop(sender, args);
                return;
            }
            sendOpisMessage(
                sender,
                "error unknown_subcommand=" + sanitizeToken(subAction)
                    + " usage=/miaotest opis start|stop [outPath] [topLimit]");
        } catch (Throwable failure) {
            sendOpisMessage(sender, "error " + formatThrowable(failure));
        }
    }

    private void handleOpisStop(ICommandSender sender, String[] args) {
        String outPathRaw = null;
        int topLimit = DEFAULT_OPIS_TOP_LIMIT;
        String parseWarning = null;

        if (args.length == 3) {
            String arg2 = args[2] == null ? "" : args[2].trim();
            Integer maybeLimit = tryParseNonNegativeInt(arg2);
            if (maybeLimit != null) {
                topLimit = maybeLimit.intValue();
            } else if (!arg2.isEmpty() && !"none".equalsIgnoreCase(arg2) && !"-".equals(arg2)) {
                outPathRaw = arg2;
            }
        } else if (args.length >= 4) {
            String arg2 = args[2] == null ? "" : args[2].trim();
            if (!arg2.isEmpty() && !"none".equalsIgnoreCase(arg2) && !"-".equals(arg2)) {
                outPathRaw = arg2;
            }
            String arg3 = args[3] == null ? "" : args[3].trim();
            if (!arg3.isEmpty()) {
                Integer parsed = tryParseInt(arg3);
                if (parsed == null) {
                    parseWarning = "invalid_topLimit=" + sanitizeToken(arg3);
                } else {
                    topLimit = Math.max(0, parsed.intValue());
                }
            }
        }

        OpisProfiler.Snapshot snapshot;
        try {
            snapshot = opisBridge.stopAndCollect(topLimit);
        } catch (Throwable failure) {
            sendOpisMessage(
                sender,
                "stop available=false status=opis_error path=none error=" + formatThrowable(failure));
            return;
        } finally {
            releaseOpisHolds();
        }
        if (snapshot == null) {
            sendOpisMessage(sender, "stop available=false status=null_snapshot path=none");
            return;
        }

        String reportedPath = "none";
        String writeError = null;
        if (outPathRaw != null) {
            try {
                Path target = Paths.get(outPathRaw);
                writeUtf8Atomically(target, snapshot.toJson());
                reportedPath = outPathRaw;
            } catch (Throwable failure) {
                writeError = formatThrowable(failure);
            }
        }

        StringBuilder line = new StringBuilder();
        line.append("stop available=")
            .append(snapshot.available())
            .append(" status=")
            .append(sanitizeToken(snapshot.status()))
            .append(" path=")
            .append(sanitizeSingleLine(reportedPath));
        if (parseWarning != null) {
            line.append(" warning=")
                .append(parseWarning);
        }
        if (writeError != null) {
            line.append(" writeError=")
                .append(writeError);
        }
        String summary = sanitizeSingleLine(snapshot.summaryLine());
        if (!summary.isEmpty()) {
            line.append(" summary=")
                .append(summary);
        }
        sendOpisMessage(sender, line.toString());
    }

    private synchronized void acquireOpisHolds() {
        List<OpisHoldHook> hooks = new ArrayList<OpisHoldHook>();
        if (instanceHoldHook != null) {
            hooks.add(instanceHoldHook);
        }
        hooks.addAll(REGISTERED_OPIS_HOLD_HOOKS.values());
        for (OpisHoldHook hook : hooks) {
            try {
                hook.acquireHold("opis");
                activeOpisHolds.add(hook);
            } catch (RuntimeException ignored) {
                // Best-effort hold acquisition must not block OPIS commands
            }
        }
    }

    private synchronized void releaseOpisHolds() {
        if (activeOpisHolds.isEmpty()) return;
        List<OpisHoldHook> toRelease = new ArrayList<OpisHoldHook>(activeOpisHolds);
        activeOpisHolds.clear();
        for (int i = toRelease.size() - 1; i >= 0; i--) {
            try {
                toRelease.get(i)
                    .releaseHold("opis");
            } catch (RuntimeException ignored) {
                // Best-effort hold release must not mask stop results
            }
        }
    }

    static void writeUtf8Atomically(Path target, String content) throws IOException {
        Path normalized = target.toAbsolutePath()
            .normalize();
        Path parent = normalized.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        byte[] bytes = (content == null ? "" : content).getBytes(StandardCharsets.UTF_8);
        try {
            AtomicFilePublisher.publish(normalized, bytes);
        } catch (IOException atomicFailure) {
            Files.write(normalized, bytes);
        }
    }

    private static void sendOpisMessage(ICommandSender sender, String body) {
        if (sender != null) {
            sender.addChatMessage(new ChatComponentText(OPIS_PREFIX + sanitizeSingleLine(body)));
        }
    }

    private static Integer tryParseNonNegativeInt(String value) {
        if (value == null || value.isEmpty()) return null;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') return null;
        }
        return tryParseInt(value);
    }

    private static Integer tryParseInt(String value) {
        try {
            return Integer.valueOf(Integer.parseInt(value));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String sanitizeToken(String value) {
        String single = sanitizeSingleLine(value);
        if (single.isEmpty()) return "unknown";
        return single.replace(' ', '_');
    }

    private static String sanitizeSingleLine(String value) {
        if (value == null || value.isEmpty()) return "";
        return value.replace('\r', ' ')
            .replace('\n', ' ')
            .trim();
    }

    private static String formatThrowable(Throwable failure) {
        if (failure == null) return "unknown";
        String name = failure.getClass()
            .getSimpleName();
        String msg = sanitizeSingleLine(failure.getMessage());
        return msg.isEmpty() ? name : name + ":" + msg;
    }

    @SuppressWarnings("rawtypes")
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> ids = new ArrayList<String>();
            ids.add("opis");
            for (LabModule module : LabRegistry.modules()) if (module.enabled()) ids.add(module.id());
            return getListOfStringsMatchingLastWord(args, ids.toArray(new String[ids.size()]));
        }
        if (args.length == 2) {
            if ("opis".equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, "start", "stop");
            }
            return getListOfStringsMatchingLastWord(args, "list", "status", "run", "stop", "reset", "report");
        }
        return null;
    }
}

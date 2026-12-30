// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.recipe;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;

import com.miaokatze.miaokatzecore.ForgeServerFixture;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import gregtech.GTMod;
import gregtech.api.enums.ItemList;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTRecipeConstants;
import gregtech.common.GTProxy;

/** No game instance: exercise the engine and adapter with actual FML tick event values. */
public final class RecipeRegistrationContracts {

    public static void main(String[] args) throws Exception {
        if (!ForgeServerFixture.bootstrap(RecipeRegistrationContracts.class, args)) return;
        orderAndOnce();
        fixedGtStages();
        invalidAndLate();
        failure("recipes");
        failure("derived");
        failure("finalize");
        empty();
        physicalSide(Side.CLIENT);
        physicalSide(Side.SERVER);
        failedAdapterUnregisters();
        nativeAssemblyLineHooks();
        publicApi();
        nativeNonCellDelta();
        System.out.println("RecipeRegistrationContracts: PASS (assembly line, NonCell, first-tick order, sides, API)");
    }

    private static void nativeNonCellDelta() throws Exception {
        // This JavaExec has no mod discovery. Supply GT's owner flags without starting its event handlers.
        Field mods = Loader.class.getDeclaredField("namedMods");
        mods.setAccessible(true);
        mods.set(Loader.instance(), Collections.emptyMap());
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field singleton = unsafe.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        GTMod.proxy = (GTProxy) unsafe.getMethod("allocateInstance", Class.class)
            .invoke(singleton.get(null), GTProxy.class);
        ItemList.Cell_Empty.set(new ItemStack(Items.bucket));

        GTNonCellRecipes gt = new GTNonCellRecipes();
        RecipeMaps.coldTrapRecipes.add(bucketRecipe(750, false));
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        engine.register("consumer", () -> {
            RecipeMaps.coldTrapRecipes.add(bucketRecipe(2500, false));
            RecipeMaps.reactorProcessingUnitRecipes.add(bucketRecipe(2500, false));
            RecipeMaps.reactorProcessingUnitRecipes.add(bucketRecipe(5000, false));
            RecipeMaps.reactorProcessingUnitRecipes.add(bucketRecipe(10000, true));
        }, null);
        engine.run(gt::beforeMain, gt::derive, null);

        List<Integer> chances = new ArrayList<>();
        for (GTRecipe recipe : RecipeMaps.nuclearSaltProcessingPlantRecipes.getAllRecipes()) {
            check(
                recipe.mInputs.length == 0 && recipe.mFluidInputs.length == 1
                    && recipe.mFluidInputs[0].isFluidStackIdentical(FluidRegistry.getFluidStack("water", 1000))
                    && recipe.mOutputs.length == 1
                    && recipe.mOutputs[0].getItem() == Items.redstone,
                "NonCell converts the water bucket and removes the empty bucket");
            check(
                Boolean.FALSE.equals(recipe.getMetadata(GTRecipeConstants.SKIP_CELL_RECIPE_GENERATION)),
                "NonCell retains explicit source metadata");
            chances.add(recipe.getOutputChance(0));
        }
        Collections.sort(chances);
        check(chances.equals(Arrays.asList(2500, 5000)), "Expected NonCell chances [2500, 5000], got " + chances);
    }

    private static GTRecipe bucketRecipe(int chance, boolean skip) {
        return GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Items.water_bucket))
            .itemOutputs(new ItemStack(Items.redstone), new ItemStack(Items.bucket))
            .outputChances(chance, 10000)
            .metadata(GTRecipeConstants.SKIP_CELL_RECIPE_GENERATION, skip)
            .duration(120)
            .eut(30)
            .build()
            .get();
    }

    private static void fixedGtStages() {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        List<String> calls = new ArrayList<>();
        engine.register("first", () -> calls.add("first-main"), () -> calls.add("first-derived"));
        engine.register("second", () -> calls.add("second-main"), () -> calls.add("second-derived"));
        Runnable before = () -> calls.add("gt-before"), derived = () -> calls.add("gt-derived"),
            finish = () -> calls.add("finish");
        engine.run(before, derived, finish);
        engine.run(before, derived, finish);
        check(
            calls.equals(
                Arrays.asList(
                    "gt-before",
                    "first-main",
                    "second-main",
                    "gt-derived",
                    "first-derived",
                    "second-derived",
                    "finish")),
            "fixed GT stages preserve all-main/derived/finalizer order once");
        for (String phase : Arrays.asList("gt-before-main", "gt-derived")) {
            RecipeRegistrationEngine broken = new RecipeRegistrationEngine();
            List<String> after = new ArrayList<>();
            RuntimeException cause = new RuntimeException(phase);
            broken.register("owner", () -> after.add("main"), () -> after.add("derived"));
            Runnable failure = () -> { throw cause; };
            IllegalStateException error = expect(
                IllegalStateException.class,
                () -> broken.run(
                    phase.equals("gt-before-main") ? failure : () -> {},
                    phase.equals("gt-derived") ? failure : () -> {},
                    () -> after.add("finish")));
            check(
                error.getCause() == cause && error.getMessage()
                    .contains("phase=" + phase),
                "GT stage failure identity");
            check(
                !broken.isComplete() && !after.contains("derived") && !after.contains("finish"),
                "GT stage failure stops downstream work");
            broken.run(before, derived, finish);
            check(!broken.isComplete(), "failed GT stage cannot replay");
        }
    }

    private static void orderAndOnce() {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        List<String> calls = new ArrayList<>();
        engine.register("first", () -> calls.add("first-main"), () -> calls.add("first-derived"));
        List<String> snapshot = engine.registeredIds();
        engine.register("second", () -> calls.add("second-main"), null);
        engine.register("third", () -> calls.add("third-main"), () -> calls.add("third-derived"));
        check(calls.isEmpty() && !engine.isComplete(), "registration must not execute callbacks");
        check(snapshot.equals(Arrays.asList("first")), "diagnostic snapshot is detached");
        expect(UnsupportedOperationException.class, () -> snapshot.add("other"));
        Runnable finish = () -> calls.add("finish");
        engine.run(finish);
        engine.run(finish); // Includes subsequent worlds: there is no world lifecycle reset.
        check(
            calls.equals(
                Arrays.asList("first-main", "second-main", "third-main", "first-derived", "third-derived", "finish")),
            "all main callbacks precede all derived callbacks and one finalizer");
        check(engine.isComplete(), "success is complete");
        check(
            engine.registeredIds()
                .equals(Arrays.asList("first", "second", "third")),
            "IDs survive completion");
    }

    private static void invalidAndLate() {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        expect(IllegalArgumentException.class, () -> engine.register("", () -> {}, null));
        expect(NullPointerException.class, () -> engine.register("null_main", null, null));
        engine.register("same", () -> {
            IllegalStateException late = expect(
                IllegalStateException.class,
                () -> engine.register("inside", () -> {}, null));
            check(
                late.getMessage()
                    .contains("RUNNING"),
                "execution seals submissions before callbacks");
        }, null);
        expect(IllegalArgumentException.class, () -> engine.register("same", () -> {}, null));
        engine.run(() -> {});
        expect(IllegalStateException.class, () -> engine.register("after", () -> {}, null));
    }

    private static void failure(String phase) {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        List<String> calls = new ArrayList<>();
        RuntimeException cause = new RuntimeException("fixture");
        engine.register("broken", () -> {
            calls.add("main");
            if (phase.equals("recipes")) throw cause;
        }, () -> {
            calls.add("derived");
            if (phase.equals("derived")) throw cause;
        });
        engine.register("following", () -> calls.add("following-main"), () -> calls.add("following-derived"));
        IllegalStateException error = expect(IllegalStateException.class, () -> engine.run(() -> {
            calls.add("finish");
            throw cause;
        }));
        check(
            error.getMessage()
                .contains("phase=" + phase),
            "failure identifies phase");
        check(
            error.getMessage()
                .contains("id=" + (phase.equals("finalize") ? "miaokatzecore" : "broken")),
            "failure identifies ID");
        check(error.getCause() == cause && !engine.isComplete(), "original failure is preserved");
        List<String> atFailure = new ArrayList<>(calls);
        engine.run(() -> calls.add("retry"));
        check(calls.equals(atFailure), "failed pipeline never retries");
        check(!calls.contains("finish") || phase.equals("finalize"), "registration failure skips finalization");
        if (phase.equals("recipes")) check(calls.equals(Arrays.asList("main")), "main failure stops remaining work");
        if (phase.equals("derived")) check(
            calls.equals(Arrays.asList("main", "following-main", "derived")),
            "derived failure stops remaining work");
        IllegalStateException closed = expect(
            IllegalStateException.class,
            () -> engine.register("late", () -> {}, null));
        check(
            closed.getMessage()
                .contains("FAILED"),
            "failure state is sticky");
    }

    private static void empty() {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        AtomicInteger finishes = new AtomicInteger();
        engine.run(finishes::incrementAndGet);
        engine.run(finishes::incrementAndGet);
        check(engine.isComplete() && finishes.get() == 0, "empty pipeline seals without touching caches");
    }

    private static void physicalSide(Side side) {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        CountingBus bus = new CountingBus();
        AtomicInteger runs = new AtomicInteger(), finishes = new AtomicInteger();
        engine.register("consumer", runs::incrementAndGet, null);
        RecipeRegistrationLifecycle adapter = new RecipeRegistrationLifecycle(
            engine,
            side,
            bus,
            finishes::incrementAndGet);
        adapter.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.START));
        adapter.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
        if (side == Side.CLIENT) adapter.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        else adapter.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        check(runs.get() == 0 && bus.removals == 0, "wrong phase and physical side cannot execute or detach");
        // Simulates a later loadComplete handler submitting after the listener was prepared.
        engine.register("later", runs::incrementAndGet, null);
        if (side == Side.CLIENT) adapter.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        else adapter.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        check(runs.get() == 2 && finishes.get() == 1 && bus.removals == 1, "legal tick executes and unregisters");
        adapter.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        adapter.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        check(runs.get() == 2 && finishes.get() == 1, "later ticks and integrated server cannot replay");

        CountingBus emptyBus = new CountingBus();
        RecipeRegistrationLifecycle empty = new RecipeRegistrationLifecycle(
            new RecipeRegistrationEngine(),
            side,
            emptyBus,
            finishes::incrementAndGet);
        if (side == Side.CLIENT) empty.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        else empty.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        check(emptyBus.removals == 1 && finishes.get() == 1, "empty listener detaches without finalization");
    }

    private static void failedAdapterUnregisters() {
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        CountingBus bus = new CountingBus();
        engine.register("broken", () -> { throw new IllegalArgumentException("fixture"); }, null);
        RecipeRegistrationLifecycle adapter = new RecipeRegistrationLifecycle(engine, Side.CLIENT, bus, () -> {});
        expect(
            IllegalStateException.class,
            () -> adapter.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END)));
        check(bus.removals == 1 && !engine.isComplete(), "failed adapter detaches");
    }

    private static void nativeAssemblyLineHooks() {
        RecipeRegistrationEngine early = new RecipeRegistrationEngine("native-assembly-line");
        List<Runnable> gtHooks = new ArrayList<>();
        List<String> calls = new ArrayList<>();
        RecipeRegistrationLifecycle.installNativeAssemblyLine(early, () -> gtHooks);
        early.register("first", () -> {
            calls.add("first");
            IllegalStateException inside = expect(
                IllegalStateException.class,
                () -> early.register("inside", () -> {}, null));
            check(hasIdentity(inside, "inside"), "GT hook closes early submissions before executing consumers");
        }, null);
        IllegalArgumentException duplicate = expect(
            IllegalArgumentException.class,
            () -> early.register("first", () -> {}, null));
        check(hasIdentity(duplicate, "first"), "duplicate early ID identifies registration phase");
        early.register("second", () -> calls.add("second"), null);
        RecipeRegistrationLifecycle.installNativeAssemblyLine(early, () -> gtHooks);
        check(gtHooks.size() == 1 && calls.isEmpty(), "Core schedules one early hook without executing consumers");
        gtHooks.get(0)
            .run();
        IllegalStateException late = expect(IllegalStateException.class, () -> early.register("late", () -> {}, null));
        check(hasIdentity(late, "late"), "early submissions after GT are rejected");
        gtHooks.get(0)
            .run();
        check(calls.equals(Arrays.asList("first", "second")), "GT hook executes the early queue in order once");

        RecipeRegistrationEngine empty = new RecipeRegistrationEngine("native-assembly-line");
        List<Runnable> emptyHooks = new ArrayList<>();
        RecipeRegistrationLifecycle.installNativeAssemblyLine(empty, () -> emptyHooks);
        emptyHooks.get(0)
            .run();
        expect(IllegalStateException.class, () -> empty.register("late", () -> {}, null));

        RecipeRegistrationEngine unavailable = new RecipeRegistrationEngine("native-assembly-line");
        unavailable.register("no_gt_hook", () -> {}, null);
        IllegalStateException missing = expect(
            IllegalStateException.class,
            () -> RecipeRegistrationLifecycle.installNativeAssemblyLine(unavailable, () -> null));
        check(
            missing.getMessage()
                .contains("no_gt_hook"),
            "unavailable GT hook identifies submitted IDs");

        RecipeRegistrationEngine broken = new RecipeRegistrationEngine("native-assembly-line");
        List<Runnable> brokenHooks = new ArrayList<>();
        IllegalArgumentException cause = new IllegalArgumentException("fixture");
        broken.register("broken", () -> { throw cause; }, null);
        broken.register("after", () -> calls.add("after"), null);
        RecipeRegistrationLifecycle.installNativeAssemblyLine(broken, () -> brokenHooks);
        IllegalStateException failure = expect(IllegalStateException.class, brokenHooks.get(0));
        brokenHooks.get(0)
            .run();
        check(failure.getCause() == cause && hasIdentity(failure, "broken"), "early failure identifies its cause");
        check(!broken.isComplete() && !calls.contains("after"), "early failure stops registration without replay");
    }

    private static boolean hasIdentity(Throwable failure, String id) {
        return failure.getMessage()
            .contains("id=" + id)
            && failure.getMessage()
                .contains("phase=native-assembly-line");
    }

    private static void publicApi() {
        AtomicInteger called = new AtomicInteger();
        RecipeRegistration.register("two_args", () -> {
            called.incrementAndGet();
            diagnosticsDuringCallback();
        });
        AtomicInteger early = new AtomicInteger();
        RecipeRegistration.registerNativeAssemblyLine("two_args", early::incrementAndGet);
        List<Runnable> gtHooks = new ArrayList<>();
        RecipeRegistrationLifecycle.installNativeAssemblyLine(RecipeRegistration.NATIVE_ASSEMBLY_LINE, () -> gtHooks);
        check(early.get() == 0, "public native entry only enqueues");
        gtHooks.get(0)
            .run();
        check(early.get() == 1 && !RecipeRegistration.isComplete(), "early completion leaves first-tick API open");
        RecipeRegistration.register("three_args", called::incrementAndGet, null);
        check(called.get() == 0 && !RecipeRegistration.isComplete(), "public overloads only enqueue");
        check(
            RecipeRegistration.registeredIds()
                .equals(Arrays.asList("two_args", "three_args")),
            "public diagnostic order");
        RecipeRegistration.ENGINE.run(() -> {});
        check(called.get() == 2 && RecipeRegistration.isComplete(), "public completion follows engine");
    }

    private static void diagnosticsDuringCallback() {
        FutureTask<Boolean> diagnostics = new FutureTask<>(
            () -> RecipeRegistration.registeredIds()
                .equals(Arrays.asList("two_args", "three_args")) && !RecipeRegistration.isComplete());
        new Thread(diagnostics, "recipe-registration-diagnostics").start();
        try {
            check(diagnostics.get(2, TimeUnit.SECONDS), "worker reads public diagnostics while callback waits");
        } catch (InterruptedException interrupted) {
            Thread.currentThread()
                .interrupt();
            throw new AssertionError("Diagnostic wait interrupted", interrupted);
        } catch (ExecutionException | TimeoutException failure) {
            throw new AssertionError("Public diagnostics must not wait for the callback's engine monitor", failure);
        }
    }

    private static final class CountingBus extends EventBus {

        private int removals;

        @Override
        public void unregister(Object listener) {
            removals++;
            super.unregister(listener);
        }
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static <T extends Throwable> T expect(Class<T> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable failure) {
            if (type.isInstance(failure)) return type.cast(failure);
            throw new AssertionError("Expected " + type.getName(), failure);
        }
        throw new AssertionError("Expected " + type.getName());
    }
}

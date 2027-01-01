// SPDX-License-Identifier: AGPL-3.0-only

package com.miaokatze.miaokatzecore.mixin.structurelib;

import java.lang.ref.WeakReference;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnewhorizon.structurelib.ClientProxy;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.miaokatze.miaokatzecore.client.preview.StructureLibHintLifecycle;

@Mixin(value = ClientProxy.class, remap = false)
public abstract class MixinStructureLibHintEffects {

    @Shadow
    private static boolean allHintsDirty;

    /** Vanilla retains up to 4,000 effect particles in one layer. */
    @Unique
    private static final int CORE_HINT_EFFECT_BUDGET = 4000;

    @Unique
    private WeakReference<EntityPlayer> core$effectPlayer = new WeakReference<>(null);

    @Unique
    private int core$effectTick, core$remainingHintEffects;

    @Inject(
        method = "endHinting",
        at = @At(
            value = "INVOKE",
            target = "Lcom/gtnewhorizon/structurelib/ClientProxy$HintGroup;setCreationTime(I)V",
            shift = At.Shift.AFTER))
    private void core$publishHintGroup(CallbackInfo ci) {
        // Finishing a group can replace an old group even with no new hints to mark the list dirty.
        allHintsDirty = true;
        StructureLibHintLifecycle.groupPublished(() -> allHintsDirty = false);
    }

    // Limit only the effect submission. New code before or after it must still run.
    @WrapWithCondition(
        method = "hintParticleTinted(Lnet/minecraft/world/World;III[Lnet/minecraft/util/IIcon;[S)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/particle/EffectRenderer;addEffect(Lnet/minecraft/client/particle/EntityFX;)V",
            remap = true),
        require = 0)
    private boolean core$limitDecorativeEffects(EffectRenderer renderer, EntityFX effect) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null) return true;
        int tick = player.ticksExisted;
        if (core$effectPlayer.get() != player) {
            core$effectPlayer = new WeakReference<>(player);
            core$effectTick = tick;
            core$remainingHintEffects = CORE_HINT_EFFECT_BUDGET;
        } else if (core$effectTick != tick) {
            core$effectTick = tick;
            core$remainingHintEffects = CORE_HINT_EFFECT_BUDGET;
        }
        if (core$remainingHintEffects == 0) return false;
        core$remainingHintEffects--;
        return true;
    }
}

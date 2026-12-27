package com.smthsmoderation.mixin;

import com.smthsmoderation.config.ActionsManager;
import com.smthsmoderation.voice.VoiceMonitor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    /** Outlines talking players in their level colour, but only those in line of sight: no see-through walls. */
    @Inject(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;", at = @At("RETURN"))
    private void smthsmoderation$voiceOutline(Entity entity, float tickDelta, CallbackInfoReturnable<EntityRenderState> cir) {
        if (!(entity instanceof Player) || !ActionsManager.config.voice.glow) return;
        int color = VoiceMonitor.outline(entity.getUUID());
        if (color != 0 && cir.getReturnValue().outlineColor == 0) cir.getReturnValue().outlineColor = color;
    }
}

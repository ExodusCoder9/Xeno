package com.xeno.client.mixin.texture;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.xeno.client.common.render.texture.XenoAnimationStateExtension;
import com.xeno.client.common.render.texture.XenoSpriteTracker;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureAtlas.class)
public abstract class XenoTextureAtlasMixin {
    @Inject(method = "getSprite", at = @At("RETURN"))
    private void xeno$markSpriteActive(CallbackInfoReturnable<TextureAtlasSprite> cir) {
        XenoSpriteTracker.markActive(cir.getReturnValue());
    }

    @Redirect(
        method = "cycleAnimationFrames",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/SpriteContents$AnimationState;tick()V"
        )
    )
    private void xeno$skipInactiveTick(SpriteContents.AnimationState state) {
        if (((XenoAnimationStateExtension) state).xeno$shouldTick()) {
            state.tick();
        }
    }

    @Redirect(
        method = "uploadAnimationFrames",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/SpriteContents$AnimationState;drawToAtlas(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V"
        )
    )
    private void xeno$skipInactiveDraw(SpriteContents.AnimationState state, RenderPass renderPass, GpuBufferSlice ubo) {
        if (((XenoAnimationStateExtension) state).xeno$shouldDraw()) {
            state.drawToAtlas(renderPass, ubo);
        }
    }
}

package com.xeno.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.xeno.client.common.render.texture.XenoSpriteTracker;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class XenoScreenEffectRendererMixin {
    @Inject(method = "submitFire", at = @At("HEAD"))
    private static void xeno$markFireSpriteActive(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, TextureAtlasSprite sprite, CallbackInfo ci) {
        XenoSpriteTracker.markActive(sprite);
    }
}

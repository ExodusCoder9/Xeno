package com.xeno.client.mixin.texture;

import com.xeno.client.common.render.texture.XenoAnimationStateExtension;
import com.xeno.client.common.render.texture.XenoSpriteContentsExtension;
import com.xeno.client.common.render.texture.XenoSpriteTracker;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SpriteContents.AnimationState.class)
public abstract class XenoAnimationStateMixin implements XenoAnimationStateExtension {
    @Unique
    private SpriteContents xeno$owner;

    @Unique
    private boolean xeno$activeThisTick = true;

    @Override
    public void xeno$setOwner(SpriteContents owner) {
        this.xeno$owner = owner;
    }

    @Override
    public boolean xeno$shouldTick() {
        if (!XenoSpriteTracker.isAnimationCullingEnabled()
                || this.xeno$owner == null
                || !this.xeno$owner.name().getPath().startsWith("block/")) {
            this.xeno$activeThisTick = true;
            return true;
        }
        XenoSpriteContentsExtension ext = (XenoSpriteContentsExtension) this.xeno$owner;
        boolean active = ext.xeno$isActive();
        ext.xeno$setActive(false);
        this.xeno$activeThisTick = active;
        return active;
    }

    @Override
    public boolean xeno$shouldDraw() {
        return !XenoSpriteTracker.isAnimationCullingEnabled()
                || this.xeno$owner == null
                || !this.xeno$owner.name().getPath().startsWith("block/")
                || this.xeno$activeThisTick;
    }
}

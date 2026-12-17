package com.xeno.client.mixin.render;

import com.xeno.client.common.render.XenoRenderFramePool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.BitSet;

@Mixin(targets = "com.mojang.blaze3d.framegraph.FrameGraphBuilder$Pass")
public abstract class XenoFrameGraphPassMixin {

    @Redirect(
            method = "<init>",
            at = @At(value = "NEW", target = "()Ljava/util/BitSet;")
    )
    private BitSet xeno$borrowBitSet() {
        return XenoRenderFramePool.get().borrowBitSet();
    }

    @Redirect(
            method = "<init>",
            at = @At(value = "NEW", target = "()Ljava/util/ArrayList;")
    )
    private ArrayList<?> xeno$borrowArrayList() {
        return XenoRenderFramePool.get().borrowArrayList();
    }
}

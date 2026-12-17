package com.xeno.client.mixin.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GlyphRenderState.class)
public abstract class XenoGlyphRenderStateMixin {
    @Unique
    private static final ThreadLocal<Matrix4f> XENO_SCRATCH_MAT4 = ThreadLocal.withInitial(Matrix4f::new);

    @Shadow @Final private Matrix3x2fc pose;
    @Shadow @Final private TextRenderable renderable;

    /**
     * @author ExodusCoder9
     * @reason buildVertices
     */
    @Overwrite
    public void buildVertices(VertexConsumer consumer) {
        Matrix4f mat = XENO_SCRATCH_MAT4.get().identity().mul(this.pose);
        this.renderable.render(mat, consumer, 15728880, true);
    }
}

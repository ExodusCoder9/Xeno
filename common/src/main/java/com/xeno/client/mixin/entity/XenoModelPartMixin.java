package com.xeno.client.mixin.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.Map;

@Mixin(ModelPart.class)
public abstract class XenoModelPartMixin {

    @Unique
    private static final ModelPart[] XENO$EMPTY_CHILDREN = new ModelPart[0];

    @Unique
    private static final ThreadLocal<Quaternionf> XENO$SCRATCH_QUAT = ThreadLocal.withInitial(Quaternionf::new);

    @Shadow
    public boolean visible;

    @Shadow
    public boolean skipDraw;

    @Shadow
    @Final
    private List<ModelPart.Cube> cubes;

    @Shadow
    @Final
    private Map<String, ModelPart> children;

    @Shadow
    public abstract void translateAndRotate(PoseStack poseStack);

    @Shadow
    protected abstract void compile(PoseStack.Pose pose, VertexConsumer builder, int lightCoords, int overlayCoords, int color);

    @Unique
    private ModelPart[] xeno$childrenArray;

    @Redirect(
            method = "translateAndRotate",
            at = @At(value = "NEW", target = "()Lorg/joml/Quaternionf;")
    )
    private Quaternionf xeno$reuseTranslateQuaternion() {
        return XENO$SCRATCH_QUAT.get();
    }

    /**
     * @author Xeno
     * @reason render
     */
    @Overwrite
    public void render(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        if (!this.visible) {
            return;
        }
        if (this.cubes.isEmpty() && this.children.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        this.translateAndRotate(poseStack);
        if (!this.skipDraw) {
            this.compile(poseStack.last(), buffer, packedLight, packedOverlay, color);
        }
        ModelPart[] childrenArr = this.xeno$childrenArray;
        if (childrenArr == null) {
            childrenArr = this.children.isEmpty()
                    ? XENO$EMPTY_CHILDREN
                    : this.children.values().toArray(new ModelPart[0]);
            this.xeno$childrenArray = childrenArr;
        }
        for (int i = 0, len = childrenArr.length; i < len; i++) {
            childrenArr[i].render(poseStack, buffer, packedLight, packedOverlay, color);
        }
        poseStack.popPose();
    }
}

package com.xeno.client.mixin.render;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BlockEntityRenderer.class)
public interface XenoBlockEntityRendererMixin<T extends BlockEntity> {

    @Shadow
    int getViewDistance();

    /**
     * @author Xeno
     * @reason shouldRender
     */
    @Overwrite
    default boolean shouldRender(T blockEntity, Vec3 cameraPos) {
        BlockPos pos = blockEntity.getBlockPos();
        double dx = (pos.getX() + 0.5) - cameraPos.x;
        double dy = (pos.getY() + 0.5) - cameraPos.y;
        double dz = (pos.getZ() + 0.5) - cameraPos.z;
        double dist = this.getViewDistance();
        return dx * dx + dy * dy + dz * dz < dist * dist;
    }
}

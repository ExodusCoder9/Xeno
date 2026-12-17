package com.xeno.client.mixin.world;

import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VoxelShape.class)
public interface XenoVoxelShapeAccessor {
    @Accessor("shape")
    DiscreteVoxelShape xeno$getShape();
}

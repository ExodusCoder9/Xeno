package com.xeno.client.mixin.world;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.CubePointRange;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CubeVoxelShape.class)
public abstract class XenoCubeVoxelShapeMixin {
    @Unique
    private static final CubePointRange[] XENO_CACHED_RANGES = new CubePointRange[17];

    static {
        for (int i = 1; i < XENO_CACHED_RANGES.length; i++) {
            XENO_CACHED_RANGES[i] = new CubePointRange(i);
        }
    }

    /**
     * @author ExodusCoder9
     * @reason getCoords
     */
    @Overwrite
    public DoubleList getCoords(Direction.Axis axis) {
        int size = ((XenoVoxelShapeAccessor) this).xeno$getShape().getSize(axis);
        if (size >= 1 && size < XENO_CACHED_RANGES.length) {
            return XENO_CACHED_RANGES[size];
        }
        return new CubePointRange(size);
    }
}

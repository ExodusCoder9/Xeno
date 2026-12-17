package com.xeno.client.common.world;

import net.minecraft.world.attribute.SpatialAttributeInterpolator;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public interface XenoValueSamplerAccess<Value> {
    boolean xeno$isAffectedByPosition();

    Value xeno$getDimensionValue();

    Value xeno$getValue(Vec3 pos, @Nullable SpatialAttributeInterpolator interpolator);
}

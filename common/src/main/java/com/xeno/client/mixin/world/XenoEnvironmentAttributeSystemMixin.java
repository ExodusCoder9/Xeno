package com.xeno.client.mixin.world;

import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.world.XenoValueSamplerAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Map;

@Mixin(EnvironmentAttributeSystem.class)
public abstract class XenoEnvironmentAttributeSystemMixin implements EnvironmentAttributeReader {
    @Unique
    private static final ThreadLocal<Vec3> XENO_SCRATCH_VEC3 =
            ThreadLocal.withInitial(() -> new Vec3(0.0, 0.0, 0.0));

    @Shadow
    @Final
    private Map<EnvironmentAttribute<?>, ?> attributeSamplers;

    @Override
    @SuppressWarnings("unchecked")
    public <Value> @NonNull Value getValue(@NonNull EnvironmentAttribute<Value> attribute, @NonNull BlockPos pos) {
        XenoValueSamplerAccess<Value> sampler =
                (XenoValueSamplerAccess<Value>) this.attributeSamplers.get(attribute);
        if (sampler == null) {
            return attribute.defaultValue();
        }
        if (!sampler.xeno$isAffectedByPosition()) {
            return sampler.xeno$getDimensionValue();
        }
        Vec3 scratch = XENO_SCRATCH_VEC3.get();
        MemoryAccess.setVec3(scratch, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        return sampler.xeno$getValue(scratch, null);
    }
}

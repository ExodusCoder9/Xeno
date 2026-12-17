package com.xeno.client.mixin.world;

import com.xeno.client.common.world.XenoValueSamplerAccess;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeLayer;
import net.minecraft.world.attribute.SpatialAttributeInterpolator;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(targets = "net.minecraft.world.attribute.EnvironmentAttributeSystem$ValueSampler")
public abstract class XenoValueSamplerMixin<Value> implements XenoValueSamplerAccess<Value> {
    @Shadow @Final private EnvironmentAttribute<Value> attribute;
    @Shadow @Final private Value baseValue;
    @Shadow private List<EnvironmentAttributeLayer<Value>> layers;
    @Shadow @Final private boolean isAffectedByPosition;
    @Shadow private int cacheTickId;

    @Shadow public abstract Value getDimensionValue();
    @Shadow public abstract Value getValue(Vec3 pos, @Nullable SpatialAttributeInterpolator biomeInterpolator);

    @Override
    public boolean xeno$isAffectedByPosition() {
        return this.isAffectedByPosition;
    }

    @Override
    public Value xeno$getDimensionValue() {
        return this.getDimensionValue();
    }

    @Override
    public Value xeno$getValue(Vec3 pos, @Nullable SpatialAttributeInterpolator interpolator) {
        return this.getValue(pos, interpolator);
    }

    /**
     * @author ExodusCoder9
     * @reason computeValuePositional
     */
    @Overwrite
    private Value computeValuePositional(Vec3 pos, @Nullable SpatialAttributeInterpolator interpolator) {
        Value result = this.baseValue;
        List<EnvironmentAttributeLayer<Value>> layers = this.layers;
        for (int i = 0, len = layers.size(); i < len; i++) {
            EnvironmentAttributeLayer<Value> layer = layers.get(i);
            if (layer instanceof EnvironmentAttributeLayer.Constant<Value> constant) {
                result = constant.applyConstant(result);
            } else if (layer instanceof EnvironmentAttributeLayer.TimeBased<Value> timeBased) {
                result = timeBased.applyTimeBased(result, this.cacheTickId);
            } else if (layer instanceof EnvironmentAttributeLayer.Positional<Value> positional) {
                result = positional.applyPositional(result, pos, interpolator);
            }
        }
        return this.attribute.sanitizeValue(result);
    }
}

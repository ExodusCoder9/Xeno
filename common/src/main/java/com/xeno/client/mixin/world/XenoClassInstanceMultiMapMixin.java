package com.xeno.client.mixin.world;

import net.minecraft.util.ClassInstanceMultiMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.AbstractCollection;
import java.util.List;
import java.util.function.Consumer;

@Mixin(ClassInstanceMultiMap.class)
public abstract class XenoClassInstanceMultiMapMixin<T> extends AbstractCollection<T> {
    @Shadow @Final private List<T> allInstances;

    @Override
    public void forEach(Consumer<? super T> action) {
        List<T> list = this.allInstances;
        for (int i = 0, len = list.size(); i < len; i++) {
            action.accept(list.get(i));
        }
    }
}

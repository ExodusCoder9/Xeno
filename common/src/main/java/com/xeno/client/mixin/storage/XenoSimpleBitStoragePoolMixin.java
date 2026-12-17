package com.xeno.client.mixin.storage;

import com.xeno.client.common.memory.XenoLongArrayPool;
import net.minecraft.util.BitStorage;
import net.minecraft.util.SimpleBitStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SimpleBitStorage.class)
public abstract class XenoSimpleBitStoragePoolMixin {
    @Shadow @Final private long[] data;
    @Shadow @Final private int bits;
    @Shadow @Final private int size;

    /**
     * @author ExodusCoder9
     * @reason copy
     */
    @Overwrite
    public BitStorage copy() {
        long[] src = this.data;
        long[] dst = XenoLongArrayPool.isCopying()
                ? XenoLongArrayPool.acquire(src.length)
                : new long[src.length];
        System.arraycopy(src, 0, dst, 0, src.length);
        return new SimpleBitStorage(this.bits, this.size, dst);
    }
}

package com.xeno.client.mixin.world;

import com.xeno.client.common.world.XenoDataLayerStorageMapAccess;
import com.xeno.client.common.world.XenoSkyStorageMapAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Objects;
import java.util.concurrent.locks.StampedLock;
import java.util.function.LongConsumer;

@Mixin(DataLayerStorageMap.class)
public abstract class XenoDataLayerStorageMapMixin implements XenoDataLayerStorageMapAccess {
    @Shadow @Final private long[] lastSectionKeys;
    @Shadow @Final private DataLayer[] lastSections;
    @Shadow private boolean cacheEnabled;
    @Shadow @Final protected Long2ObjectOpenHashMap<DataLayer> map;

    @Unique
    private @Nullable StampedLock xeno$lock;
    @Unique
    private @Nullable Long2ObjectOpenHashMap<DataLayer> xeno$syncSrcMap;
    @Unique
    private final LongConsumer xeno$deltaConsumer = this::xeno$applyDeltaKey;

    @Override
    public Long2ObjectOpenHashMap<DataLayer> xeno$getMap() {
        return this.map;
    }

    @Override
    public void xeno$enableConcurrentSync() {
        if (this.xeno$lock == null) {
            this.xeno$lock = new StampedLock();
        }
    }

    @Override
    public @Nullable StampedLock xeno$getLock() {
        return this.xeno$lock;
    }

    @Unique
    private void xeno$applyDeltaKey(long key) {
        DataLayer layer = Objects.requireNonNull(this.xeno$syncSrcMap).get(key);
        if (layer == null) {
            this.map.remove(key);
        } else {
            this.map.put(key, layer);
        }
    }

    @Override
    public void xeno$syncFrom(XenoDataLayerStorageMapAccess src, LongSet changedSections, @Nullable LongSet dirtyTopColumns) {
        StampedLock lock = this.xeno$lock;
        long stamp = lock != null ? lock.writeLock() : 0L;
        try {
            this.xeno$syncSrcMap = src.xeno$getMap();
            changedSections.forEach(this.xeno$deltaConsumer);
            this.xeno$syncSrcMap = null;
            if (this instanceof XenoSkyStorageMapAccess skyDst && src instanceof XenoSkyStorageMapAccess skySrc) {
                skyDst.xeno$syncSkyMeta(skySrc, changedSections, dirtyTopColumns);
            }
        } finally {
            if (lock != null) {
                lock.unlockWrite(stamp);
            }
        }
    }

    /**
     * @author ExodusCoder9
     * @reason hasLayer
     */
    @Overwrite
    public boolean hasLayer(long sectionPos) {
        StampedLock lock = this.xeno$lock;
        if (lock != null) {
            long stamp = lock.readLock();
            try {
                return this.map.containsKey(sectionPos);
            } finally {
                lock.unlockRead(stamp);
            }
        }
        return this.map.containsKey(sectionPos);
    }

    /**
     * @author ExodusCoder9
     * @reason getLayer
     */
    @Overwrite
    public @Nullable DataLayer getLayer(long sectionPos) {
        StampedLock lock = this.xeno$lock;
        if (lock != null) {
            long stamp = lock.readLock();
            try {
                return this.map.get(sectionPos);
            } finally {
                lock.unlockRead(stamp);
            }
        }
        if (this.cacheEnabled) {
            for (int i = 0; i < 2; i++) {
                if (sectionPos == this.lastSectionKeys[i]) {
                    return this.lastSections[i];
                }
            }
        }
        DataLayer layer = this.map.get(sectionPos);
        if (layer != null && this.cacheEnabled) {
            this.lastSectionKeys[1] = this.lastSectionKeys[0];
            this.lastSections[1] = this.lastSections[0];
            this.lastSectionKeys[0] = sectionPos;
            this.lastSections[0] = layer;
        }
        return layer;
    }
}

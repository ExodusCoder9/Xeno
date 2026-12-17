package com.xeno.client.common.world;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.chunk.DataLayer;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.locks.StampedLock;

public interface XenoDataLayerStorageMapAccess {
    Long2ObjectOpenHashMap<DataLayer> xeno$getMap();

    void xeno$enableConcurrentSync();

    @Nullable StampedLock xeno$getLock();

    void xeno$syncFrom(XenoDataLayerStorageMapAccess src, LongSet changedSections, @Nullable LongSet dirtyTopColumns);
}

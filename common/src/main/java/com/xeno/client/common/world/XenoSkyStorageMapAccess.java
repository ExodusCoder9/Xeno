package com.xeno.client.common.world;

import it.unimi.dsi.fastutil.longs.LongSet;
import org.jetbrains.annotations.Nullable;

public interface XenoSkyStorageMapAccess {
    void xeno$syncSkyMeta(XenoSkyStorageMapAccess src, LongSet changedSections, @Nullable LongSet dirtyTopColumns);

    int xeno$getTopSectionSafe(long zeroNode);
}

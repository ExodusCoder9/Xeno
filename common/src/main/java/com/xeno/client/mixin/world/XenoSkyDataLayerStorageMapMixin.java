package com.xeno.client.mixin.world;

import com.xeno.client.common.world.XenoDataLayerStorageMapAccess;
import com.xeno.client.common.world.XenoSkyStorageMapAccess;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.SectionPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Objects;
import java.util.concurrent.locks.StampedLock;
import java.util.function.LongConsumer;

@Mixin(targets = "net.minecraft.world.level.lighting.SkyLightSectionStorage$SkyDataLayerStorageMap")
public abstract class XenoSkyDataLayerStorageMapMixin implements XenoSkyStorageMapAccess {
    @Shadow private int currentLowestY;
    @Shadow @Final private Long2IntOpenHashMap topSections;

    @Unique
    private @Nullable Long2IntOpenHashMap xeno$srcTopSections;
    @Unique
    private final LongConsumer xeno$sectionColumnConsumer = this::xeno$syncColumnFromSection;
    @Unique
    private final LongConsumer xeno$zeroColumnConsumer = this::xeno$syncZeroColumn;

    @Unique
    private void xeno$syncColumnFromSection(long sectionPos) {
        this.xeno$syncZeroColumn(SectionPos.getZeroNode(sectionPos));
    }

    @Unique
    private void xeno$syncZeroColumn(long zeroNode) {
        Long2IntOpenHashMap src = this.xeno$srcTopSections;
        if (Objects.requireNonNull(src).containsKey(zeroNode)) {
            this.topSections.put(zeroNode, src.get(zeroNode));
        } else {
            this.topSections.remove(zeroNode);
        }
    }

    @Unique
    private int xeno$getCurrentLowestY() {
        return this.currentLowestY;
    }

    @Unique
    private Long2IntOpenHashMap xeno$getTopSections() {
        return this.topSections;
    }

    @Override
    public void xeno$syncSkyMeta(XenoSkyStorageMapAccess src, LongSet changedSections, @Nullable LongSet dirtyTopColumns) {
        XenoSkyDataLayerStorageMapMixin srcMixin = (XenoSkyDataLayerStorageMapMixin) src;
        int lowestY = srcMixin.xeno$getCurrentLowestY();
        this.currentLowestY = lowestY;
        this.topSections.defaultReturnValue(lowestY);
        this.xeno$srcTopSections = srcMixin.xeno$getTopSections();
        changedSections.forEach(this.xeno$sectionColumnConsumer);
        if (dirtyTopColumns != null && !dirtyTopColumns.isEmpty()) {
            dirtyTopColumns.forEach(this.xeno$zeroColumnConsumer);
        }
        this.xeno$srcTopSections = null;
    }

    @Override
    public int xeno$getTopSectionSafe(long zeroNode) {
        StampedLock lock = ((XenoDataLayerStorageMapAccess) this).xeno$getLock();
        if (lock != null) {
            long stamp = lock.readLock();
            try {
                return this.topSections.get(zeroNode);
            } finally {
                lock.unlockRead(stamp);
            }
        }
        return this.topSections.get(zeroNode);
    }
}

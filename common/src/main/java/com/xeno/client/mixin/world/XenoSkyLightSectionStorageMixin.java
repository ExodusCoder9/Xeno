package com.xeno.client.mixin.world;

import com.xeno.client.common.world.XenoSkyColumnTrackerAccess;
import com.xeno.client.common.world.XenoSkyStorageMapAccess;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.lighting.SkyLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyLightSectionStorage.class)
public abstract class XenoSkyLightSectionStorageMixin implements XenoSkyColumnTrackerAccess {
    @Unique
    private final LongOpenHashSet xeno$dirtyTopColumns = new LongOpenHashSet();

    @Override
    public LongSet xeno$getDirtyTopColumns() {
        return this.xeno$dirtyTopColumns;
    }

    @Inject(method = "onNodeAdded", at = @At("TAIL"))
    private void xeno$trackAddedTopColumn(long sectionNode, CallbackInfo ci) {
        this.xeno$dirtyTopColumns.add(SectionPos.getZeroNode(sectionNode));
    }

    @Inject(method = "onNodeRemoved", at = @At("TAIL"))
    private void xeno$trackRemovedTopColumn(long sectionNode, CallbackInfo ci) {
        this.xeno$dirtyTopColumns.add(SectionPos.getZeroNode(sectionNode));
    }

    @Redirect(
        method = "getLightValue(JZ)I",
        at = @At(
            value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/longs/Long2IntOpenHashMap;get(J)I"
        )
    )
    private int xeno$readTopSectionLocked(Long2IntOpenHashMap map, long k, long blockNode, boolean updating) {
        if (!updating) {
            return ((XenoSkyStorageMapAccess) ((XenoLayerLightSectionStorageAccessor) this).xeno$getVisibleSectionData())
                    .xeno$getTopSectionSafe(k);
        }
        return map.get(k);
    }
}

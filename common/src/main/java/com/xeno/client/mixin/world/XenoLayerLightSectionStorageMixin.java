package com.xeno.client.mixin.world;

import com.xeno.client.common.world.XenoDataLayerStorageMapAccess;
import com.xeno.client.common.world.XenoSkyColumnTrackerAccess;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.LongConsumer;

@Mixin(LayerLightSectionStorage.class)
public abstract class XenoLayerLightSectionStorageMixin {
    @Shadow @Final private LightLayer layer;
    @Shadow @Final protected LightChunkGetter chunkSource;
    @Shadow protected volatile DataLayerStorageMap<?> visibleSectionData;
    @Shadow @Final protected DataLayerStorageMap<?> updatingSectionData;
    @Shadow @Final protected LongSet changedSections;
    @Shadow @Final protected LongSet sectionsAffectedByLightUpdates;

    @Unique
    private LevelExtractor xeno$clientExtractor;
    @Unique
    private final LongConsumer xeno$clientLightUpdateConsumer = k ->
            this.xeno$clientExtractor.setSectionDirty(SectionPos.x(k), SectionPos.y(k), SectionPos.z(k));
    @Unique
    private final LongConsumer xeno$serverLightUpdateConsumer = k ->
            this.chunkSource.onLightUpdate(this.layer, SectionPos.of(k));

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$enableConcurrentVisibleMap(CallbackInfo ci) {
        ((XenoDataLayerStorageMapAccess) this.visibleSectionData).xeno$enableConcurrentSync();
    }

    /**
     * @author ExodusCoder9
     * @reason swapSectionMap
     */
    @Overwrite
    protected void swapSectionMap() {
        LongSet dirtyColumns = (this instanceof XenoSkyColumnTrackerAccess tracker)
                ? tracker.xeno$getDirtyTopColumns()
                : null;
        if (!this.changedSections.isEmpty() || (dirtyColumns != null && !dirtyColumns.isEmpty())) {
            ((XenoDataLayerStorageMapAccess) this.visibleSectionData).xeno$syncFrom(
                    (XenoDataLayerStorageMapAccess) this.updatingSectionData,
                    this.changedSections,
                    dirtyColumns
            );
            this.changedSections.clear();
            if (dirtyColumns != null) {
                dirtyColumns.clear();
            }
        }
        if (!this.sectionsAffectedByLightUpdates.isEmpty()) {
            if (this.chunkSource instanceof ClientChunkCache) {
                this.xeno$clientExtractor = Minecraft.getInstance().levelExtractor;
                this.sectionsAffectedByLightUpdates.forEach(this.xeno$clientLightUpdateConsumer);
                this.xeno$clientExtractor = null;
            } else {
                this.sectionsAffectedByLightUpdates.forEach(this.xeno$serverLightUpdateConsumer);
            }
            this.sectionsAffectedByLightUpdates.clear();
        }
    }
}

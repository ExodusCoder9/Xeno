/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3 as
 * published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional Permission under GNU GPL version 3 section 7:
 * This program is subject to The Linking Exception; see the LICENSE
 * file in the root of this repository for the full exception terms.
 */

package com.xeno.client.mixin.render;

import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectBidirectionalIterator;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Mixin(SubmitNodeStorage.class)
public abstract class XenoSubmitNodeStorageMixin {
    @Shadow
    @Final
    private Int2ObjectAVLTreeMap<SubmitNodeCollection> submitsPerOrder;

    @Shadow
    @Final
    private TranslucentFeatureRenderPhase seeThrough;

    @Shadow
    private boolean useImprovedTransparency;

    @Unique
    private static final int XENO$MAX_RETAINED_ORDERS = 32;

    @Unique
    private final ArrayList<SubmitNodeCollection> xeno$collections = new ArrayList<>(4);

    @Unique
    private boolean xeno$collectionsDirty;

    /**
     * @author ExodusCoder9
     * @reason order
     */
    @Overwrite
    public SubmitNodeCollection order(int order) {
        SubmitNodeCollection collection = this.submitsPerOrder.get(order);
        if (collection == null) {
            collection = new SubmitNodeCollection(this.useImprovedTransparency, this.seeThrough);
            this.submitsPerOrder.put(order, collection);
            this.xeno$collectionsDirty = true;
        }
        return collection;
    }

    @Inject(method = "setUseImprovedTransparency", at = @At("TAIL"))
    private void xeno$syncClearedOrders(boolean useImprovedTransparency, CallbackInfo ci) {
        if (this.submitsPerOrder.isEmpty()) {
            this.xeno$collections.clear();
            this.xeno$collectionsDirty = false;
        }
    }

    @Unique
    private void xeno$rebuildCollections() {
        this.xeno$collections.clear();
        for (SubmitNodeCollection collection : this.submitsPerOrder.values()) {
            this.xeno$collections.add(collection);
        }
        this.xeno$collectionsDirty = false;
    }

    /**
     * @author ExodusCoder9
     * @reason drainPhases
     */
    @Overwrite
    public void drainPhases(Consumer<FeatureRenderPhase<?>> consumer) {
        if (this.xeno$collectionsDirty) {
            this.xeno$rebuildCollections();
        }
        ArrayList<SubmitNodeCollection> collections = this.xeno$collections;
        if (collections.size() <= XENO$MAX_RETAINED_ORDERS) {
            for (int i = 0, len = collections.size(); i < len; i++) {
                List<FeatureRenderPhase<?>> phases = collections.get(i).allPhases();
                for (int p = 0, pLen = phases.size(); p < pLen; p++) {
                    FeatureRenderPhase<?> phase = phases.get(p);
                    if (!phase.isEmpty()) {
                        consumer.accept(phase);
                    }
                }
            }
        } else {
            ObjectBidirectionalIterator<Int2ObjectMap.Entry<SubmitNodeCollection>> it =
                    this.submitsPerOrder.int2ObjectEntrySet().iterator();
            while (it.hasNext()) {
                SubmitNodeCollection collection = it.next().getValue();
                boolean allEmpty = true;
                List<FeatureRenderPhase<?>> phases = collection.allPhases();
                for (int p = 0, pLen = phases.size(); p < pLen; p++) {
                    FeatureRenderPhase<?> phase = phases.get(p);
                    if (!phase.isEmpty()) {
                        consumer.accept(phase);
                        allEmpty = false;
                    }
                }
                if (allEmpty) {
                    it.remove();
                    this.xeno$collectionsDirty = true;
                }
            }
        }

        if (!this.seeThrough.isEmpty()) {
            consumer.accept(this.seeThrough);
        }
    }
}

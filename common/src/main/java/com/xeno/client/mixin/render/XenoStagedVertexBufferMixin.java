package com.xeno.client.mixin.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.xeno.client.common.render.entity.XenoBufferWriter;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.jetbrains.annotations.Nullable;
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

@Mixin(StagedVertexBuffer.class)
public abstract class XenoStagedVertexBufferMixin {
    @Unique
    private final ArrayList<BufferBuilder> xeno$builderPool = new ArrayList<>();

    @Unique
    private final ArrayList<StagedVertexBuffer.Draw> xeno$drawPool = new ArrayList<>(64);

    @Unique
    private int xeno$drawPoolCursor = 0;

    @Shadow @Final private ByteBufferBuilder stagingBuffer;
    @Shadow @Final private List<StagedVertexBuffer.Draw> draws;
    @Shadow private @Nullable GpuBuffer currentVertexBuffer;
    @Shadow private @Nullable StagedVertexBuffer.Draw lastBuildingDraw;
    @Shadow private @Nullable BufferBuilder lastVertexBuilder;

    @Shadow protected abstract void finishLastVertexBuilder();

    /**
     * @author ExodusCoder9
     * @reason appendDraw
     */
    @Overwrite
    public StagedVertexBuffer.Draw appendDraw(
            VertexFormat format,
            PrimitiveTopology primitiveTopology,
            @Nullable VertexSorting quadSorting
    ) {
        if (this.currentVertexBuffer != null) {
            throw new IllegalStateException("Cannot append draw after upload");
        }
        if (quadSorting != null && primitiveTopology != PrimitiveTopology.QUADS) {
            throw new IllegalArgumentException("Sorting can only be used with QUADS topology, got " + primitiveTopology);
        }
        StagedVertexBuffer.Draw draw;
        if (this.xeno$drawPoolCursor < this.xeno$drawPool.size()) {
            draw = this.xeno$drawPool.get(this.xeno$drawPoolCursor++);
            XenoStagedVertexBufferDrawAccessor acc = (XenoStagedVertexBufferDrawAccessor) draw;
            acc.xeno$setFormat(format);
            acc.xeno$setPrimitiveTopology(primitiveTopology);
            acc.xeno$setQuadSorting(quadSorting);
            acc.xeno$setVertexBufferSize(0);
            acc.xeno$setVertexCount(0);
            acc.xeno$setIndexCount(0);
            acc.xeno$setVertexOffset(0);
            acc.xeno$setIndexOffset(0);
            List<ByteBufferBuilder.Result> slices = acc.xeno$getVertexBufferSlices();
            if (!slices.isEmpty()) {
                for (int i = 0, len = slices.size(); i < len; i++) {
                    slices.get(i).close();
                }
                slices.clear();
            }
        } else {
            draw = XenoStagedVertexBufferDrawAccessor.xeno$create(format, primitiveTopology, quadSorting);
            this.xeno$drawPool.add(draw);
            this.xeno$drawPoolCursor++;
        }
        this.draws.add(draw);
        return draw;
    }

    @Inject(method = "endDraw", at = @At("TAIL"))
    private void xeno$resetDrawPool(CallbackInfo ci) {
        int used = this.xeno$drawPoolCursor;
        if (used > 0) {
            ArrayList<StagedVertexBuffer.Draw> pool = this.xeno$drawPool;
            int limit = Math.min(used, pool.size());
            for (int i = 0; i < limit; i++) {
                XenoStagedVertexBufferDrawAccessor acc = (XenoStagedVertexBufferDrawAccessor) pool.get(i);
                acc.xeno$setQuadSorting(null);
                List<ByteBufferBuilder.Result> slices = acc.xeno$getVertexBufferSlices();
                if (!slices.isEmpty()) {
                    for (int j = 0, len = slices.size(); j < len; j++) {
                        slices.get(j).close();
                    }
                    slices.clear();
                }
            }
            this.xeno$drawPoolCursor = 0;
        }
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void xeno$clearPoolsOnClose(CallbackInfo ci) {
        this.xeno$drawPoolCursor = 0;
        ArrayList<StagedVertexBuffer.Draw> pool = this.xeno$drawPool;
        for (int i = 0, len = pool.size(); i < len; i++) {
            List<ByteBufferBuilder.Result> slices = ((XenoStagedVertexBufferDrawAccessor) pool.get(i)).xeno$getVertexBufferSlices();
            if (!slices.isEmpty()) {
                for (int j = 0, slen = slices.size(); j < slen; j++) {
                    slices.get(j).close();
                }
                slices.clear();
            }
        }
        pool.clear();
        this.xeno$builderPool.clear();
    }

    /**
     * @author ExodusCoder9
     * @reason getVertexBuilder
     */
    @Overwrite
    public VertexConsumer getVertexBuilder(StagedVertexBuffer.Draw draw) {
        if (this.currentVertexBuffer != null) {
            throw new IllegalStateException("Cannot append draw after upload");
        }
        if (this.lastBuildingDraw == draw && this.lastVertexBuilder != null) {
            return this.lastVertexBuilder;
        }
        this.finishLastVertexBuilder();
        this.lastBuildingDraw = draw;

        XenoStagedVertexBufferDrawAccessor drawAcc = (XenoStagedVertexBufferDrawAccessor) draw;
        PrimitiveTopology topology = drawAcc.xeno$getPrimitiveTopology();
        VertexFormat format = drawAcc.xeno$getFormat();

        ArrayList<BufferBuilder> pool = this.xeno$builderPool;
        for (int i = 0, len = pool.size(); i < len; i++) {
            BufferBuilder candidate = pool.get(i);
            XenoBufferWriter writer = (XenoBufferWriter) candidate;
            if (writer.xeno$matches(topology, format)) {
                writer.xeno$resetForReuse();
                this.lastVertexBuilder = candidate;
                return candidate;
            }
        }

        BufferBuilder created = new BufferBuilder(this.stagingBuffer, topology, format);
        pool.add(created);
        this.lastVertexBuilder = created;
        return created;
    }
}

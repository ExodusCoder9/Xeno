package com.xeno.client.mixin.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(StagedVertexBuffer.Draw.class)
public interface XenoStagedVertexBufferDrawAccessor {
    @Invoker("<init>")
    static StagedVertexBuffer.Draw xeno$create(
            VertexFormat format,
            PrimitiveTopology primitiveTopology,
            @Nullable VertexSorting quadSorting
    ) {
        throw new AssertionError();
    }

    @Accessor("format")
    VertexFormat xeno$getFormat();

    @Mutable
    @Accessor("format")
    void xeno$setFormat(VertexFormat format);

    @Accessor("primitiveTopology")
    PrimitiveTopology xeno$getPrimitiveTopology();

    @Mutable
    @Accessor("primitiveTopology")
    void xeno$setPrimitiveTopology(PrimitiveTopology primitiveTopology);

    @Mutable
    @Accessor("quadSorting")
    void xeno$setQuadSorting(@Nullable VertexSorting quadSorting);

    @Accessor("vertexBufferSlices")
    List<ByteBufferBuilder.Result> xeno$getVertexBufferSlices();

    @Accessor("vertexBufferSize")
    void xeno$setVertexBufferSize(int vertexBufferSize);

    @Accessor("vertexCount")
    void xeno$setVertexCount(int vertexCount);

    @Accessor("indexCount")
    void xeno$setIndexCount(int indexCount);

    @Accessor("vertexOffset")
    void xeno$setVertexOffset(int vertexOffset);

    @Accessor("indexOffset")
    void xeno$setIndexOffset(int indexOffset);
}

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

package com.xeno.client.common.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.xeno.api.XenoRenderHooks;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class XenoRenderPipelines {
    private static final Identifier VERTEX_SHADER = Identifier.fromNamespaceAndPath("xeno", "core/terrain");
    private static final Identifier FRAGMENT_SHADER = Identifier.withDefaultNamespace("core/terrain");

    public static final RenderPipeline.Snippet XENO_TERRAIN_SNIPPET = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.CHUNK_SECTION)
            .withBindGroupLayout(BindGroupLayouts.TERRAIN_INFO)
            .withShaderDefine("PER_FACE_INCREMENT", 1)
            .withShaderDefine("PER_BAKED_FACE_INCREMENT", 4)
            .withShaderDefine("PER_BAKED_FACE_VERTEX_INCREMENT", 1)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .buildSnippet();

    public static final RenderPipeline.Snippet XENO_MULTIDRAW_TERRAIN_SNIPPET = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.TERRAIN_INFO)
            .withVertexBinding(0, DefaultVertexFormat.CHUNK_DATA_INSTANCED)
            .withShaderDefine("PER_FACE_INCREMENT", 1)
            .withShaderDefine("PER_BAKED_FACE_INCREMENT", 4)
            .withShaderDefine("PER_BAKED_FACE_VERTEX_INCREMENT", 1)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withShaderDefine("MULTIDRAW_TERRAIN")
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .buildSnippet();

    public static final BindGroupLayout XENO_SECTION_BUFFER = BindGroupLayout.builder()
            .withUniform("ChunkSectionBuffer", UniformType.TEXEL_BUFFER, BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT)
            .build();

    public static final RenderPipeline.Snippet XENO_DRAWID_TERRAIN_SNIPPET = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.TERRAIN_INFO)
            .withBindGroupLayout(XENO_SECTION_BUFFER)
            .withPushConstantSize(16)
            .withShaderDefine("PER_FACE_INCREMENT", 1)
            .withShaderDefine("PER_BAKED_FACE_INCREMENT", 4)
            .withShaderDefine("PER_BAKED_FACE_VERTEX_INCREMENT", 1)
            .withShaderDefine("MULTIDRAW_TERRAIN")
            .withShaderDefine("XENO_DRAWID_MULTIDRAW")
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .buildSnippet();

    private record PipelineKey(
            ChunkSectionLayer layer,
            boolean wireframe,
            boolean improvedFog,
            boolean cloudsInFog,
            boolean multiDraw,
            boolean drawIdMultiDraw,
            @Nullable OitStage oitStage,
            boolean checkWaterMask,
            boolean extendedColors
    ) {}

    private static final Map<PipelineKey, RenderPipeline> DYNAMIC_PIPELINES = new ConcurrentHashMap<>();

    public static RenderPipeline getPipeline(
            ChunkSectionLayer layer,
            boolean wireframe,
            boolean improvedFog,
            boolean cloudsInFog,
            boolean multiDraw,
            @Nullable OitStage oitStage,
            boolean checkWaterMask
    ) {
        return DYNAMIC_PIPELINES.computeIfAbsent(
                new PipelineKey(layer, wireframe, improvedFog, cloudsInFog, multiDraw, false, oitStage, checkWaterMask, false),
                XenoRenderPipelines::buildPipeline
        );
    }

    public static RenderPipeline getDrawIdPipeline(
            ChunkSectionLayer layer,
            boolean wireframe,
            boolean improvedFog,
            boolean cloudsInFog,
            @Nullable OitStage oitStage,
            boolean checkWaterMask,
            boolean extendedColors
    ) {
        return DYNAMIC_PIPELINES.computeIfAbsent(
                new PipelineKey(layer, wireframe, improvedFog, cloudsInFog, true, true, oitStage, checkWaterMask, extendedColors),
                XenoRenderPipelines::buildPipeline
        );
    }

    private static RenderPipeline buildPipeline(PipelineKey key) {
        RenderPipeline.Snippet baseSnippet = key.drawIdMultiDraw()
                ? XENO_DRAWID_TERRAIN_SNIPPET
                : (key.multiDraw() ? XENO_MULTIDRAW_TERRAIN_SNIPPET : XENO_TERRAIN_SNIPPET);
        RenderPipeline.Builder builder;
        if (key.oitStage() != null) {
            RenderPipeline.Snippet oitSnippet = switch (key.oitStage()) {
                case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
            };
            builder = RenderPipeline.builder(baseSnippet, oitSnippet);
            if (key.oitStage() == OitStage.ACCUMULATE) {
                builder.withBindGroupLayout(BindGroupLayouts.SAMPLER2);
            }
        } else {
            builder = RenderPipeline.builder(baseSnippet);
            builder.withBindGroupLayout(BindGroupLayouts.SAMPLER2);
            if (key.wireframe()) {
                builder.withPolygonMode(PolygonMode.WIREFRAME);
                builder.withColorTargetState(ColorTargetState.DEFAULT);
            } else if (key.layer() == ChunkSectionLayer.TRANSLUCENT) {
                builder.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
            } else {
                builder.withColorTargetState(ColorTargetState.DEFAULT);
            }
        }

        if (key.layer() == ChunkSectionLayer.CUTOUT) {
            builder.withShaderDefine("ALPHA_CUTOUT", 0.5F);
        } else if (key.layer() == ChunkSectionLayer.TRANSLUCENT) {
            builder.withShaderDefine("ALPHA_CUTOUT", 0.1F);
        }

        if (key.improvedFog()) {
            builder.withShaderDefine("IMPROVED_FOG");
            builder.withBindGroupLayout(BindGroupLayouts.SKY_SAMPLER);
            if (key.cloudsInFog() && !key.wireframe()) {
                builder.withShaderDefine("CLOUDS_IN_FOG");
                builder.withBindGroupLayout(BindGroupLayouts.CLOUDS_SAMPLER);
            }
        }
        if (key.checkWaterMask()) {
            builder.withShaderDefine("CHECK_WATER_MASK");
            builder.withBindGroupLayout(BindGroupLayouts.WATER_MASK_SAMPLER);
        }
        if (key.extendedColors()) {
            builder.withShaderDefine("PER_BAKED_FACE_INCREMENT", 8);
            builder.withShaderDefine("PER_BAKED_FACE_VERTEX_INCREMENT", 2);
            builder.withShaderDefine("XENO_EXTENDED_TERRAIN_VERTEX_COLORS");
        }

        String name = "pipeline/terrain_" + key.layer().label()
                + (key.drawIdMultiDraw() ? "_xeno_drawid" : (key.multiDraw() ? "_multidraw" : ""))
                + (key.wireframe() ? "_wireframe" : "")
                + (key.improvedFog() ? "_ifog" : "")
                + (key.cloudsInFog() ? "_cifog" : "")
                + (key.checkWaterMask() ? "_wmask" : "")
                + (key.extendedColors() ? "_extcol" : "")
                + (key.oitStage() != null ? "_" + key.oitStage().name().toLowerCase(Locale.ROOT) : "");
        builder.withLocation(Identifier.fromNamespaceAndPath("xeno", name));

        XenoRenderHooks.applyPipelineCustomizers(new XenoRenderHooks.TerrainPipelineContext(
                key.layer(),
                key.wireframe(),
                key.improvedFog(),
                key.cloudsInFog(),
                key.multiDraw(),
                key.drawIdMultiDraw(),
                key.oitStage(),
                key.checkWaterMask(),
                builder
        ));

        return builder.build();
    }

    public static void invalidateCache() {
        DYNAMIC_PIPELINES.clear();
    }

    private XenoRenderPipelines() {
    }
}

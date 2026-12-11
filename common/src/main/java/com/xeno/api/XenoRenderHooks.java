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

package com.xeno.api;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.xeno.client.common.render.XenoRenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class XenoRenderHooks {
    private static final List<TerrainPipelineCustomizer> PIPELINE_CUSTOMIZERS = new CopyOnWriteArrayList<>();
    private static final List<TerrainPassHook> PASS_HOOKS = new CopyOnWriteArrayList<>();

    public record TerrainPipelineContext(
            ChunkSectionLayer layer,
            boolean wireframe,
            boolean improvedFog,
            boolean cloudsInFog,
            boolean multiDraw,
            boolean drawIdMultiDraw,
            @Nullable OitStage oitStage,
            boolean checkWaterMask,
            RenderPipeline.Builder builder
    ) {
    }

    @FunctionalInterface
    public interface TerrainPipelineCustomizer {
        void customize(TerrainPipelineContext context);
    }

    @FunctionalInterface
    public interface TerrainPassHook {
        void onPrepareTerrainPass(RenderPass renderPass, ChunkSectionLayer[] layers);
    }

    private XenoRenderHooks() {
    }

    public static void registerTerrainPipelineCustomizer(TerrainPipelineCustomizer customizer) {
        PIPELINE_CUSTOMIZERS.add(Objects.requireNonNull(customizer, "customizer"));
    }

    public static void registerTerrainPassHook(TerrainPassHook hook) {
        PASS_HOOKS.add(Objects.requireNonNull(hook, "hook"));
    }

    public static void invalidateTerrainPipelines() {
        XenoRenderPipelines.invalidateCache();
    }

    public static void applyPipelineCustomizers(TerrainPipelineContext context) {
        if (PIPELINE_CUSTOMIZERS.isEmpty()) {
            return;
        }
        for (TerrainPipelineCustomizer customizer : PIPELINE_CUSTOMIZERS) {
            customizer.customize(context);
        }
    }

    public static void invokeTerrainPassHooks(RenderPass renderPass, ChunkSectionLayer[] layers) {
        if (PASS_HOOKS.isEmpty()) {
            return;
        }
        for (TerrainPassHook hook : PASS_HOOKS) {
            hook.onPrepareTerrainPass(renderPass, layers);
        }
    }
}

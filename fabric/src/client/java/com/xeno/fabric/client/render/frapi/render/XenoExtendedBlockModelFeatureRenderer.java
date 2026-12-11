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

package com.xeno.fabric.client.render.frapi.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.render.ExtraLightCoordsUtil;
import net.fabricmc.fabric.api.client.renderer.v1.render.submit.ExtendedBlockModelSubmit;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class XenoExtendedBlockModelFeatureRenderer extends RenderTypeFeatureRenderer<ExtendedBlockModelSubmit> {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int LAYER_COUNT = ChunkSectionLayer.values().length;

    private final QuadInstance quadInstance = new QuadInstance();
    private final Vector3f tempPos = new Vector3f();
    private final Vector3f tempNorm = new Vector3f();
    private final VertexConsumer[] layerConsumers = new VertexConsumer[LAYER_COUNT];

    @Override
    protected void buildGroup(@NonNull FeatureFrameContext context, List<ExtendedBlockModelSubmit> submits) {
        for (int s = 0; s < submits.size(); s++) {
            ExtendedBlockModelSubmit submit = submits.get(s);
            PoseStack.Pose pose = submit.pose();
            int[] tintLayers = submit.tintLayers();
            int tintColor = submit.tintColor();
            int lightCoords = submit.lightCoords();
            int overlayCoords = submit.overlayCoords();

            try {
                List<BlockStateModelPart> modelParts = submit.modelParts();
                if (!modelParts.isEmpty()) {
                    this.quadInstance.setLightCoords(lightCoords);
                    this.quadInstance.setOverlayCoords(overlayCoords);
                    for (int p = 0; p < modelParts.size(); p++) {
                        BlockStateModelPart part = modelParts.get(p);
                        for (Direction dir : DIRECTIONS) {
                            this.renderBakedQuads(part.getQuads(dir), submit, pose, tintColor, tintLayers);
                        }
                        this.renderBakedQuads(part.getQuads(null), submit, pose, tintColor, tintLayers);
                    }
                }

                Mesh mesh = submit.mesh();
                if (mesh != null && mesh.size() > 0) {
                    mesh.forEach(quad -> this.renderMeshQuad(quad, submit, pose, tintColor, tintLayers, lightCoords, overlayCoords));
                }
            } finally {
                Arrays.fill(this.layerConsumers, null);
            }
        }
    }

    private void renderBakedQuads(
            List<BakedQuad> quads,
            ExtendedBlockModelSubmit submit,
            PoseStack.Pose pose,
            int tintColor,
            int[] tintLayers
    ) {
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad quad = quads.get(i);
            BakedQuad.MaterialInfo materialInfo = quad.materialInfo();
            int tintIdx = materialInfo.tintIndex();
            int color = (tintIdx != -1 && tintIdx < tintLayers.length)
                    ? ARGB.multiply(tintColor, tintLayers[tintIdx])
                    : tintColor;
            this.quadInstance.setColor(color);
            VertexConsumer consumer = this.getConsumerForLayer(materialInfo.layer(), submit);
            consumer.putBakedQuad(pose, quad, this.quadInstance);
        }
    }

    private void renderMeshQuad(
            QuadView quad,
            ExtendedBlockModelSubmit submit,
            PoseStack.Pose pose,
            int tintColor,
            int[] tintLayers,
            int defaultLight,
            int overlayCoords
    ) {
        VertexConsumer consumer = this.getConsumerForLayer(quad.chunkLayer(), submit);
        int tintIdx = quad.tintIndex();
        int baseTint = (tintIdx != -1 && tintIdx < tintLayers.length)
                ? ARGB.multiply(tintColor, tintLayers[tintIdx])
                : tintColor;
        boolean emissive = quad.emissive();
        Vector3fc fn = quad.faceNormal();

        for (int i = 0; i < 4; i++) {
            pose.pose().transformPosition(quad.x(i), quad.y(i), quad.z(i), this.tempPos);
            float nx = quad.hasNormal(i) ? quad.normalX(i) : fn.x();
            float ny = quad.hasNormal(i) ? quad.normalY(i) : fn.y();
            float nz = quad.hasNormal(i) ? quad.normalZ(i) : fn.z();
            pose.normal().transform(nx, ny, nz, this.tempNorm);

            int vertexColor = baseTint == -1 ? quad.color(i) : ARGB.multiply(quad.color(i), baseTint);
            int light = emissive ? LightCoordsUtil.FULL_BRIGHT : ExtraLightCoordsUtil.smoothMax(quad.lightmap(i), defaultLight);

            consumer.addVertex(
                    this.tempPos.x(), this.tempPos.y(), this.tempPos.z(),
                    vertexColor, quad.u(i), quad.v(i), overlayCoords, light,
                    this.tempNorm.x(), this.tempNorm.y(), this.tempNorm.z()
            );
        }
    }

    private VertexConsumer getConsumerForLayer(ChunkSectionLayer layer, ExtendedBlockModelSubmit submit) {
        int ordinal = layer.ordinal();
        VertexConsumer cached = this.layerConsumers[ordinal];
        if (cached != null) {
            return cached;
        }
        RenderType renderType = submit.renderTypeFunction().apply(layer);
        VertexConsumer vc = this.getVertexBuilder(Objects.requireNonNull(renderType));
        PoseStack.Pose decalPose = submit.sheetedDecalPose();
        if (decalPose != null) {
            vc = new SheetedDecalTextureGenerator(vc, decalPose, 1.0F);
        }
        this.layerConsumers[ordinal] = vc;
        return vc;
    }
}

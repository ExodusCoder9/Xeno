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
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MeshView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.render.ExtraLightCoordsUtil;
import net.fabricmc.fabric.api.client.renderer.v1.render.submit.ExtendedItemSubmit;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class XenoExtendedItemFeatureRenderer extends RenderTypeFeatureRenderer<ExtendedItemSubmit> {
    private final QuadInstance quadInstance = new QuadInstance();
    private final Vector3f tempPos = new Vector3f();
    private final Vector3f tempNorm = new Vector3f();

    @Override
    protected void buildGroup(@NonNull FeatureFrameContext context, List<ExtendedItemSubmit> submits) {
        for (int s = 0, len = submits.size(); s < len; s++) {
            ExtendedItemSubmit submit = submits.get(s);
            if (submit.outlineColor() != 0) {
                this.renderOutline(submit);
            } else {
                this.renderMain(submit);
            }
        }
    }

    private void renderMain(ExtendedItemSubmit submit) {
        PoseStack.Pose pose = submit.pose();
        int[] tintLayers = submit.tintLayers();
        int lightCoords = submit.lightCoords();
        int overlayCoords = submit.overlayCoords();
        ItemStackRenderState.FoilType foilType = submit.foilType();

        List<BakedQuad> quads = submit.quads();
        if (!quads.isEmpty()) {
            this.quadInstance.setLightCoords(lightCoords);
            this.quadInstance.setOverlayCoords(overlayCoords);
            for (int i = 0, len = quads.size(); i < len; i++) {
                BakedQuad quad = quads.get(i);
                BakedQuad.MaterialInfo mat = quad.materialInfo();
                int tintColor = getLayerColorSafe(tintLayers, mat.tintIndex());
                this.quadInstance.setColor(tintColor);

                RenderType baseType = mat.itemRenderType();
                this.getVertexBuilder(baseType).putBakedQuad(pose, quad, this.quadInstance);

                RenderType foilRenderType = getBakedFoilRenderType(mat, foilType);
                if (foilRenderType != null) {
                    this.getVertexBuilder(foilRenderType).putBakedQuad(pose, quad, this.quadInstance);
                }
            }
        }

        MeshView mesh = submit.mesh();
        if (mesh != null && mesh.size() > 0) {
            mesh.forEach(quad -> this.renderMeshQuad(quad, pose, tintLayers, lightCoords, overlayCoords, foilType));
        }
    }

    private void renderOutline(ExtendedItemSubmit submit) {
        PoseStack.Pose pose = submit.pose();
        int outlineColor = submit.outlineColor();
        int lightCoords = submit.lightCoords();
        int overlayCoords = submit.overlayCoords();

        List<BakedQuad> quads = submit.quads();
        if (!quads.isEmpty()) {
            this.quadInstance.setLightCoords(lightCoords);
            this.quadInstance.setOverlayCoords(overlayCoords);
            this.quadInstance.setColor(outlineColor);
            for (int i = 0, len = quads.size(); i < len; i++) {
                BakedQuad quad = quads.get(i);
                RenderType outlineType = quad.materialInfo().itemRenderType().outline().orElse(null);
                if (outlineType != null) {
                    this.getVertexBuilder(outlineType).putBakedQuad(pose, quad, this.quadInstance);
                }
            }
        }

        MeshView mesh = submit.mesh();
        if (mesh != null && mesh.size() > 0) {
            mesh.forEach(quad -> {
                RenderType outlineType = quad.itemRenderType().outline().orElse(null);
                if (outlineType != null) {
                    VertexConsumer consumer = this.getVertexBuilder(outlineType);
                    this.emitMeshQuadVertices(quad, consumer, pose, outlineColor, true, lightCoords, overlayCoords);
                }
            });
        }
    }

    private void renderMeshQuad(
            QuadView quad,
            PoseStack.Pose pose,
            int[] tintLayers,
            int defaultLight,
            int overlayCoords,
            ItemStackRenderState.FoilType foilType
    ) {
        int baseTint = getLayerColorSafe(tintLayers, quad.tintIndex());
        VertexConsumer baseConsumer = this.getVertexBuilder(quad.itemRenderType());
        this.emitMeshQuadVertices(quad, baseConsumer, pose, baseTint, false, defaultLight, overlayCoords);

        RenderType foilRenderType = getMeshFoilRenderType(quad, foilType);
        if (foilRenderType != null) {
            VertexConsumer foilConsumer = this.getVertexBuilder(foilRenderType);
            this.emitMeshQuadVertices(quad, foilConsumer, pose, baseTint, false, defaultLight, overlayCoords);
        }
    }

    private void emitMeshQuadVertices(
            QuadView quad,
            VertexConsumer consumer,
            PoseStack.Pose pose,
            int colorOverride,
            boolean forceColor,
            int defaultLight,
            int overlayCoords
    ) {
        boolean emissive = quad.emissive();
        Vector3fc fn = quad.faceNormal();
        for (int i = 0; i < 4; i++) {
            pose.pose().transformPosition(quad.x(i), quad.y(i), quad.z(i), this.tempPos);
            float nx = quad.hasNormal(i) ? quad.normalX(i) : fn.x();
            float ny = quad.hasNormal(i) ? quad.normalY(i) : fn.y();
            float nz = quad.hasNormal(i) ? quad.normalZ(i) : fn.z();
            pose.normal().transform(nx, ny, nz, this.tempNorm);

            int vertexColor = forceColor
                    ? colorOverride
                    : (colorOverride == -1 ? quad.color(i) : ARGB.multiply(quad.color(i), colorOverride));
            int light = emissive ? LightCoordsUtil.FULL_BRIGHT : ExtraLightCoordsUtil.smoothMax(quad.lightmap(i), defaultLight);

            consumer.addVertex(
                    this.tempPos.x(), this.tempPos.y(), this.tempPos.z(),
                    vertexColor, quad.u(i), quad.v(i), overlayCoords, light,
                    this.tempNorm.x(), this.tempNorm.y(), this.tempNorm.z()
            );
        }
    }

    private static @Nullable RenderType getBakedFoilRenderType(
            BakedQuad.MaterialInfo mat,
            ItemStackRenderState.FoilType foilType
    ) {
        return switch (foilType) {
            case NONE -> null;
            case STANDARD -> mat.itemGlintRenderType();
            case SPECIAL -> mat.itemGlintSpecialRenderType();
        };
    }

    private static @Nullable RenderType getMeshFoilRenderType(
            QuadView quad,
            ItemStackRenderState.FoilType foilType
    ) {
        return switch (foilType) {
            case NONE -> null;
            case STANDARD -> quad.itemGlintRenderType();
            case SPECIAL -> quad.itemGlintSpecialRenderType();
        };
    }

    private static int getLayerColorSafe(int[] tintLayers, int tintIndex) {
        return (tintIndex >= 0 && tintIndex < tintLayers.length) ? tintLayers[tintIndex] : -1;
    }
}

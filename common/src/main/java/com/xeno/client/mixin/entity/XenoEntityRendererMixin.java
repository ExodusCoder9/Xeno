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

package com.xeno.client.mixin.entity;

import com.xeno.client.common.render.culling.XenoBranchlessFrustum;
import com.xeno.client.common.render.culling.XenoFrustumProvider;
import com.xeno.client.common.render.culling.XenoOcclusionCuller;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
public abstract class XenoEntityRendererMixin<T extends Entity> {
    @Unique
    private static final ClassValue<Boolean> XENO$CUSTOM_CULLING_BOX = new ClassValue<>() {
        @Override
        protected Boolean computeValue(@NonNull Class<?> type) {
            for (Class<?> c = type; c != null && c != EntityRenderer.class; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("getBoundingBoxForCulling", Entity.class, float.class);
                    return Boolean.TRUE;
                } catch (NoSuchMethodException ignored) {
                }
            }
            return Boolean.FALSE;
        }
    };

    @Unique
    private static final ClassValue<Boolean> XENO$CUSTOM_LIGHT_PROBE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(@NonNull Class<?> type) {
            for (Class<?> c = type; c != null && c != Entity.class; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("getLightProbePosition", float.class);
                    return Boolean.TRUE;
                } catch (NoSuchMethodException ignored) {
                }
            }
            return Boolean.FALSE;
        }
    };

    @Unique
    private static final BlockPos.MutableBlockPos XENO$LIGHT_PROBE_POS = new BlockPos.MutableBlockPos();

    @Shadow
    protected abstract boolean affectedByCulling(T entity);

    @Shadow
    protected abstract int getBlockLightLevel(T entity, BlockPos blockPos);

    @Shadow
    protected abstract int getSkyLightLevel(T entity, BlockPos blockPos);

    /**
     * @author ExodusCoder9
     * @reason getPackedLightCoords
     */
    @Overwrite
    public final int getPackedLightCoords(T entity, float partialTickTime) {
        final BlockPos.MutableBlockPos pos = XENO$LIGHT_PROBE_POS;
        if (XENO$CUSTOM_LIGHT_PROBE.get(entity.getClass())) {
            Vec3 probe = entity.getLightProbePosition(partialTickTime);
            pos.set(probe.x, probe.y, probe.z);
        } else {
            double px = Mth.lerp(partialTickTime, entity.xOld, entity.getX());
            double py = Mth.lerp(partialTickTime, entity.yOld, entity.getY()) + entity.getEyeHeight();
            double pz = Mth.lerp(partialTickTime, entity.zOld, entity.getZ());
            pos.set(px, py, pz);
        }
        return LightCoordsUtil.pack(this.getBlockLightLevel(entity, pos), this.getSkyLightLevel(entity, pos));
    }

    @Shadow
    protected abstract AABB getBoundingBoxForCulling(T entity, float partialTicks);

    /**
     * @author ExodusCoder9
     * @reason shouldRender
     */
    @Overwrite
    public boolean shouldRender(
            T entity,
            Frustum culler,
            double camX,
            double camY,
            double camZ,
            float partialTicks
    ) {
        if (!entity.shouldRender(camX, camY, camZ)) {
            return false;
        }

        if (!this.affectedByCulling(entity)) {
            return true;
        }

        if (!(culler instanceof XenoFrustumProvider provider)) {
            AABB aabb = this.getBoundingBoxForCulling(entity, partialTicks).inflate(0.5);
            if (aabb.hasNaN() || aabb.getSize() == 0.0) {
                aabb = new AABB(
                        entity.getX() - 2.0,
                        entity.getY() - 2.0,
                        entity.getZ() - 2.0,
                        entity.getX() + 2.0,
                        entity.getY() + 2.0,
                        entity.getZ() + 2.0
                );
            }
            return culler.isVisible(aabb);
        }

        double minX, minY, minZ, maxX, maxY, maxZ;
        if (XENO$CUSTOM_CULLING_BOX.get(this.getClass())) {
            final AABB box = this.getBoundingBoxForCulling(entity, partialTicks);
            if (box.hasNaN() || box.getSize() <= 0.0) {
                return xeno$isDefaultFallbackVisible(entity, provider);
            }
            minX = box.minX;
            minY = box.minY;
            minZ = box.minZ;
            maxX = box.maxX;
            maxY = box.maxY;
            maxZ = box.maxZ;
        } else {
            double ex = entity.getX();
            double ey = entity.getY();
            double ez = entity.getZ();
            if (entity.xOld == ex && entity.yOld == ey && entity.zOld == ez) {
                final AABB box = entity.getBoundingBox();
                if (box.hasNaN() || box.getSize() <= 0.0) {
                    return xeno$isDefaultFallbackVisible(entity, provider);
                }
                minX = box.minX;
                minY = box.minY;
                minZ = box.minZ;
                maxX = box.maxX;
                maxY = box.maxY;
                maxZ = box.maxZ;
            } else {
                double halfW = entity.getBbWidth() * 0.5;
                double height = entity.getBbHeight();
                if (halfW <= 0.0 || height <= 0.0 || Double.isNaN(halfW) || Double.isNaN(height)) {
                    return xeno$isDefaultFallbackVisible(entity, provider);
                }
                double ix = Mth.lerp(partialTicks, entity.xOld, ex);
                double iy = Mth.lerp(partialTicks, entity.yOld, ey);
                double iz = Mth.lerp(partialTicks, entity.zOld, ez);
                minX = ix - halfW;
                minY = iy;
                minZ = iz - halfW;
                maxX = ix + halfW;
                maxY = iy + height;
                maxZ = iz + halfW;
            }
        }

        return provider.xeno$getBranchlessFrustum().isVisible(
                minX - 0.5, minY - 0.5, minZ - 0.5,
                maxX + 0.5, maxY + 0.5, maxZ + 0.5
        ) && XenoOcclusionCuller.isAabbInVisibleSections(
                minX, minY, minZ,
                maxX, maxY, maxZ
        );
    }

    @Unique
    private static final ThreadLocal<BlockPos.MutableBlockPos> XENO$SHADOW_BELOW_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Redirect(
            method = "extractShadowPiece",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;below()Lnet/minecraft/core/BlockPos;")
    )
    private BlockPos xeno$reuseShadowBelowPos(BlockPos.MutableBlockPos mutablePos) {
        return XENO$SHADOW_BELOW_POS.get().setWithOffset(mutablePos, Direction.DOWN);
    }

    @Unique
    private static boolean xeno$isDefaultFallbackVisible(Entity entity, XenoFrustumProvider provider) {
        final double ex = entity.getX();
        final double ey = entity.getY();
        final double ez = entity.getZ();
        final XenoBranchlessFrustum frustum = provider.xeno$getBranchlessFrustum();
        return frustum.isVisible(
                ex - 2.5, ey - 2.5, ez - 2.5,
                ex + 2.5, ey + 2.5, ez + 2.5
        ) && XenoOcclusionCuller.isAabbInVisibleSections(
                ex - 2.5, ey - 2.5, ez - 2.5,
                ex + 2.5, ey + 2.5, ez + 2.5
        );
    }
}

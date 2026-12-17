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

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.XenoWeatherRenderStateExtension;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.util.List;

@Mixin(WeatherEffectRenderer.class)
public abstract class XenoWeatherEffectRendererMixin {
    @Shadow @Final private static Identifier RAIN_LOCATION;
    @Shadow @Final private static Identifier SNOW_LOCATION;
    @Shadow @Final private TextureManager textureManager;
    @Shadow private TextureHandle rainTexture;
    @Shadow private TextureHandle snowTexture;
    @Shadow @Final private float[] columnSizeX;
    @Shadow @Final private float[] columnSizeZ;
    @Shadow private PrimitiveTopology primitiveTopology;
    @Shadow private int indexCount;

    @Shadow
    protected abstract void uploadVertexBuffer(ByteBuffer buffer);

    @Unique
    private final BlockPos.MutableBlockPos xeno$scratchPos = new BlockPos.MutableBlockPos();

    @Unique
    private @Nullable WeatherRenderState xeno$activeRenderState;

    @Unique
    private @Nullable WeatherRenderState xeno$extractState;

    @Inject(method = "render", at = @At("HEAD"))
    private void xeno$captureWeatherState(WeatherRenderState renderState, RenderPass renderPass, OitStage oitStage, CallbackInfo ci) {
        this.xeno$activeRenderState = renderState;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void xeno$clearWeatherState(WeatherRenderState renderState, RenderPass renderPass, OitStage oitStage, CallbackInfo ci) {
        this.xeno$activeRenderState = null;
    }

    @Redirect(
            method = "render",
            at = @At(value = "INVOKE", target = "Ljava/util/List;size()I")
    )
    private int xeno$offHeapColumnCount(List<?> list) {
        WeatherRenderState state = this.xeno$activeRenderState;
        if (state != null) {
            XenoWeatherRenderStateExtension ext = (XenoWeatherRenderStateExtension) state;
            if (list == state.rainColumns) {
                return ext.xeno$rainCount();
            }
            if (list == state.snowColumns) {
                return ext.xeno$snowCount();
            }
        }
        return list.size();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void xeno$beginExtractWeatherState(ClientLevel level, float partialTicks, Vec3 cameraPos, WeatherRenderState renderState, CallbackInfo ci) {
        this.xeno$extractState = renderState;
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void xeno$endExtractWeatherState(ClientLevel level, float partialTicks, Vec3 cameraPos, WeatherRenderState renderState, CallbackInfo ci) {
        this.xeno$extractState = null;
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(value = "NEW", target = "()Lnet/minecraft/core/BlockPos$MutableBlockPos;")
    )
    private BlockPos.MutableBlockPos xeno$reuseWeatherMutablePos() {
        return this.xeno$scratchPos;
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;createRainColumnInstance(Lnet/minecraft/util/RandomSource;JIIIIIF)Lnet/minecraft/client/renderer/WeatherEffectRenderer$ColumnInstance;"
            )
    )
    private WeatherEffectRenderer.@Nullable ColumnInstance xeno$addRainColumnOffHeap(
            WeatherEffectRenderer instance,
            RandomSource random,
            long ticks,
            int x,
            int bottomY,
            int topY,
            int z,
            int lightCoords,
            float partialTicks
    ) {
        int timeOffset = (int) (ticks & 131071L);
        int colHash = (x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761) & 255;
        float speed = 3.0F + random.nextFloat();
        float vOffset = -((float) (timeOffset + colHash) + partialTicks) / 32.0F * speed % 32.0F;
        ((XenoWeatherRenderStateExtension) java.util.Objects.requireNonNull(this.xeno$extractState))
                .xeno$addRainColumn(x, z, bottomY, topY, 0.0F, vOffset, lightCoords);
        return null;
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;createSnowColumnInstance(Lnet/minecraft/util/RandomSource;JIIIIIF)Lnet/minecraft/client/renderer/WeatherEffectRenderer$ColumnInstance;"
            )
    )
    private WeatherEffectRenderer.@Nullable ColumnInstance xeno$addSnowColumnOffHeap(
            WeatherEffectRenderer instance,
            RandomSource random,
            long ticks,
            int x,
            int bottomY,
            int topY,
            int z,
            int lightCoords,
            float partialTicks
    ) {
        int timeOffset = (int) (ticks & 131071L);
        float t = (float) timeOffset + partialTicks;
        float uOffset = (float) (random.nextDouble() + (double) (t * 0.01F * (float) random.nextGaussian()));
        float vRaw = (float) (random.nextDouble() + (double) (t * (float) random.nextGaussian() * 0.001F));
        float vFall = -((float) (ticks & 511L) + partialTicks) / 512.0F;
        float vOffset = vRaw + vFall;
        int snowLight = LightCoordsUtil.pack(
                (LightCoordsUtil.block(lightCoords) * 3 + 15) / 4,
                (LightCoordsUtil.sky(lightCoords) * 3 + 15) / 4
        );
        ((XenoWeatherRenderStateExtension) java.util.Objects.requireNonNull(this.xeno$extractState))
                .xeno$addSnowColumn(x, z, bottomY, topY, uOffset, vOffset, snowLight);
        return null;
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z")
    )
    private boolean xeno$skipColumnListAdd(List<?> list, Object element) {
        return true;
    }

    /**
     * @author ExodusCoder9
     * @reason prepare
     */
    @Overwrite
    public void prepare(Vec3 cameraPos, WeatherRenderState state) {
        XenoWeatherRenderStateExtension ext = (XenoWeatherRenderStateExtension) state;
        int rainCount = ext.xeno$rainCount();
        int snowCount = ext.xeno$snowCount();
        int total = rainCount + snowCount;
        if (total == 0) {
            return;
        }
        try (ByteBufferBuilder byteBuffer = ByteBufferBuilder.exactlySized(total * DefaultVertexFormat.PARTICLE.getVertexSize() * 4)) {
            BufferBuilder builder = new BufferBuilder(byteBuffer, PrimitiveTopology.QUADS, DefaultVertexFormat.PARTICLE);
            if (rainCount > 0) {
                this.xeno$prepareOffHeap(builder, ext.xeno$rainAddr(), rainCount, cameraPos, 1.0F, state.radius, state.intensity);
            }
            if (snowCount > 0) {
                this.xeno$prepareOffHeap(builder, ext.xeno$snowAddr(), snowCount, cameraPos, 0.8F, state.radius, state.intensity);
            }
            try (MeshData meshData = builder.buildOrThrow()) {
                this.uploadVertexBuffer(meshData.vertexBuffer());
                this.primitiveTopology = meshData.drawState().primitiveTopology();
                this.indexCount = meshData.drawState().indexCount();
            }
            this.rainTexture = this.textureManager.getTexture(RAIN_LOCATION);
            this.snowTexture = this.textureManager.getTexture(SNOW_LOCATION);
        }
    }

    @Unique
    private void xeno$prepareOffHeap(
            VertexConsumer consumer,
            long addr,
            int count,
            Vec3 cameraPos,
            float baseAlpha,
            int radius,
            float intensity
    ) {
        float radiusSq = (float) (radius * radius);
        int camFloorX = Mth.floor(cameraPos.x);
        int camFloorZ = Mth.floor(cameraPos.z);

        for (int i = 0; i < count; i++) {
            long ptr = addr + (long) i * XenoWeatherRenderStateExtension.COLUMN_STRIDE_BYTES;
            int colX = MemoryAccess.getInt(ptr);
            int colZ = MemoryAccess.getInt(ptr + 4L);
            int bottomY = MemoryAccess.getInt(ptr + 8L);
            int topY = MemoryAccess.getInt(ptr + 12L);
            float uOffset = MemoryAccess.getFloat(ptr + 16L);
            float vOffset = MemoryAccess.getFloat(ptr + 20L);
            int lightCoords = MemoryAccess.getInt(ptr + 24L);

            float dx = (float) ((double) colX + 0.5D - cameraPos.x);
            float dz = (float) ((double) colZ + 0.5D - cameraPos.z);
            float distSq = Mth.lengthSquared(dx, dz);
            float alpha = Mth.lerp(Math.min(distSq / radiusSq, 1.0F), baseAlpha, 0.5F) * intensity;
            int color = ARGB.white(alpha);

            int tableIdx = (colZ - camFloorZ + 16) * 32 + (colX - camFloorX + 16);
            float halfX = this.columnSizeX[tableIdx] / 2.0F;
            float halfZ = this.columnSizeZ[tableIdx] / 2.0F;

            float x0 = dx - halfX;
            float x1 = dx + halfX;
            float yTop = (float) ((double) topY - cameraPos.y);
            float yBot = (float) ((double) bottomY - cameraPos.y);
            float z0 = dz - halfZ;
            float z1 = dz + halfZ;

            float u0 = uOffset + 0.0F;
            float u1 = uOffset + 1.0F;
            float v0 = (float) bottomY * 0.25F + vOffset;
            float v1 = (float) topY * 0.25F + vOffset;

            consumer.addVertex(x0, yTop, z0).setUv(u0, v0).setColor(color).setLight(lightCoords);
            consumer.addVertex(x1, yTop, z1).setUv(u1, v0).setColor(color).setLight(lightCoords);
            consumer.addVertex(x1, yBot, z1).setUv(u1, v1).setColor(color).setLight(lightCoords);
            consumer.addVertex(x0, yBot, z0).setUv(u0, v1).setColor(color).setLight(lightCoords);
        }
    }
}

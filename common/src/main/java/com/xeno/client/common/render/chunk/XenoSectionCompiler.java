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

package com.xeno.client.common.render.chunk;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.CrashReportUtil;
import net.minecraft.ReportedException;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import com.xeno.client.common.render.block.XenoBlockModelDispatcher;
import com.xeno.client.common.render.block.XenoLightDataCache;
import com.xeno.client.common.render.block.XenoModelRenderer;
import com.xeno.client.common.render.block.XenoFluidRenderer;
import com.xeno.client.common.render.block.XenoTintRegion;
import com.xeno.client.common.render.culling.XenoDirectionalVisGraph;
import com.xeno.client.common.render.texture.XenoSectionResultsExtension;
import com.xeno.client.mixin.chunk.RenderSectionRegionAccessor;
import com.xeno.client.mixin.chunk.SectionCopyAccessor;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.BitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.NonNull;

import java.util.Arrays;

public final class XenoSectionCompiler extends SectionCompiler {
    private static final int SECTION_MAX = 15;
    private static final VisibilitySet FULL_VISIBILITY_SET = new VisibilitySet();
    static {
        FULL_VISIBILITY_SET.setAll(true);
    }
    public static volatile XenoBlockModelDispatcher MODEL_DISPATCHER = XenoBlockModelDispatcher.DEFAULT;

    private static final ChunkSectionLayer[] XENO_LAYERS = ChunkSectionLayer.values();

    private final boolean ambientOcclusion;
    private final boolean cutoutLeaves;
    private final BlockStateModelSet blockModelSet;
    private final FluidStateModelSet fluidModelSet;
    private final BlockColors blockColors;
    private final boolean fastPathCompatible;
    private final ThreadLocal<Workspace> workspaces = ThreadLocal.withInitial(Workspace::new);

    public XenoSectionCompiler(
            boolean ambientOcclusion,
            boolean cutoutLeaves,
            BlockStateModelSet blockModelSet,
            FluidStateModelSet fluidStateModelSet,
            BlockColors blockColors
    ) {
        super(ambientOcclusion, cutoutLeaves, blockModelSet, fluidStateModelSet, blockColors);
        this.ambientOcclusion = ambientOcclusion;
        this.cutoutLeaves = cutoutLeaves;
        this.blockModelSet = blockModelSet;
        this.fluidModelSet = fluidStateModelSet;
        this.blockColors = blockColors;
        boolean compatible = true;
        for (ChunkSectionLayer layer : XENO_LAYERS) {
            if (layer.vertexBufferFaceSize() != XenoSectionLayerBuffer.FACE_SIZE
                    || layer.vertexBufferBakedFaceSize() != XenoSectionLayerBuffer.BAKED_FACE_SIZE) {
                compatible = false;
                break;
            }
        }

        this.fastPathCompatible = compatible;
    }

    @Override
    public @NonNull Results compile(@NonNull SectionPos sectionPos, @NonNull RenderSectionRegion region, @NonNull VertexSorting vertexSorting, @NonNull SectionBufferBuilderPack builders) {
        if (!this.fastPathCompatible) {
            return super.compile(sectionPos, region, vertexSorting, builders);
        }

        Results results = new Results();
        BlockPos minPos = sectionPos.origin();
        int minX = minPos.getX();
        int minY = minPos.getY();
        int minZ = minPos.getZ();
        SectionCopy sectionCopy = ((RenderSectionRegionAccessor) region).xeno$getSection(sectionPos.x(), sectionPos.y(), sectionPos.z());
        PalettedContainer<BlockState> blockSection = ((SectionCopyAccessor) sectionCopy).xeno$getSection();
        if (blockSection == null) {
            results.visibilitySet = FULL_VISIBILITY_SET;
            return results;
        }
        Workspace workspace = this.workspaces.get();
        BlockState[] unpackedStates = workspace.unpackedStates;
        if (!unpackBlockSection(blockSection, workspace.unpackedIds, unpackedStates, workspace.paletteCache)) {
            results.visibilitySet = FULL_VISIBILITY_SET;
            return results;
        }
        XenoLightDataCache lightCache = XenoLightDataCache.get();
        lightCache.reset(sectionPos);
        lightCache.seedSectionStates(unpackedStates);
        seedNeighbors(region, sectionPos, lightCache, workspace.paletteCache);
        workspace.bind(builders);
        workspace.directionalVisGraph.reset();
        XenoTintRegion tintRegion = workspace.tintRegion;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        int biomeBlendRadius = mc.options.biomeBlendRadius().get();
        boolean improvedTransparency = mc.gameRenderer.useImprovedTransparency();
        tintRegion.bind(region, sectionPos, biomeBlendRadius);
        XenoModelRenderer blockRenderer = workspace.blockRenderer;
        XenoFluidRenderer fluidRenderer = workspace.fluidRenderer;
        XenoSectionLayerBuffer[] sinks = workspace.sinks;

        BlockPos.MutableBlockPos currentPos = workspace.currentPos;
        BlockState currentBlockState = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        try {
            int idx = 0;
            for (int relY = 0; relY <= SECTION_MAX; relY++) {
                int y = minY + relY;
                for (int relZ = 0; relZ <= SECTION_MAX; relZ++) {
                    int z = minZ + relZ;
                    for (int relX = 0; relX <= SECTION_MAX; relX++) {
                        BlockState blockState = unpackedStates[idx++];
                        if (!blockState.isAir()) {
                            currentBlockState = blockState;
                            int x = minX + relX;
                            currentPos.set(x, y, z);
                            if (blockState.isSolidRender()) {
                                workspace.directionalVisGraph.setOpaque(relX, relY, relZ);
                            }
                            if (blockState.hasBlockEntity()) {
                                BlockEntity blockEntity = region.getBlockEntity(currentPos);
                                if (blockEntity != null) {
                                    results.blockEntities.add(blockEntity);
                                }
                            }
                            FluidState fluidState = blockState.getFluidState();
                            if (!fluidState.isEmpty()) {
                                fluidRenderer.tesselate(tintRegion, currentPos, workspace.fluidOutput, blockState, fluidState);
                            }
                            if (blockState.getRenderShape() == RenderShape.MODEL) {
                                boolean forceOpaque = ModelBlockRenderer.forceOpaque(this.cutoutLeaves, blockState);
                                MODEL_DISPATCHER.tesselate(
                                        forceOpaque ? workspace.opaqueQuadOutput : workspace.quadOutput,
                                        forceOpaque,
                                        relX,
                                        relY,
                                        relZ,
                                        tintRegion,
                                        currentPos,
                                        blockState,
                                        this.blockModelSet.get(blockState),
                                        blockState.getSeed(currentPos),
                                        blockRenderer,
                                        workspace.sinkProvider
                                );
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            CrashReport report = CrashReport.forThrowable(t, "Tesselating block in world");
            CrashReportCategory category = report.addCategory("Block being tesselated");
            CrashReportUtil.populateBlockDetails(category, region, currentPos, currentBlockState);
            throw new ReportedException(report);
        } finally {
            tintRegion.release();
        }

        float minSecX = Float.POSITIVE_INFINITY;
        float minSecY = Float.POSITIVE_INFINITY;
        float minSecZ = Float.POSITIVE_INFINITY;
        float maxSecX = Float.NEGATIVE_INFINITY;
        float maxSecY = Float.NEGATIVE_INFINITY;
        float maxSecZ = Float.NEGATIVE_INFINITY;
        boolean hasGeometry = false;
        int extendedColorsMask = 0;
        ReferenceOpenHashSet<TextureAtlasSprite> animatedSprites = workspace.animatedSprites;
        animatedSprites.clear();
        XenoSectionResultsExtension resultsExt = (XenoSectionResultsExtension) (Object) results;
        for (XenoSectionLayerBuffer sink : sinks) {
            if (sink == null || sink.buffer() == null || sink.vertexCount() == 0) {
                continue;
            }
            sink.collectAnimatedSprites(animatedSprites);
            hasGeometry = true;
            if (sink.minX() < minSecX) minSecX = sink.minX();
            if (sink.minY() < minSecY) minSecY = sink.minY();
            if (sink.minZ() < minSecZ) minSecZ = sink.minZ();
            if (sink.maxX() > maxSecX) maxSecX = sink.maxX();
            if (sink.maxY() > maxSecY) maxSecY = sink.maxY();
            if (sink.maxZ() > maxSecZ) maxSecZ = sink.maxZ();
            boolean extColors = sink.hasExtendedVertexColors();
            if (extColors) {
                extendedColorsMask |= 1 << sink.layer().ordinal();
            }
            MeshData mesh = sink.build();
            if (mesh != null) {
                if (sink.layer() == ChunkSectionLayer.TRANSLUCENT) {
                    resultsExt.xeno$setNeedsTranslucentResort(sink.requiresTranslucentResort());
                    if (!improvedTransparency) {
                        if (extColors) {
                            XenoSectionLayerBuffer.XENO_EXTENDED_BAKED_STRIDE.set(Boolean.TRUE);
                        }
                        try {
                            results.transparencyState = mesh.sortQuads(builders.buffer(sink.layer()), vertexSorting, sink.layer());
                        } finally {
                            if (extColors) {
                                XenoSectionLayerBuffer.XENO_EXTENDED_BAKED_STRIDE.set(Boolean.FALSE);
                            }
                        }
                    }
                } else {
                    resultsExt.xeno$setFacingRanges(sink.layer(), sink.copyFacingRanges());
                }

                results.renderedLayers.put(sink.layer(), mesh);
            }
        }
        resultsExt.xeno$setExtendedColorsMask(extendedColorsMask);

        if (hasGeometry && results.blockEntities.isEmpty()) {
            resultsExt.xeno$setTightBounds(minSecX, minSecY, minSecZ, maxSecX, maxSecY, maxSecZ);
        }

        if (!animatedSprites.isEmpty()) {
            resultsExt.xeno$setAnimatedSprites(animatedSprites.toArray(new TextureAtlasSprite[0]));
            animatedSprites.clear();
        }

        long[] visMasks = workspace.directionalVisGraph.resolve();
        resultsExt.xeno$setDirectionalMasks(visMasks);
        results.visibilitySet = workspace.directionalVisGraph.toVisibilitySet(visMasks);
        return results;
    }

    private static boolean unpackBlockSection(
            PalettedContainer<BlockState> container,
            int[] ids,
            BlockState[] outStates,
            BlockState[] paletteCache
    ) {
        PalettedContainer.Data<BlockState> data = container.data;
        BitStorage storage = data.storage();
        Palette<BlockState> palette = data.palette();
        if (storage instanceof ZeroBitStorage) {
            BlockState single = palette.valueFor(0);
            if (single.isAir()) {
                return false;
            }
            Arrays.fill(outStates, single);
            return true;
        }
        if (storage.getSize() == 4096) {
            storage.unpack(ids);
            int paletteSize = palette.getSize();
            if (paletteSize <= paletteCache.length) {
                boolean hasNonAir = false;
                for (int p = 0; p < paletteSize; p++) {
                    BlockState state = palette.valueFor(p);
                    paletteCache[p] = state;
                    if (!state.isAir()) {
                        hasNonAir = true;
                    }
                }
                if (!hasNonAir) {
                    return false;
                }
                for (int i = 0; i < 4096; i++) {
                    outStates[i] = paletteCache[ids[i]];
                }
            } else {
                for (int i = 0; i < 4096; i++) {
                    outStates[i] = palette.valueFor(ids[i]);
                }
            }
            return true;
        }
        int idx = 0;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    outStates[idx++] = container.get(x, y, z);
                }
            }
        }
        return true;
    }

    private static void seedNeighbors(RenderSectionRegion region, SectionPos sectionPos, XenoLightDataCache lightCache, BlockState[] paletteCache) {
        RenderSectionRegionAccessor accessor = (RenderSectionRegionAccessor) region;
        int sx = sectionPos.x();
        int sy = sectionPos.y();
        int sz = sectionPos.z();
        seedNeighborSection(accessor.xeno$getSection(sx, sy - 1, sz), 0, lightCache, paletteCache);
        seedNeighborSection(accessor.xeno$getSection(sx, sy + 1, sz), 1, lightCache, paletteCache);
        seedNeighborSection(accessor.xeno$getSection(sx, sy, sz - 1), 2, lightCache, paletteCache);
        seedNeighborSection(accessor.xeno$getSection(sx, sy, sz + 1), 3, lightCache, paletteCache);
        seedNeighborSection(accessor.xeno$getSection(sx - 1, sy, sz), 4, lightCache, paletteCache);
        seedNeighborSection(accessor.xeno$getSection(sx + 1, sy, sz), 5, lightCache, paletteCache);
    }

    private static void seedNeighborSection(SectionCopy copy, int faceOrdinal, XenoLightDataCache lightCache, BlockState[] paletteCache) {
        if (copy == null) {
            return;
        }
        PalettedContainer<BlockState> container = ((SectionCopyAccessor) copy).xeno$getSection();
        if (container == null) {
            lightCache.seedZeroBitFace(faceOrdinal, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            return;
        }
        PalettedContainer.Data<BlockState> data = container.data;
        if (data.storage() instanceof ZeroBitStorage) {
            lightCache.seedZeroBitFace(faceOrdinal, data.palette().valueFor(0));
        } else if (data.storage().getSize() == 4096) {
            lightCache.seedPalettedFace(faceOrdinal, data.storage(), data.palette(), paletteCache);
        }
    }

    private final class Workspace {
        final XenoSectionLayerBuffer[] sinks = new XenoSectionLayerBuffer[XENO_LAYERS.length];
        final XenoModelRenderer blockRenderer;
        final XenoFluidRenderer fluidRenderer;
        final BlockQuadOutput quadOutput;
        final BlockQuadOutput opaqueQuadOutput;
        final XenoFluidRenderer.Output fluidOutput;
        final java.util.function.Function<ChunkSectionLayer, XenoSectionLayerBuffer> sinkProvider = this::getSink;
        final ReferenceOpenHashSet<TextureAtlasSprite> animatedSprites = new ReferenceOpenHashSet<>();
        final int[] unpackedIds = new int[4096];
        final BlockState[] unpackedStates = new BlockState[4096];
        final BlockState[] paletteCache = new BlockState[256];
        final BlockPos.MutableBlockPos currentPos = new BlockPos.MutableBlockPos();
        final XenoTintRegion tintRegion = new XenoTintRegion();
        final XenoDirectionalVisGraph directionalVisGraph = new XenoDirectionalVisGraph();
        SectionBufferBuilderPack currentPack;

        Workspace() {
            XenoLightDataCache cache = XenoLightDataCache.get();
            this.blockRenderer = new XenoModelRenderer(XenoSectionCompiler.this.ambientOcclusion, true, XenoSectionCompiler.this.blockColors, cache);
            this.fluidRenderer = new XenoFluidRenderer(XenoSectionCompiler.this.fluidModelSet, cache);
            for (ChunkSectionLayer layer : XENO_LAYERS) {
                this.sinks[layer.ordinal()] = new XenoSectionLayerBuffer(layer);
            }
            this.quadOutput = (x, y, z, quad, instance) -> {
                XenoSectionLayerBuffer sink = this.getSink(quad.materialInfo().layer());
                sink.recordAnimatedSprite(quad.materialInfo().sprite());
                sink.writeBlockQuad(x, y, z, quad, instance, this.blockRenderer.shouldFlipDiagonal());
            };
            this.opaqueQuadOutput = (x, y, z, quad, instance) -> {
                XenoSectionLayerBuffer sink = this.getSink(ChunkSectionLayer.SOLID);
                sink.recordAnimatedSprite(quad.materialInfo().sprite());
                sink.writeBlockQuad(x, y, z, quad, instance, this.blockRenderer.shouldFlipDiagonal());
            };
            this.fluidOutput = this::getSink;
        }

        void bind(SectionBufferBuilderPack pack) {
            this.currentPack = pack;
            for (int i = 0; i < this.sinks.length; i++) {
                this.sinks[i].reset(null);
            }
        }

        XenoSectionLayerBuffer getSink(ChunkSectionLayer layer) {
            int ordinal = layer.ordinal();
            XenoSectionLayerBuffer sink = this.sinks[ordinal];
            if (sink.buffer() == null) {
                sink.reset(this.currentPack.buffer(layer));
            }
            return sink;
        }
    }
}

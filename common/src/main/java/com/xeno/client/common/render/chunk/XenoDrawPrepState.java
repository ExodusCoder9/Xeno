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

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import com.xeno.client.common.render.texture.XenoSpriteTracker;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.Pointer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

public final class XenoDrawPrepState {
    private static final ChunkSectionLayer[] XENO_LAYERS = ChunkSectionLayer.values();
    private static final int DOWN_BIT = 1 << Direction.DOWN.ordinal();
    private static final int UP_BIT = 1 << Direction.UP.ordinal();
    private static final int NORTH_BIT = 1 << Direction.NORTH.ordinal();
    private static final int SOUTH_BIT = 1 << Direction.SOUTH.ordinal();
    private static final int WEST_BIT = 1 << Direction.WEST.ordinal();
    private static final int EAST_BIT = 1 << Direction.EAST.ordinal();
    private static final int UNASSIGNED_BIT = 1 << XenoSectionLayerBuffer.FACING_UNASSIGNED;

    private final EnumMap<ChunkSectionLayer, List<XenoChunkSectionsToRender.DrawGroup>> outDrawGroups = createLayerGroupMap();
    private final ArrayList<GroupScratch>[] layerGroups = createLayerScratchArrays();
    private final ArrayList<XenoChunkSectionsToRender.DrawGroup> renderGroupPool = new ArrayList<>();

    private int[] groupKeys = new int[256];
    private GroupScratch[] groupVals = new GroupScratch[256];
    private int[] groupTouched = new int[256];
    private int groupTouchedCount = 0;
    private final ArrayList<GroupScratch> groupPool = new ArrayList<>();

    private int sectionCapacity = 4096;
    private long sectionDataAddr = MemoryAccess.allocateMemory(4096L * XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW);

    private int batchCapacity = 4096;
    private @Nullable IntBuffer vkMultiDrawView;
    private long vkMultiDrawAddr = 0L;
    private @Nullable PointerBuffer glPtrsView;
    private long glPtrsAddr = 0L;
    private @Nullable IntBuffer glCountsView;
    private long glCountsAddr = 0L;
    private @Nullable IntBuffer glBaseVertsView;
    private long glBaseVertsAddr = 0L;

    private static EnumMap<ChunkSectionLayer, List<XenoChunkSectionsToRender.DrawGroup>> createLayerGroupMap() {
        EnumMap<ChunkSectionLayer, List<XenoChunkSectionsToRender.DrawGroup>> map = new EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : XENO_LAYERS) {
            map.put(layer, new ArrayList<>());
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    private static ArrayList<GroupScratch>[] createLayerScratchArrays() {
        ArrayList<GroupScratch>[] arr = new ArrayList[XENO_LAYERS.length];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = new ArrayList<>();
        }
        return arr;
    }

    private GroupScratch findGroup(int key) {
        int[] keys = this.groupKeys;
        GroupScratch[] vals = this.groupVals;
        int mask = keys.length - 1;
        int slot = (key * 0x9E3779B9) & mask;
        while (true) {
            GroupScratch v = vals[slot];
            if (v == null) {
                return null;
            }
            if (keys[slot] == key) {
                return v;
            }
            slot = (slot + 1) & mask;
        }
    }

    private void insertGroup(int key, GroupScratch val) {
        if ((this.groupTouchedCount + 1) * 2 >= this.groupKeys.length) {
            int newCap = this.groupKeys.length << 1;
            int[] oldKeys = this.groupKeys;
            GroupScratch[] oldVals = this.groupVals;
            int[] oldTouched = this.groupTouched;
            int oldCount = this.groupTouchedCount;
            int[] newKeys = new int[newCap];
            GroupScratch[] newVals = new GroupScratch[newCap];
            int[] newTouched = new int[newCap];
            int mask = newCap - 1;
            for (int i = 0; i < oldCount; i++) {
                int oldSlot = oldTouched[i];
                int k = oldKeys[oldSlot];
                GroupScratch v = oldVals[oldSlot];
                int slot = (k * 0x9E3779B9) & mask;
                while (newVals[slot] != null) {
                    slot = (slot + 1) & mask;
                }
                newKeys[slot] = k;
                newVals[slot] = v;
                newTouched[i] = slot;
            }
            this.groupKeys = newKeys;
            this.groupVals = newVals;
            this.groupTouched = newTouched;
        }
        int[] keys = this.groupKeys;
        GroupScratch[] vals = this.groupVals;
        int mask = keys.length - 1;
        int slot = (key * 0x9E3779B9) & mask;
        while (vals[slot] != null) {
            slot = (slot + 1) & mask;
        }
        keys[slot] = key;
        vals[slot] = val;
        this.groupTouched[this.groupTouchedCount++] = slot;
    }

    private void clearGroupTable() {
        GroupScratch[] vals = this.groupVals;
        int[] touched = this.groupTouched;
        int count = this.groupTouchedCount;
        for (int i = 0; i < count; i++) {
            vals[touched[i]] = null;
        }
        this.groupTouchedCount = 0;
    }

    private GroupScratch obtainGroup(
        int poolIdx,
        ChunkSectionLayer layer,
        GpuBufferSlice vertexSlice,
        @Nullable GpuBufferSlice indexSlice,
        @Nullable IndexType indexType,
        boolean extendedColors
    ) {
        GroupScratch g;
        if (poolIdx < this.groupPool.size()) {
            g = this.groupPool.get(poolIdx);
        } else {
            g = new GroupScratch();
            this.groupPool.add(g);
        }
        g.layer = layer;
        g.vertexSlice = vertexSlice;
        g.indexSlice = indexSlice;
        g.indexType = indexType;
        g.extendedColors = extendedColors;
        g.drawCount = 0;
        return g;
    }

    private static void markVisibleSectionSprites(ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        Object[] rawSections = sections.elements();
        int sectionCount = sections.size();
        for (int s = 0; s < sectionCount; s++) {
            SectionMesh mesh = ((SectionRenderDispatcher.RenderSection) rawSections[s]).getSectionMesh();
            if (mesh instanceof XenoCompiledSectionMeshExtension ext) {
                TextureAtlasSprite[] animSprites = ext.xeno$getAnimatedSprites();
                if (animSprites != null) {
                    for (int a = 0; a < animSprites.length; a++) {
                        XenoSpriteTracker.markActive(animSprites[a]);
                    }
                }
            }
        }
    }

    private XenoChunkSectionsToRender.DrawGroup obtainRenderGroup(int idx) {
        if (idx < this.renderGroupPool.size()) {
            return this.renderGroupPool.get(idx);
        }
        XenoChunkSectionsToRender.DrawGroup group = new XenoChunkSectionsToRender.DrawGroup();
        this.renderGroupPool.add(group);
        return group;
    }

    private void ensureBatchScratchCapacity(XenoDrawBackend backend, int requiredDraws) {
        if (requiredDraws > this.batchCapacity) {
            this.batchCapacity = Math.max(requiredDraws, this.batchCapacity << 1);
            this.vkMultiDrawView = null;
            this.vkMultiDrawAddr = 0L;
            this.glPtrsView = null;
            this.glPtrsAddr = 0L;
            this.glCountsView = null;
            this.glCountsAddr = 0L;
            this.glBaseVertsView = null;
            this.glBaseVertsAddr = 0L;
        }
        int cap = this.batchCapacity;
        if (backend == XenoDrawBackend.VK_MULTIDRAW && this.vkMultiDrawAddr == 0L) {
            ByteBuffer vkBuf = ByteBuffer.allocateDirect(cap * XenoChunkSectionsToRender.VK_MULTIDRAW_BYTES_PER_DRAW)
                .order(ByteOrder.nativeOrder());
            this.vkMultiDrawView = vkBuf.asIntBuffer();
            this.vkMultiDrawAddr = MemoryAccess.getAddress(vkBuf);
        } else if (backend == XenoDrawBackend.GL_MULTIDRAW && this.glPtrsAddr == 0L) {
            PointerBuffer ptrs = PointerBuffer.allocateDirect(cap);
            this.glPtrsView = ptrs;
            this.glPtrsAddr = ptrs.address();

            ByteBuffer counts = ByteBuffer.allocateDirect(cap * Integer.BYTES).order(ByteOrder.nativeOrder());
            this.glCountsView = counts.asIntBuffer();
            this.glCountsAddr = MemoryAccess.getAddress(counts);

            ByteBuffer baseVerts = ByteBuffer.allocateDirect(cap * Integer.BYTES).order(ByteOrder.nativeOrder());
            this.glBaseVertsView = baseVerts.asIntBuffer();
            this.glBaseVertsAddr = MemoryAccess.getAddress(baseVerts);
        }
    }

    public @Nullable ChunkSectionsToRender prepareChunkRenders(
        ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections,
        @Nullable SectionRenderDispatcher dispatcher,
        OptionsRenderState optionsRenderState,
        LevelRenderState levelRenderState,
        TextureManager textureManager,
        Matrix4fc modelViewMatrix,
        boolean respectTranslucentOrder
    ) {
        XenoDrawBackend backend = XenoDrawBackend.getActiveBackend();
        if (backend == XenoDrawBackend.VANILLA_FALLBACK) {
            markVisibleSectionSprites(visibleSections);
            return null;
        }

        DynamicGpuData dynamicGpuData = RenderSystem.getDynamicUniforms();
        EnumMap<ChunkSectionLayer, List<XenoChunkSectionsToRender.DrawGroup>> outGroups = this.outDrawGroups;
        ChunkSectionLayer[] layers = XENO_LAYERS;
        ArrayList<GroupScratch>[] layerGroups = this.layerGroups;
        for (int l = 0; l < layers.length; l++) {
            outGroups.get(layers[l]).clear();
            layerGroups[l].clear();
        }

        GpuTextureView blockAtlas = textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
        int atlasW = blockAtlas.getWidth(0);
        int atlasH = blockAtlas.getHeight(0);

        if (dispatcher == null || visibleSections.isEmpty()) {
            GpuBufferSlice terrainUbo = dynamicGpuData.writeTerrainTransform(modelViewMatrix, atlasW, atlasH);
            return new XenoChunkSectionsToRender(
                terrainUbo, 0, backend, outGroups, null, null, null, null, null, null
            );
        }

        int sectionInfoCount = 0;
        int maxIndexCount = 0;
        int poolUsed = 0;
        this.clearGroupTable();

        dispatcher.lock();
        try {
            long fadeInMs = Util.toMillis(optionsRenderState.chunkSectionFadeInTime);
            long nowMs = Util.getMillis();
            int lastTranslucentKey = 0;

            Vec3 camPos = levelRenderState.cameraRenderState.pos;
            double camX = camPos.x;
            double camY = camPos.y;
            double camZ = camPos.z;

            Object[] rawSections = visibleSections.elements();
            int sectionCount = visibleSections.size();

            for (int s = 0; s < sectionCount; s++) {
                SectionRenderDispatcher.RenderSection section = (SectionRenderDispatcher.RenderSection) rawSections[s];
                SectionMesh mesh = section.getSectionMesh();
                if (!(mesh instanceof XenoCompiledSectionMeshExtension ext)) {
                    continue;
                }

                TextureAtlasSprite[] animSprites = ext.xeno$getAnimatedSprites();
                if (animSprites != null) {
                    for (int a = 0; a < animSprites.length; a++) {
                        XenoSpriteTracker.markActive(animSprites[a]);
                    }
                }

                int layerMask = ext.xeno$getActiveLayersMask();
                if (layerMask == 0) {
                    continue;
                }

                BlockPos origin = section.getRenderOrigin();
                int ox = origin.getX();
                int oy = origin.getY();
                int oz = origin.getZ();

                double minX, minY, minZ, maxX, maxY, maxZ;
                if (ext.xeno$hasTightBounds()) {
                    minX = ox + ext.xeno$minX();
                    minY = oy + ext.xeno$minY();
                    minZ = oz + ext.xeno$minZ();
                    maxX = ox + ext.xeno$maxX();
                    maxY = oy + ext.xeno$maxY();
                    maxZ = oz + ext.xeno$maxZ();
                } else {
                    minX = ox;
                    minY = oy;
                    minZ = oz;
                    maxX = ox + 16.0;
                    maxY = oy + 16.0;
                    maxZ = oz + 16.0;
                }

                int facingMask = UNASSIGNED_BIT;
                if (camX >= minX - 0.01) facingMask |= EAST_BIT;
                if (camX <= maxX + 0.01) facingMask |= WEST_BIT;
                if (camY >= minY - 0.01) facingMask |= UP_BIT;
                if (camY <= maxY + 0.01) facingMask |= DOWN_BIT;
                if (camZ >= minZ - 0.01) facingMask |= SOUTH_BIT;
                if (camZ <= maxZ + 0.01) facingMask |= NORTH_BIT;

                float sectionVisibility = section.getVisibility(nowMs, fadeInMs);

                while (layerMask != 0) {
                    int l = Integer.numberOfTrailingZeros(layerMask);
                    layerMask &= layerMask - 1;
                    ChunkSectionLayer layer = layers[l];
                    if (!ext.xeno$ensureLayerSlice(l, layer, dispatcher)) {
                        continue;
                    }

                    int sectionInfoIndex = sectionInfoCount++;
                    if (sectionInfoCount > this.sectionCapacity || this.sectionDataAddr == 0L) {
                        int newCap = Math.max(this.sectionCapacity, sectionInfoCount);
                        if (sectionInfoCount > this.sectionCapacity) {
                            newCap = this.sectionCapacity << 1;
                            this.sectionCapacity = newCap;
                        }
                        this.sectionDataAddr = MemoryAccess.reallocateMemory(
                            this.sectionDataAddr,
                            (long) newCap * XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW
                        );
                    }

                    long secSrc = this.sectionDataAddr + (long) sectionInfoIndex * XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW;
                    MemoryAccess.putInt(secSrc, ox);
                    MemoryAccess.putInt(secSrc + 4L, oy);
                    MemoryAccess.putInt(secSrc + 8L, oz);
                    MemoryAccess.putFloat(secSrc + 12L, sectionVisibility);
                    MemoryAccess.putInt(secSrc + 16L, ext.xeno$getBufferStartOffset(l));
                    MemoryAccess.putInt(secSrc + 20L, ext.xeno$getBakedBufferOffset(l));
                    MemoryAccess.putLong(secSrc + 24L, 0L);

                    int key = ext.xeno$getDrawGroupKey(l);
                    GroupScratch drawGroup = null;
                    boolean isTranslucent = layer.translucent();
                    if (isTranslucent && respectTranslucentOrder) {
                        if (key == lastTranslucentKey) {
                            ArrayList<GroupScratch> lg = layerGroups[l];
                            if (!lg.isEmpty()) {
                                drawGroup = lg.get(lg.size() - 1);
                            }
                        }
                        lastTranslucentKey = key;
                    } else {
                        drawGroup = this.findGroup(key);
                    }

                    if (drawGroup == null) {
                        drawGroup = this.obtainGroup(
                            poolUsed++,
                            layer,
                            ext.xeno$getVertexSlice(l),
                            ext.xeno$getIndexSlice(l),
                            ext.xeno$getIndexType(l),
                            ext.xeno$hasExtendedColors(l)
                        );
                        layerGroups[l].add(drawGroup);
                        if (!isTranslucent || !respectTranslucentOrder) {
                            this.insertGroup(key, drawGroup);
                        }
                    }

                    int firstIndex = ext.xeno$getFirstIndex(l);
                    boolean customIndex = ext.xeno$hasCustomIndexBuffer(l);
                    int[] facingRanges = !customIndex ? ext.xeno$getFacingRanges(layer) : null;

                    if (facingRanges != null) {
                        int runStart = -1;
                        int runVerts = 0;
                        for (int f = 0; f < XenoSectionLayerBuffer.FACING_COUNT; f++) {
                            int count = facingRanges[f * 2 + 1];
                            if (count > 0 && (facingMask & (1 << f)) != 0) {
                                int offset = facingRanges[f * 2];
                                if (runStart < 0) {
                                    runStart = offset;
                                    runVerts = count;
                                } else if (offset == runStart + runVerts) {
                                    runVerts += count;
                                } else {
                                    int idxCount = (runVerts >> 2) * 6;
                                    if (idxCount > maxIndexCount) {
                                        maxIndexCount = idxCount;
                                    }
                                    drawGroup.addDraw(idxCount, 0, runStart, sectionInfoIndex);
                                    runStart = offset;
                                    runVerts = count;
                                }
                            } else if (runStart >= 0) {
                                int idxCount = (runVerts >> 2) * 6;
                                if (idxCount > maxIndexCount) {
                                    maxIndexCount = idxCount;
                                }
                                drawGroup.addDraw(idxCount, 0, runStart, sectionInfoIndex);
                                runStart = -1;
                                runVerts = 0;
                            }
                        }
                        if (runStart >= 0) {
                            int idxCount = (runVerts >> 2) * 6;
                            if (idxCount > maxIndexCount) {
                                maxIndexCount = idxCount;
                            }
                            drawGroup.addDraw(idxCount, 0, runStart, sectionInfoIndex);
                        }
                    } else {
                        int idxCount = ext.xeno$getIndexCount(l);
                        if (!customIndex && idxCount > maxIndexCount) {
                            maxIndexCount = idxCount;
                        }
                        drawGroup.addDraw(idxCount, firstIndex, 0, sectionInfoIndex);
                    }
                }
            }
        } finally {
            dispatcher.unlock();
            this.clearGroupTable();
        }

        int totalDraws = 0;
        for (int l = 0; l < layers.length; l++) {
            ArrayList<GroupScratch> lg = layerGroups[l];
            int lgSize = lg.size();
            for (int i = 0; i < lgSize; i++) {
                totalDraws += lg.get(i).drawCount;
            }
        }

        GpuBufferSlice terrainUbo = dynamicGpuData.writeTerrainTransform(modelViewMatrix, atlasW, atlasH);
        if (totalDraws == 0) {
            return new XenoChunkSectionsToRender(
                terrainUbo, 0, backend, outGroups, null, null, null, null, null, null
            );
        }

        this.ensureBatchScratchCapacity(backend, totalDraws);

        long sectionBytes = (long) totalDraws * XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW;
        TransientMemory transientMemory = RenderSystem.getDevice().createCommandEncoder().transientMemory();

        GpuBufferSlice.MappedView sectionView = transientMemory.allocateGpuMapped(
            sectionBytes,
            256L,
            GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER
        );
        ByteBuffer secBuf = sectionView.data();
        long secDstBase = MemoryAccess.getAddress(secBuf) + secBuf.position();
        GpuBufferSlice sectionDataSlice = sectionView.slice();

        GpuBufferSlice indirectCmdSlice = null;
        long indirectCmdAddr = 0L;
        if (backend == XenoDrawBackend.VK_INDIRECT) {
            GpuBufferSlice.MappedView indirectView = transientMemory.allocateGpuMapped(
                (long) totalDraws * XenoChunkSectionsToRender.VK_INDIRECT_BYTES_PER_DRAW,
                4L,
                GpuBuffer.USAGE_INDIRECT_PARAMETERS
            );
            ByteBuffer indBuf = indirectView.data();
            indirectCmdAddr = MemoryAccess.getAddress(indBuf) + indBuf.position();
            indirectCmdSlice = indirectView.slice();
        }

            long sectionDataBase = this.sectionDataAddr;

            long vkMultiDrawDst = this.vkMultiDrawAddr;
            long glPtrsDst = this.glPtrsAddr;
            long glCountsDst = this.glCountsAddr;
            long glBaseVertsDst = this.glBaseVertsAddr;

            int renderGroupIdx = 0;
            int drawCursor = 0;

            for (int l = 0; l < layers.length; l++) {
                ChunkSectionLayer layer = layers[l];
                ArrayList<GroupScratch> lg = layerGroups[l];
                int lgSize = lg.size();
                boolean reverseTranslucent = layer.translucent() && respectTranslucentOrder;
                List<XenoChunkSectionsToRender.DrawGroup> outList = outGroups.get(layer);

                for (int i = 0; i < lgSize; i++) {
                    GroupScratch g = lg.get(reverseTranslucent ? (lgSize - 1 - i) : i);
                    int count = g.drawCount;
                    if (count <= 0) {
                        continue;
                    }

                    int groupBaseDraw = drawCursor;
                    XenoChunkSectionsToRender.DrawGroup renderGroup = this.obtainRenderGroup(renderGroupIdx++);
                    renderGroup.set(g.vertexSlice, g.indexSlice, g.indexType, groupBaseDraw, count, g.extendedColors);
                    outList.add(renderGroup);

                    long srcAddr = g.drawAddr;
                    int indexByteShift = g.indexType == IndexType.INT ? 2 : 1;

                    for (int k = 0; k < count; k++) {
                        int d = reverseTranslucent ? (count - 1 - k) : k;
                        long s16 = (long) d << 4;
                        long lo = MemoryAccess.getLong(srcAddr + s16);
                        long hi = MemoryAccess.getLong(srcAddr + s16 + 8L);
                        int indexCount = (int) lo;
                        int firstIndex = (int) (lo >>> 32);
                        int baseVertex = (int) hi;
                        int secIdx = (int) (hi >>> 32);

                        long secDst = secDstBase + (long) drawCursor * XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW;
                        long secSrc = sectionDataBase + (long) secIdx * XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW;
                        MemoryAccess.copyMemory(secSrc, secDst, XenoChunkSectionsToRender.SECTION_BYTES_PER_DRAW);

                        switch (backend) {
                            case VK_MULTIDRAW -> {
                                long cmdDst = vkMultiDrawDst + (long) drawCursor * XenoChunkSectionsToRender.VK_MULTIDRAW_BYTES_PER_DRAW;
                                MemoryAccess.putInt(cmdDst, firstIndex);
                                MemoryAccess.putInt(cmdDst + 4L, indexCount);
                                MemoryAccess.putInt(cmdDst + 8L, baseVertex);
                            }
                            case GL_MULTIDRAW -> {
                                MemoryAccess.putAddress(
                                    glPtrsDst + (long) drawCursor * Pointer.POINTER_SIZE,
                                    firstIndex == 0 ? 0L : ((long) firstIndex << indexByteShift)
                                );
                                MemoryAccess.putInt(glCountsDst + (long) drawCursor * Integer.BYTES, indexCount);
                                MemoryAccess.putInt(glBaseVertsDst + (long) drawCursor * Integer.BYTES, baseVertex);
                            }
                            case VK_INDIRECT -> {
                                long cmdDst = indirectCmdAddr + (long) drawCursor * XenoChunkSectionsToRender.VK_INDIRECT_BYTES_PER_DRAW;
                                MemoryAccess.putInt(cmdDst, indexCount);
                                MemoryAccess.putInt(cmdDst + 4L, 1);
                                MemoryAccess.putInt(cmdDst + 8L, firstIndex);
                                MemoryAccess.putInt(cmdDst + 12L, baseVertex);
                                MemoryAccess.putInt(cmdDst + 16L, 0);
                            }
                            case VANILLA_FALLBACK -> {
                            }
                        }

                        drawCursor++;
                    }
                }
            }

        return new XenoChunkSectionsToRender(
            terrainUbo,
            maxIndexCount,
            backend,
            outGroups,
            sectionDataSlice,
            this.vkMultiDrawView,
            this.glPtrsView,
            this.glCountsView,
            this.glBaseVertsView,
            indirectCmdSlice
        );
    }

    public void endFrame() {
    }

    public void close() {
        if (this.sectionDataAddr != 0L) {
            MemoryAccess.freeMemory(this.sectionDataAddr);
            this.sectionDataAddr = 0L;
        }
        for (int i = 0; i < this.groupPool.size(); i++) {
            this.groupPool.get(i).free();
        }
    }

    private static final class GroupScratch {
        ChunkSectionLayer layer;
        GpuBufferSlice vertexSlice;
        @Nullable GpuBufferSlice indexSlice;
        @Nullable IndexType indexType;
        boolean extendedColors;
        long drawAddr = MemoryAccess.allocateMemory(512L << 4);
        int drawCapacity = 512;
        int drawCount;

        void addDraw(int indexCount, int firstIndex, int baseVertex, int sectionInfoIndex) {
            int idx = this.drawCount;
            if (idx >= this.drawCapacity) {
                this.grow();
            }
            this.drawCount = idx + 1;
            long ptr = this.drawAddr + ((long) idx << 4);
            MemoryAccess.putLong(ptr, ((long) firstIndex << 32) | (indexCount & 0xFFFFFFFFL));
            MemoryAccess.putLong(ptr + 8L, ((long) sectionInfoIndex << 32) | (baseVertex & 0xFFFFFFFFL));
        }

        private void grow() {
            int newCap = this.drawCapacity == 0 ? 512 : (this.drawCapacity << 1);
            this.drawAddr = MemoryAccess.reallocateMemory(this.drawAddr, (long) newCap << 4);
            this.drawCapacity = newCap;
        }

        void free() {
            if (this.drawAddr != 0L) {
                MemoryAccess.freeMemory(this.drawAddr);
                this.drawAddr = 0L;
                this.drawCapacity = 0;
            }
        }
    }
}

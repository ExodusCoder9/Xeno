package com.xeno.client.mixin;

import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.culling.XenoBranchlessFrustum;
import com.xeno.client.common.render.culling.XenoDirectionalVisGraph;
import com.xeno.client.common.render.culling.XenoFrustumProvider;
import com.xeno.client.common.render.culling.XenoNativeOcclusion;
import com.xeno.client.common.render.culling.XenoOcclusionSnapshot;
import com.xeno.client.common.render.culling.XenoViewAreaExtension;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ChunkLoadingRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Mixin(SectionOcclusionGraph.class)
public abstract class XenoSectionOcclusionGraphMixin {
    @Unique
    private static final int DIR_DOWN_BIT = 1 << Direction.DOWN.ordinal();
    @Unique
    private static final int DIR_UP_BIT = 1 << Direction.UP.ordinal();
    @Unique
    private static final int DIR_NORTH_BIT = 1 << Direction.NORTH.ordinal();
    @Unique
    private static final int DIR_SOUTH_BIT = 1 << Direction.SOUTH.ordinal();
    @Unique
    private static final int DIR_WEST_BIT = 1 << Direction.WEST.ordinal();
    @Unique
    private static final int DIR_EAST_BIT = 1 << Direction.EAST.ordinal();

    @Shadow
    private boolean needsFullUpdate;

    @Shadow
    private @Nullable Future<?> fullUpdateTask;

    @Shadow
    private @Nullable ViewArea viewArea;

    @Shadow
    @Final
    private AtomicBoolean needsFrustumUpdate;

    @Shadow
    @Final
    private LongOpenHashSet emptySections;

    @Shadow
    @Final
    private LongOpenHashSet loadedChunks;

    @Shadow
    private volatile @Nullable BlockingQueue<SectionRenderDispatcher.RenderSection> nextSectionsToPropagateFrom;

    @Unique
    private AtomicReference<@Nullable XenoOcclusionSnapshot> xeno$activeSnapshot;

    @Unique
    private @Nullable XenoOcclusionSnapshot xeno$snapshotA;

    @Unique
    private @Nullable XenoOcclusionSnapshot xeno$snapshotB;

    @Unique
    private Object xeno$publishLock;

    @Unique
    private ConcurrentLinkedQueue<SectionRenderDispatcher.RenderSection> xeno$pendingPropagations;

    @Unique
    private LongArrayList xeno$deltaAddedLoaded;

    @Unique
    private LongArrayList xeno$deltaRemovedLoaded;

    @Unique
    private LongArrayList xeno$deltaAddedEmpty;

    @Unique
    private LongArrayList xeno$deltaRemovedEmpty;

    @Unique
    private volatile boolean xeno$hasPendingDeltas;

    @Unique
    private Frustum xeno$reusableOffsetFrustum;

    @Unique
    private boolean xeno$lastNativeEnabled;

    @Unique
    private void xeno$ensureInit() {
        if (this.xeno$activeSnapshot == null) {
            this.xeno$activeSnapshot = new AtomicReference<>();
            this.xeno$publishLock = new Object();
            this.xeno$pendingPropagations = new ConcurrentLinkedQueue<>();
            this.xeno$deltaAddedLoaded = new LongArrayList();
            this.xeno$deltaRemovedLoaded = new LongArrayList();
            this.xeno$deltaAddedEmpty = new LongArrayList();
            this.xeno$deltaRemovedEmpty = new LongArrayList();
            this.xeno$reusableOffsetFrustum = new Frustum(new Matrix4f(), new Matrix4f());
            this.xeno$lastNativeEnabled = XenoConfig.isNativeOcclusionCulling();
        }
    }

    @Unique
    private boolean xeno$isNativeActive() {
        return XenoConfig.isNativeOcclusionCulling() && XenoNativeOcclusion.isAvailable() && this.viewArea != null;
    }

    @Unique
    private static int xeno$getFloorMod(int a, int b) {
        int r = a % b;
        return r < 0 ? r + b : r;
    }

    @Unique
    private static boolean xeno$isInViewDistance(int camSX, int camSZ, int viewDist, int sx, int sz) {
        long dx = Math.max(0, Math.abs(sx - camSX) - 1);
        long dz = Math.max(0, Math.abs(sz - camSZ) - 1);
        return (dx * dx + dz * dz) < ((long) viewDist * (long) viewDist);
    }

    @Unique
    private static long xeno$getSectionVisMask(SectionRenderDispatcher.RenderSection sec) {
        SectionMesh mesh = sec.getSectionMesh();
        if (mesh == CompiledSectionMesh.EMPTY || mesh == CompiledSectionMesh.UNCOMPILED) {
            return XenoDirectionalVisGraph.FULL_VISIBILITY_MASK;
        }
        if (mesh instanceof XenoCompiledSectionMeshExtension ext) {
            long[] dirMasks = ext.xeno$getDirectionalMasks();
            if (dirMasks != null && dirMasks.length > 0) {
                return dirMasks[0];
            }
            return ext.xeno$getVisibilityMask();
        }
        return XenoDirectionalVisGraph.FULL_VISIBILITY_MASK;
    }

    @Unique
    private void xeno$initSnapshotForViewArea(XenoOcclusionSnapshot snap, ViewArea va) {
        int size = va.size();
        snap.ensureCapacity(size);
        snap.viewDistance = va.getViewDistance();
        snap.radius = snap.viewDistance;
        snap.gridXZ = snap.viewDistance * 2 + 1;
        snap.minSectionY = va.minSectionY();
        snap.maxSectionY = va.maxSectionY();
        snap.gridY = va.sectionCount();
        SectionPos center = va.getCameraSectionPos();
        snap.storageCenterX = center.x();
        snap.storageCenterZ = center.z();
        snap.setTreeCount(0);
        snap.setWaitingCount(0);
        snap.waitingByChunk.clear();
        RotatingSectionStorage<SectionRenderDispatcher.RenderSection> storage = ((XenoViewAreaExtension) va).xeno$getSections();
        SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;
        storage.forEach(sec -> byIdx[sec.index] = sec);
    }

    @Inject(method = "waitAndReset", at = @At("TAIL"))
    private void xeno$onWaitAndReset(@Nullable ViewArea viewArea, CallbackInfo ci) {
        this.xeno$ensureInit();
        this.xeno$activeSnapshot.set(null);
        this.xeno$pendingPropagations.clear();
        this.xeno$deltaAddedLoaded.clear();
        this.xeno$deltaRemovedLoaded.clear();
        this.xeno$deltaAddedEmpty.clear();
        this.xeno$deltaRemovedEmpty.clear();
        this.xeno$hasPendingDeltas = false;
        if (viewArea == null) {
            return;
        }
        if (this.xeno$snapshotA == null) {
            this.xeno$snapshotA = new XenoOcclusionSnapshot();
            this.xeno$snapshotB = new XenoOcclusionSnapshot();
        }
        this.xeno$initSnapshotForViewArea(this.xeno$snapshotA, viewArea);
        this.xeno$initSnapshotForViewArea(this.xeno$snapshotB, viewArea);
    }

    @Inject(method = "update", at = @At("HEAD"))
    private void xeno$onUpdateHead(CameraRenderState camera, int fov, ChunkLoadingRenderState chunkLoading, CallbackInfo ci) {
        this.xeno$ensureInit();
        boolean active = this.xeno$isNativeActive();
        if (active != this.xeno$lastNativeEnabled) {
            this.xeno$lastNativeEnabled = active;
            this.needsFullUpdate = true;
            this.needsFrustumUpdate.set(true);
        }
    }

    @Inject(method = "schedulePropagationFrom", at = @At("HEAD"))
    private void xeno$onSchedulePropagation(SectionRenderDispatcher.RenderSection section, CallbackInfo ci) {
        if (this.xeno$isNativeActive()) {
            this.xeno$ensureInit();
            this.xeno$pendingPropagations.add(section);
        }
    }

    @Unique
    private static void xeno$markEmptySections(XenoOcclusionSnapshot snap) {
        int emptyCount = snap.getEmptyCount();
        SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;
        for (int i = 0; i < emptyCount; i++) {
            int idx = MemoryAccess.getInt(snap.emptyIndicesAddr + (long) i * 4L);
            SectionRenderDispatcher.RenderSection sec = byIdx[idx];
            if (sec != null && sec.sectionMesh.compareAndSet(CompiledSectionMesh.UNCOMPILED, CompiledSectionMesh.EMPTY)) {
                sec.updateUploadTime();
            }
        }
    }

    @Unique
    private static void xeno$applyChunkDelta(XenoOcclusionSnapshot snap, long chunkLong, boolean loaded) {
        int cx = ChunkPos.getX(chunkLong);
        int cz = ChunkPos.getZ(chunkLong);
        if (cx < snap.storageCenterX - snap.radius || cx > snap.storageCenterX + snap.radius
                || cz < snap.storageCenterZ - snap.radius || cz > snap.storageCenterZ + snap.radius) {
            return;
        }
        int mx = xeno$getFloorMod(cx, snap.gridXZ);
        int mz = xeno$getFloorMod(cz, snap.gridXZ);
        int base = (mz * snap.gridY) * snap.gridXZ + mx;
        int step = snap.gridXZ;
        for (int y = 0; y < snap.gridY; y++) {
            int idx = base + y * step;
            long addr = snap.secFlagsAddr + idx;
            byte f = MemoryAccess.getByte(addr);
            byte nf = loaded ? (byte) (f | 1) : (byte) (f & ~1);
            if (nf != f) {
                MemoryAccess.putByte(addr, nf);
            }
        }
    }

    @Unique
    private static void xeno$applySectionEmptyDelta(XenoOcclusionSnapshot snap, ViewArea va, long secLong, boolean empty) {
        SectionRenderDispatcher.RenderSection sec = ((XenoViewAreaExtension) va).xeno$getSections().getValue(secLong);
        if (sec != null) {
            int idx = sec.index;
            if (idx >= 0 && idx < snap.totalSections) {
                long addr = snap.secFlagsAddr + idx;
                byte f = MemoryAccess.getByte(addr);
                byte nf = empty ? (byte) (f | 2) : (byte) (f & ~2);
                if (nf != f) {
                    MemoryAccess.putByte(addr, nf);
                }
            }
        }
    }

    @Inject(method = "updateLoadedChunks", at = @At("TAIL"))
    private void xeno$onUpdateLoadedChunks(LongOpenHashSet added, LongOpenHashSet removed, CallbackInfo ci) {
        if (!this.xeno$isNativeActive()) {
            return;
        }
        this.xeno$ensureInit();
        XenoOcclusionSnapshot snap = this.xeno$activeSnapshot.get();
        if (snap != null) {
            added.forEach(chunkLong -> xeno$applyChunkDelta(snap, chunkLong, true));
            removed.forEach(chunkLong -> xeno$applyChunkDelta(snap, chunkLong, false));
        }
        if (this.fullUpdateTask != null && !this.fullUpdateTask.isDone()) {
            this.xeno$deltaAddedLoaded.addAll(added);
            this.xeno$deltaRemovedLoaded.addAll(removed);
            this.xeno$hasPendingDeltas = true;
        }
    }

    @Inject(method = "updateEmptySections", at = @At("TAIL"))
    private void xeno$onUpdateEmptySections(LongOpenHashSet added, LongOpenHashSet removed, CallbackInfo ci) {
        ViewArea va = this.viewArea;
        if (!this.xeno$isNativeActive() || va == null) {
            return;
        }
        this.xeno$ensureInit();
        XenoOcclusionSnapshot snap = this.xeno$activeSnapshot.get();
        if (snap != null) {
            added.forEach(secLong -> xeno$applySectionEmptyDelta(snap, va, secLong, true));
            removed.forEach(secLong -> xeno$applySectionEmptyDelta(snap, va, secLong, false));
        }
        if (this.fullUpdateTask != null && !this.fullUpdateTask.isDone()) {
            this.xeno$deltaAddedEmpty.addAll(added);
            this.xeno$deltaRemovedEmpty.addAll(removed);
            this.xeno$hasPendingDeltas = true;
        }
    }

    @Inject(method = "expectedChunks", at = @At("HEAD"), cancellable = true)
    private void xeno$expectedChunksNative(CallbackInfoReturnable<LongCollection> cir) {
        if (!this.xeno$isNativeActive()) {
            return;
        }
        this.xeno$ensureInit();
        XenoOcclusionSnapshot snap = this.xeno$activeSnapshot.get();
        if (snap == null || snap.waitingByChunk.isEmpty()) {
            cir.setReturnValue(LongSets.EMPTY_SET);
        } else {
            cir.setReturnValue(snap.waitingByChunk.keySet());
        }
    }

    @Inject(method = "scheduleFullUpdate", at = @At("HEAD"), cancellable = true)
    private void xeno$scheduleFullUpdateNative(CameraRenderState camera, CallbackInfo ci) {
        if (!this.xeno$isNativeActive()) {
            return;
        }
        this.xeno$ensureInit();
        ViewArea va = this.viewArea;
        if (va == null || this.xeno$snapshotA == null || this.xeno$snapshotB == null) {
            return;
        }
        ci.cancel();
        this.needsFullUpdate = false;

        XenoOcclusionSnapshot active = this.xeno$activeSnapshot.get();
        XenoOcclusionSnapshot target = (active == this.xeno$snapshotA) ? this.xeno$snapshotB : this.xeno$snapshotA;
        if (target.totalSections != va.size() || target.sectionsByIndex.length < va.size()) {
            this.xeno$initSnapshotForViewArea(target, va);
        } else {
            SectionPos center = va.getCameraSectionPos();
            target.storageCenterX = center.x();
            target.storageCenterZ = center.z();
            target.viewDistance = va.getViewDistance();
            target.radius = target.viewDistance;
        }

        LongOpenHashSet emptySnap = this.emptySections.clone();
        LongOpenHashSet loadedSnap = this.loadedChunks.clone();
        Vec3 camPos = camera.pos;
        boolean smartCull = camera.smartCull;
        SectionPos camCenterPos = va.getCameraSectionPos();
        int storageCX = camCenterPos.x();
        int storageCZ = camCenterPos.z();

        this.xeno$deltaAddedLoaded.clear();
        this.xeno$deltaRemovedLoaded.clear();
        this.xeno$deltaAddedEmpty.clear();
        this.xeno$deltaRemovedEmpty.clear();
        this.xeno$hasPendingDeltas = false;

        BlockingQueue<SectionRenderDispatcher.RenderSection> inFlightQueue = new LinkedBlockingQueue<>();
        this.nextSectionsToPropagateFrom = inFlightQueue;

        this.fullUpdateTask = CompletableFuture.runAsync(() -> {
            long fullStartNs = System.nanoTime();
            target.storageCenterX = storageCX;
            target.storageCenterZ = storageCZ;
            target.waitingByChunk.clear();

            int total = target.totalSections;
            SectionRenderDispatcher.RenderSection[] byIdx = target.sectionsByIndex;
            long coordsBase = target.secCoordsAddr;
            long visBase = target.visMasksAddr;
            long flagsBase = target.secFlagsAddr;

            for (int i = 0; i < total; i++) {
                SectionRenderDispatcher.RenderSection sec = byIdx[i];
                long secNode = sec.getSectionNode();
                int sx = SectionPos.x(secNode);
                int sy = SectionPos.y(secNode);
                int sz = SectionPos.z(secNode);
                long cOff = coordsBase + (long) i * 12L;
                MemoryAccess.putInt(cOff, sx);
                MemoryAccess.putInt(cOff + 4L, sy);
                MemoryAccess.putInt(cOff + 8L, sz);

                long chunkLong = ChunkPos.fromSectionNode(secNode);
                byte flag = 0;
                if (loadedSnap.contains(chunkLong)) {
                    flag |= 1;
                }
                if (emptySnap.contains(secNode)) {
                    flag |= 2;
                }
                MemoryAccess.putByte(flagsBase + i, flag);
                MemoryAccess.putLong(visBase + (long) i * 8L, xeno$getSectionVisMask(sec));
            }

            BlockPos camBlockPos = BlockPos.containing(camPos);
            int camSX = SectionPos.blockToSectionCoord(camBlockPos.getX());
            int camSY = SectionPos.blockToSectionCoord(camBlockPos.getY());
            int camSZ = SectionPos.blockToSectionCoord(camBlockPos.getZ());

            int seedCount = 0;
            SectionRenderDispatcher.RenderSection camSec = ((XenoViewAreaExtension) va).xeno$getSections().getValue(camSX, camSY, camSZ);
            if (camSec != null) {
                MemoryAccess.putInt(target.seedIndicesAddr, camSec.index);
                MemoryAccess.putByte(target.seedDirsAddr, (byte) 0);
                MemoryAccess.putByte(target.seedSrcDirsAddr, (byte) 0);
                seedCount = 1;
            } else {
                boolean belowMin = camSY < target.minSectionY;
                int clampY = belowMin ? target.minSectionY : target.maxSectionY;
                int vd = target.viewDistance;
                int entryDirBit = belowMin ? DIR_UP_BIT : DIR_DOWN_BIT;
                RotatingSectionStorage<SectionRenderDispatcher.RenderSection> storage = ((XenoViewAreaExtension) va).xeno$getSections();
                for (int dx = -vd; dx <= vd; dx++) {
                    for (int dz = -vd; dz <= vd; dz++) {
                        int sx = camSX + dx;
                        int sz = camSZ + dz;
                        SectionRenderDispatcher.RenderSection sec = storage.getValue(sx, clampY, sz);
                        if (sec != null && xeno$isInViewDistance(camSX, camSZ, vd, sx, sz)) {
                            int dirs = entryDirBit;
                            if (dx > 0) dirs |= DIR_EAST_BIT;
                            else if (dx < 0) dirs |= DIR_WEST_BIT;
                            if (dz > 0) dirs |= DIR_SOUTH_BIT;
                            else if (dz < 0) dirs |= DIR_NORTH_BIT;
                            MemoryAccess.putInt(target.seedIndicesAddr + (long) seedCount * 4L, sec.index);
                            MemoryAccess.putByte(target.seedDirsAddr + seedCount, (byte) dirs);
                            MemoryAccess.putByte(target.seedSrcDirsAddr + seedCount, (byte) entryDirBit);
                            seedCount++;
                        }
                    }
                }
            }

            XenoNativeOcclusion.runOcclusionBfs(
                    target,
                    camSX, camSY, camSZ,
                    camPos.x, camPos.y, camPos.z,
                    smartCull,
                    true,
                    seedCount
            );
            xeno$markEmptySections(target);

            int waitCount = target.getWaitingCount();
            for (int i = 0; i < waitCount; i++) {
                int idx = MemoryAccess.getInt(target.waitingIndicesAddr + (long) i * 4L);
                long chunkLong = ChunkPos.fromSectionNode(byIdx[idx].getSectionNode());
                IntArrayList list = target.waitingByChunk.get(chunkLong);
                if (list == null) {
                    list = new IntArrayList(4);
                    target.waitingByChunk.put(chunkLong, list);
                }
                list.add(idx);
            }

            XenoNativeOcclusion.recordFullUpdateNs(System.nanoTime() - fullStartNs);

            synchronized (this.xeno$publishLock) {
                this.xeno$activeSnapshot.set(target);
                SectionRenderDispatcher.RenderSection polled;
                while ((polled = inFlightQueue.poll()) != null) {
                    this.xeno$pendingPropagations.add(polled);
                }
                this.nextSectionsToPropagateFrom = null;
                this.needsFrustumUpdate.set(true);
            }
        }, Util.backgroundExecutor());
    }

    @Inject(method = "runPartialUpdate", at = @At("HEAD"), cancellable = true)
    private void xeno$runPartialUpdateNative(CameraRenderState camera, LongSet loadedExpectedChunks, CallbackInfo ci) {
        if (!this.xeno$isNativeActive()) {
            return;
        }
        this.xeno$ensureInit();
        ci.cancel();
        long partialStartNs = System.nanoTime();
        synchronized (this.xeno$publishLock) {
            XenoOcclusionSnapshot snap = this.xeno$activeSnapshot.get();
            ViewArea va = this.viewArea;
            if (snap == null || va == null) {
                return;
            }

            if (this.xeno$hasPendingDeltas) {
                for (int i = 0; i < this.xeno$deltaAddedLoaded.size(); i++) {
                    xeno$applyChunkDelta(snap, this.xeno$deltaAddedLoaded.getLong(i), true);
                }
                for (int i = 0; i < this.xeno$deltaRemovedLoaded.size(); i++) {
                    xeno$applyChunkDelta(snap, this.xeno$deltaRemovedLoaded.getLong(i), false);
                }
                for (int i = 0; i < this.xeno$deltaAddedEmpty.size(); i++) {
                    xeno$applySectionEmptyDelta(snap, va, this.xeno$deltaAddedEmpty.getLong(i), true);
                }
                for (int i = 0; i < this.xeno$deltaRemovedEmpty.size(); i++) {
                    xeno$applySectionEmptyDelta(snap, va, this.xeno$deltaRemovedEmpty.getLong(i), false);
                }
                this.xeno$deltaAddedLoaded.clear();
                this.xeno$deltaRemovedLoaded.clear();
                this.xeno$deltaAddedEmpty.clear();
                this.xeno$deltaRemovedEmpty.clear();
                this.xeno$hasPendingDeltas = false;
            }

            int seedCount = 0;
            int maxSeeds = snap.totalSections;

            if (!loadedExpectedChunks.isEmpty() && !snap.waitingByChunk.isEmpty()) {
                var it = loadedExpectedChunks.longIterator();
                while (it.hasNext()) {
                    long chunkLong = it.nextLong();
                    IntArrayList waiting = snap.waitingByChunk.remove(chunkLong);
                    if (waiting != null) {
                        xeno$applyChunkDelta(snap, chunkLong, true);
                        for (int i = 0; i < waiting.size(); i++) {
                            int idx = waiting.getInt(i);
                            if (seedCount < maxSeeds) {
                                MemoryAccess.putInt(snap.seedIndicesAddr + (long) seedCount * 4L, idx);
                                seedCount++;
                            }
                        }
                    }
                }
            }

            if (!snap.waitingByChunk.isEmpty() && !this.loadedChunks.isEmpty()) {
                long[] remainingWaiting = snap.waitingByChunk.keySet().toLongArray();
                for (int w = 0; w < remainingWaiting.length; w++) {
                    long chunkLong = remainingWaiting[w];
                    if (this.loadedChunks.contains(chunkLong)) {
                        IntArrayList waiting = snap.waitingByChunk.remove(chunkLong);
                        if (waiting != null) {
                            xeno$applyChunkDelta(snap, chunkLong, true);
                            for (int i = 0; i < waiting.size(); i++) {
                                int idx = waiting.getInt(i);
                                if (seedCount < maxSeeds) {
                                    MemoryAccess.putInt(snap.seedIndicesAddr + (long) seedCount * 4L, idx);
                                    seedCount++;
                                }
                            }
                        }
                    }
                }
            }

            SectionRenderDispatcher.RenderSection polled;
            while ((polled = this.xeno$pendingPropagations.poll()) != null) {
                int idx = polled.index;
                if (idx >= 0 && idx < snap.totalSections && snap.sectionsByIndex[idx] == polled) {
                    MemoryAccess.putLong(snap.visMasksAddr + (long) idx * 8L, xeno$getSectionVisMask(polled));
                    boolean empty = this.emptySections.contains(polled.getSectionNode());
                    byte f = MemoryAccess.getByte(snap.secFlagsAddr + idx);
                    MemoryAccess.putByte(snap.secFlagsAddr + idx, empty ? (byte) (f | 2) : (byte) (f & ~2));
                    if (seedCount < maxSeeds) {
                        MemoryAccess.putInt(snap.seedIndicesAddr + (long) seedCount * 4L, idx);
                        seedCount++;
                    }
                }
            }

            if (seedCount > 0) {
                int prevTreeCount = snap.getTreeCount();
                BlockPos camBlockPos = BlockPos.containing(camera.pos);
                int camSX = SectionPos.blockToSectionCoord(camBlockPos.getX());
                int camSY = SectionPos.blockToSectionCoord(camBlockPos.getY());
                int camSZ = SectionPos.blockToSectionCoord(camBlockPos.getZ());

                int newTreeCount = XenoNativeOcclusion.runOcclusionBfs(
                        snap,
                        camSX, camSY, camSZ,
                        camera.pos.x, camera.pos.y, camera.pos.z,
                        camera.smartCull,
                        false,
                        seedCount
                );
                xeno$markEmptySections(snap);

                int waitCount = snap.getWaitingCount();
                SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;
                for (int i = 0; i < waitCount; i++) {
                    int idx = MemoryAccess.getInt(snap.waitingIndicesAddr + (long) i * 4L);
                    long chunkLong = ChunkPos.fromSectionNode(byIdx[idx].getSectionNode());
                    IntArrayList list = snap.waitingByChunk.get(chunkLong);
                    if (list == null) {
                        list = new IntArrayList(4);
                        snap.waitingByChunk.put(chunkLong, list);
                    }
                    list.add(idx);
                }

                if (newTreeCount > prevTreeCount) {
                    this.needsFrustumUpdate.set(true);
                }
                XenoNativeOcclusion.recordPartialUpdateNs(System.nanoTime() - partialStartNs);
            }
        }
    }

    @Inject(method = "addSectionsInFrustum", at = @At("HEAD"), cancellable = true)
    private void xeno$addSectionsInFrustumNative(
            Frustum frustum,
            List<SectionRenderDispatcher.RenderSection> visibleSections,
            List<SectionRenderDispatcher.RenderSection> nearbyVisibleSections,
            CallbackInfo ci
    ) {
        if (!this.xeno$isNativeActive()) {
            return;
        }
        this.xeno$ensureInit();
        XenoOcclusionSnapshot snap = this.xeno$activeSnapshot.get();
        if (snap == null) {
            return;
        }
        ci.cancel();
        long frustumStartNs = System.nanoTime();

        this.xeno$reusableOffsetFrustum.set(frustum);
        this.xeno$reusableOffsetFrustum.offsetToFullyIncludeCameraCube(8);
        XenoBranchlessFrustum bf = ((XenoFrustumProvider) this.xeno$reusableOffsetFrustum).xeno$getBranchlessFrustum();
        bf.writeChunkPlanes(snap.planesAddr);

        double camX = bf.getCamX();
        double camY = bf.getCamY();
        double camZ = bf.getCamZ();
        int nearbyCX = (SectionPos.posToSectionCoord(camX) << 4) + 8;
        int nearbyCY = (SectionPos.posToSectionCoord(camY) << 4) + 8;
        int nearbyCZ = (SectionPos.posToSectionCoord(camZ) << 4) + 8;

        XenoNativeOcclusion.frustumCullSections(snap, camX, camY, camZ, nearbyCX, nearbyCY, nearbyCZ, 32);

        int visCount = snap.getVisibleCount();
        int nearCount = snap.getNearbyCount();
        SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;

        if (visibleSections instanceof ObjectArrayList<?> list) {
            list.ensureCapacity(visibleSections.size() + visCount);
        }
        for (int i = 0; i < visCount; i++) {
            int idx = MemoryAccess.getInt(snap.visibleIndicesAddr + (long) i * 4L);
            visibleSections.add(byIdx[idx]);
        }

        if (nearbyVisibleSections instanceof ObjectArrayList<?> list) {
            list.ensureCapacity(nearbyVisibleSections.size() + nearCount);
        }
        for (int i = 0; i < nearCount; i++) {
            int idx = MemoryAccess.getInt(snap.nearbyIndicesAddr + (long) i * 4L);
            nearbyVisibleSections.add(byIdx[idx]);
        }
        XenoNativeOcclusion.recordFrustumCullNs(System.nanoTime() - frustumStartNs);
    }
}

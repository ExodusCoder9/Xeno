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

package com.xeno.client.common.render.culling;

import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.memory.XenoOffHeapLongList;
import com.xeno.client.common.memory.XenoOffHeapLongSet;
import com.xeno.client.common.render.texture.XenoCompiledSectionMeshExtension;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.xeno.client.common.render.culling.XenoAngleLut.*;

public final class XenoOcclusionCuller {
    private static final int DIR_DOWN = 0;
    private static final int DIR_UP = 1;
    private static final int DIR_NORTH = 2;
    private static final int DIR_SOUTH = 3;
    private static final int DIR_WEST = 4;
    private static final int DIR_EAST = 5;

    private static final int[] DIR_DX = {0, 0, 0, 0, -1, 1};
    private static final int[] DIR_DY = {-1, 1, 0, 0, 0, 0};
    private static final int[] DIR_DZ = {0, 0, -1, 1, 0, 0};

    private static final long[] SINGLE_FULL_MASK = {XenoDirectionalVisGraph.FULL_VISIBILITY_MASK};
    private static final long SYNC_WAIT_BUDGET_NS = 4_000_000L;

    private static volatile double avgFullBfsMs = 0.0;
    private static volatile double avgFrustumMs = 0.0;
    private static volatile @Nullable XenoOcclusionCuller activeInstance;

    private final AtomicReference<@Nullable XenoOcclusionSnapshot> activeSnapshot = new AtomicReference<>();
    private volatile @Nullable XenoOcclusionSnapshot renderReadingSnapshot;
    private final Object publishSignal = new Object();
    private final XenoOcclusionSnapshot snapshotA = new XenoOcclusionSnapshot();
    private final XenoOcclusionSnapshot snapshotB = new XenoOcclusionSnapshot();
    private final XenoOcclusionSnapshot snapshotC = new XenoOcclusionSnapshot();
    private final XenoOcclusionSnapshot workerScratch = new XenoOcclusionSnapshot();

    private final XenoOffHeapLongSet workerLoadedChunks = new XenoOffHeapLongSet(256);
    private final XenoOffHeapLongSet workerEmptySections = new XenoOffHeapLongSet(1024);
    private final XenoOffHeapLongList workerNonEmptySeeds = new XenoOffHeapLongList(128);
    private int bfsToken = 1;

    private final Object workerLock = new Object();
    private final AtomicInteger fullGeneration = new AtomicInteger(0);
    private volatile int completedFullGeneration = 0;
    private volatile boolean updateInFlight = false;
    private volatile @Nullable FullUpdateRequest pendingFullRequest;
    private volatile @Nullable PartialUpdateRequest pendingPartialRequest;

    private final ConcurrentLinkedQueue<SectionRenderDispatcher.RenderSection> pendingPropagations = new ConcurrentLinkedQueue<>();
    private final ObjectArrayList<SectionRenderDispatcher.RenderSection> workerDrainList = new ObjectArrayList<>(64);
    private final LongOpenHashSet pendingLoadedExpected = new LongOpenHashSet();
    private final XenoOffHeapLongList deltaAddedLoaded = new XenoOffHeapLongList(64);
    private final XenoOffHeapLongList deltaRemovedLoaded = new XenoOffHeapLongList(64);
    private final XenoOffHeapLongList deltaAddedEmpty = new XenoOffHeapLongList(128);
    private final XenoOffHeapLongList deltaRemovedEmpty = new XenoOffHeapLongList(128);
    private volatile boolean resetWorkerSets = false;

    private final float[] frustumPlanes = new float[30];
    private byte[] columnStates = new byte[0];
    private float[] columnBases = new float[0];
    private final AtomicBoolean needsFrustumUpdate;

    private record FullUpdateRequest(
            int generation,
            ViewArea viewArea,
            double camX,
            double camY,
            double camZ,
            boolean smartCull,
            int storageCX,
            int storageCZ,
            int viewDistance,
            int minSectionY,
            int maxSectionY,
            int gridY,
            int totalSections
    ) {
    }

    private record PartialUpdateRequest(
            int generation,
            double camX,
            double camY,
            double camZ,
            boolean smartCull
    ) {
    }

    public XenoOcclusionCuller(AtomicBoolean needsFrustumUpdate) {
        this.needsFrustumUpdate = needsFrustumUpdate;
        Thread worker = new Thread(this::workerLoop, "Xeno Occlusion BFS");
        worker.setDaemon(true);
        worker.start();
    }

    public static double getAverageFullBfsMs() {
        return avgFullBfsMs;
    }

    public static double getAverageFrustumMs() {
        return avgFrustumMs;
    }

    public static @Nullable XenoOcclusionSnapshot getActiveSnapshot() {
        XenoOcclusionCuller active = activeInstance;
        return active != null ? active.activeSnapshot.get() : null;
    }

    private static void recordFullUpdateNs(long elapsedNs) {
        double ms = elapsedNs * 1.0e-6;
        double prev = avgFullBfsMs;
        avgFullBfsMs = prev == 0.0 ? ms : (prev * 0.85 + ms * 0.15);
    }

    private static void recordFrustumCullNs(long elapsedNs) {
        double ms = elapsedNs * 1.0e-6;
        double prev = avgFrustumMs;
        avgFrustumMs = prev == 0.0 ? ms : (prev * 0.85 + ms * 0.15);
    }

    public void reset(@Nullable ViewArea viewArea) {
        int gen = this.fullGeneration.incrementAndGet();
        synchronized (this.workerLock) {
            this.pendingFullRequest = null;
            this.pendingPartialRequest = null;
            this.updateInFlight = false;
            this.completedFullGeneration = gen;
            this.activeSnapshot.set(null);
            this.pendingPropagations.clear();
            synchronized (this.pendingLoadedExpected) {
                this.pendingLoadedExpected.clear();
            }
            synchronized (this.deltaAddedLoaded) {
                this.deltaAddedLoaded.clear();
                this.deltaRemovedLoaded.clear();
                if (viewArea != null) {
                    ClientLevel level = Minecraft.getInstance().level;
                    if (level != null) {
                        SectionPos center = viewArea.getCameraSectionPos();
                        int cx = center.x();
                        int cz = center.z();
                        int vd = viewArea.getViewDistance();
                        for (int dx = -vd; dx <= vd; dx++) {
                            for (int dz = -vd; dz <= vd; dz++) {
                                int x = cx + dx;
                                int z = cz + dz;
                                if (level.getChunk(x, z, ChunkStatus.FULL, false) != null) {
                                    this.deltaAddedLoaded.add(ChunkPos.pack(x, z));
                                }
                            }
                        }
                    }
                }
            }
            synchronized (this.deltaAddedEmpty) {
                this.deltaAddedEmpty.clear();
                this.deltaRemovedEmpty.clear();
            }
            this.resetWorkerSets = true;
            if (viewArea != null) {
                initSnapshotForViewArea(this.snapshotA, viewArea);
                initSnapshotForViewArea(this.snapshotB, viewArea);
                initSnapshotForViewArea(this.snapshotC, viewArea);
                initSnapshotForViewArea(this.workerScratch, viewArea);
                activeInstance = this;
            } else if (activeInstance == this) {
                activeInstance = null;
            }
        }
        synchronized (this.publishSignal) {
            this.publishSignal.notifyAll();
        }
    }

    public void queuePropagation(SectionRenderDispatcher.RenderSection section) {
        this.pendingPropagations.add(section);
    }

    public void recordChunkDeltas(LongOpenHashSet added, LongOpenHashSet removed) {
        if (added.isEmpty() && removed.isEmpty()) {
            return;
        }
        synchronized (this.deltaAddedLoaded) {
            this.deltaAddedLoaded.addAll(added);
            this.deltaRemovedLoaded.addAll(removed);
        }
    }

    public void recordEmptyDeltas(LongOpenHashSet added, LongOpenHashSet removed) {
        if (added.isEmpty() && removed.isEmpty()) {
            return;
        }
        synchronized (this.deltaAddedEmpty) {
            this.deltaAddedEmpty.addAll(added);
            this.deltaRemovedEmpty.addAll(removed);
        }
    }

    public LongSet getExpectedChunks() {
        XenoOcclusionSnapshot snap = this.activeSnapshot.get();
        return snap != null ? snap.publishedWaitingChunks : LongSets.EMPTY_SET;
    }

    public void awaitPendingUpdates() {
        if (!this.updateInFlight && this.completedFullGeneration >= this.fullGeneration.get()) {
            return;
        }
        long deadline = System.nanoTime() + SYNC_WAIT_BUDGET_NS;
        synchronized (this.publishSignal) {
            while (this.updateInFlight || this.completedFullGeneration < this.fullGeneration.get()) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0L) {
                    break;
                }
                long waitMs = Math.max(1L, remaining / 1_000_000L);
                try {
                    this.publishSignal.wait(waitMs);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    public void scheduleFullUpdate(
            ViewArea va,
            Vec3 camPos,
            boolean smartCull
    ) {
        int gen = this.fullGeneration.incrementAndGet();
        SectionPos center = va.getCameraSectionPos();

        FullUpdateRequest req = new FullUpdateRequest(
                gen,
                va,
                camPos.x,
                camPos.y,
                camPos.z,
                smartCull,
                center.x(),
                center.z(),
                va.getViewDistance(),
                va.minSectionY(),
                va.maxSectionY(),
                va.sectionCount(),
                va.size()
        );

        synchronized (this.workerLock) {
            this.pendingPartialRequest = null;
            this.pendingFullRequest = req;
            this.updateInFlight = true;
            this.workerLock.notifyAll();
        }
    }

    public void schedulePartialUpdate(
            Vec3 camPos,
            boolean smartCull,
            LongSet loadedExpectedChunks
    ) {
        if (!loadedExpectedChunks.isEmpty()) {
            synchronized (this.pendingLoadedExpected) {
                this.pendingLoadedExpected.addAll(loadedExpectedChunks);
            }
        }
        boolean hasChunkDeltas;
        synchronized (this.deltaAddedLoaded) {
            hasChunkDeltas = !this.deltaAddedLoaded.isEmpty() || !this.deltaRemovedLoaded.isEmpty();
        }
        boolean hasEmptyDeltas;
        synchronized (this.deltaAddedEmpty) {
            hasEmptyDeltas = !this.deltaAddedEmpty.isEmpty() || !this.deltaRemovedEmpty.isEmpty();
        }
        boolean hasExpected;
        synchronized (this.pendingLoadedExpected) {
            hasExpected = !this.pendingLoadedExpected.isEmpty();
        }

        if (!hasChunkDeltas && !hasEmptyDeltas && !hasExpected && this.pendingPropagations.isEmpty()) {
            return;
        }

        PartialUpdateRequest req = new PartialUpdateRequest(
                this.fullGeneration.get(),
                camPos.x,
                camPos.y,
                camPos.z,
                smartCull
        );

        synchronized (this.workerLock) {
            if (this.pendingFullRequest == null) {
                this.pendingPartialRequest = req;
                this.updateInFlight = true;
                this.workerLock.notifyAll();
            }
        }
    }

    private void drainPropagations() {
        this.workerDrainList.clear();
        SectionRenderDispatcher.RenderSection sec;
        while ((sec = this.pendingPropagations.poll()) != null) {
            this.workerDrainList.add(sec);
        }
    }

    private @Nullable XenoOcclusionSnapshot awaitInitialSnapshot() {
        XenoOcclusionSnapshot snap = this.activeSnapshot.get();
        if (snap != null) {
            return snap;
        }
        synchronized (this.publishSignal) {
            snap = this.activeSnapshot.get();
            if (snap == null) {
                try {
                    this.publishSignal.wait(50L);
                } catch (InterruptedException ignored) {
                }
                snap = this.activeSnapshot.get();
            }
        }
        return snap;
    }

    private XenoOcclusionSnapshot acquireWritableSnapshot(@Nullable XenoOcclusionSnapshot active) {
        XenoOcclusionSnapshot reading = this.renderReadingSnapshot;
        if (this.snapshotA != active && this.snapshotA != reading) {
            return this.snapshotA;
        }
        if (this.snapshotB != active && this.snapshotB != reading) {
            return this.snapshotB;
        }
        return this.snapshotC;
    }

    private void ensureColumnCache(int colCount) {
        if (this.columnStates.length < colCount) {
            this.columnStates = new byte[colCount];
            this.columnBases = new float[colCount * 6];
        } else {
            Arrays.fill(this.columnStates, 0, colCount, (byte) 0);
        }
    }

    public void frustumCullSections(
            XenoBranchlessFrustum frustum,
            List<SectionRenderDispatcher.RenderSection> visibleSections,
            List<SectionRenderDispatcher.RenderSection> nearbyVisibleSections
    ) {
        activeInstance = this;

        XenoOcclusionSnapshot snap = awaitInitialSnapshot();
        if (snap == null) {
            return;
        }
        this.renderReadingSnapshot = snap;
        try {
        long startNs = System.nanoTime();

        float[] planes = this.frustumPlanes;
        frustum.writeChunkPlanes(planes);

        final float p0nx = planes[0],  p0ny = planes[1],  p0nz = planes[2],  p0cd = planes[3],  p0ay = planes[4];
        final float p1nx = planes[5],  p1ny = planes[6],  p1nz = planes[7],  p1cd = planes[8],  p1ay = planes[9];
        final float p2nx = planes[10], p2ny = planes[11], p2nz = planes[12], p2cd = planes[13], p2ay = planes[14];
        final float p3nx = planes[15], p3ny = planes[16], p3nz = planes[17], p3cd = planes[18], p3ay = planes[19];
        final float p4nx = planes[20], p4ny = planes[21], p4nz = planes[22], p4cd = planes[23], p4ay = planes[24];
        final float p5nx = planes[25], p5ny = planes[26], p5nz = planes[27], p5cd = planes[28], p5ay = planes[29];

        final double camX = frustum.getCamX();
        final double camY = frustum.getCamY();
        final double camZ = frustum.getCamZ();
        final int camSX = SectionPos.posToSectionCoord(camX);
        final int camSY = SectionPos.posToSectionCoord(camY);
        final int camSZ = SectionPos.posToSectionCoord(camZ);
        final int nearbyCX = (camSX << 4) + 8;
        final int nearbyCY = (camSY << 4) + 8;
        final int nearbyCZ = (camSZ << 4) + 8;
        final int nearbyMargin = 32;

        final boolean useRegular = camSX == snap.bfsCamSX
                && camSY == snap.bfsCamSY
                && camSZ == snap.bfsCamSZ;

        final int treeCount = useRegular ? snap.regularTreeCount : snap.wideTreeCount;
        final int[] treeIndices = useRegular ? snap.regularTreeIndices : snap.wideTreeIndices;
        final int[] secCoords = snap.secCoords;
        final long[] secNodes = snap.secNodes;
        final byte[] secFlags = snap.secFlags;
        final SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;

        final int gridXZ = snap.gridXZ;
        final int gridY = snap.gridY;
        final int colCount = gridXZ * gridXZ;
        this.ensureColumnCache(colCount);
        final byte[] colStates = this.columnStates;
        final float[] colBases = this.columnBases;

        final float ryCol = (float) ((snap.minSectionY + snap.maxSectionY + 1) * 8.0 - camY);
        final float extraY = (gridY - 1) * 8.0f + 0.05f;
        final float negExtraY = -extraY;

        final boolean useFogCull = XenoConfig.isFogOcclusion()
                && XenoFogState.isFogEnabled()
                && Float.isFinite(XenoFogState.getActiveFogEnd())
                && XenoFogState.getActiveFogEnd() < (snap.viewDistance + 1) * 16.0F;
        final double fogLimit = useFogCull ? Math.max(0.0, XenoFogState.getActiveFogEnd()) + 16.0 : 0.0;
        final double fogLimitSq = fogLimit * fogLimit;
        final boolean fogSpherical = useFogCull && XenoFogState.isActiveFogSpherical();

        if (visibleSections instanceof ObjectArrayList<?> list) {
            list.ensureCapacity(visibleSections.size() + treeCount);
        }

        for (int i = 0; i < treeCount; i++) {
            int idx = treeIndices[i];
            SectionRenderDispatcher.RenderSection sec = byIdx[idx];
            if (sec == null) {
                continue;
            }

            long liveNode = sec.getSectionNode();
            if (liveNode != secNodes[idx]) {
                int bx = SectionPos.sectionToBlockCoord(SectionPos.x(liveNode));
                int by = SectionPos.sectionToBlockCoord(SectionPos.y(liveNode));
                int bz = SectionPos.sectionToBlockCoord(SectionPos.z(liveNode));
                float rx = (float) ((bx + 8.0) - camX);
                float ry = (float) ((by + 8.0) - camY);
                float rz = (float) ((bz + 8.0) - camZ);
                float v0 = Math.fma(p0nx, rx, Math.fma(p0ny, ry, Math.fma(p0nz, rz, p0cd)));
                float v1 = Math.fma(p1nx, rx, Math.fma(p1ny, ry, Math.fma(p1nz, rz, p1cd)));
                float v2 = Math.fma(p2nx, rx, Math.fma(p2ny, ry, Math.fma(p2nz, rz, p2cd)));
                float v3 = Math.fma(p3nx, rx, Math.fma(p3ny, ry, Math.fma(p3nz, rz, p3cd)));
                float v4 = Math.fma(p4nx, rx, Math.fma(p4ny, ry, Math.fma(p4nz, rz, p4cd)));
                float v5 = Math.fma(p5nx, rx, Math.fma(p5ny, ry, Math.fma(p5nz, rz, p5cd)));
                int signBits = Float.floatToRawIntBits(v0)
                        | Float.floatToRawIntBits(v1)
                        | Float.floatToRawIntBits(v2)
                        | Float.floatToRawIntBits(v3)
                        | Float.floatToRawIntBits(v4)
                        | Float.floatToRawIntBits(v5);
                if (signBits >= 0) {
                    boolean fogVisible = true;
                    if (useFogCull) {
                        double fdx = nearestToZero(bx - camX, bx + 16.0 - camX);
                        double fdz = nearestToZero(bz - camZ, bz + 16.0 - camZ);
                        double fDistSq = fdx * fdx + fdz * fdz;
                        if (fogSpherical) {
                            double fdy = nearestToZero(by - camY, by + 16.0 - camY);
                            fDistSq += fdy * fdy;
                        }
                        if (fDistSq > fogLimitSq) {
                            fogVisible = false;
                        }
                    }
                    if (fogVisible) {
                        visibleSections.add(sec);
                        if (nearbyCX > (bx - nearbyMargin) && nearbyCX < (bx + 16 + nearbyMargin)
                                && nearbyCY > (by - nearbyMargin) && nearbyCY < (by + 16 + nearbyMargin)
                                && nearbyCZ > (bz - nearbyMargin) && nearbyCZ < (bz + 16 + nearbyMargin)) {
                            nearbyVisibleSections.add(sec);
                        }
                    }
                }
                continue;
            }
            if ((secFlags[idx] & 2) != 0) {
                continue;
            }

            int cBase = idx * 3;
            int sx = secCoords[cBase];
            int sy = secCoords[cBase + 1];
            int sz = secCoords[cBase + 2];
            int bx = sx << 4;
            int by = sy << 4;
            int bz = sz << 4;

            int mx = floorMod(sx, gridXZ);
            int mz = floorMod(sz, gridXZ);
            int colIdx = mz * gridXZ + mx;
            byte colState = colStates[colIdx];
            boolean inFrustum;

            if (colState == 1) {
                continue;
            } else if (colState == 2) {
                inFrustum = true;
            } else if (colState == 3) {
                int colBase6 = colIdx * 6;
                float ry = (float) ((by + 8.0) - camY);
                float v0 = Math.fma(p0ny, ry, colBases[colBase6]);
                float v1 = Math.fma(p1ny, ry, colBases[colBase6 + 1]);
                float v2 = Math.fma(p2ny, ry, colBases[colBase6 + 2]);
                float v3 = Math.fma(p3ny, ry, colBases[colBase6 + 3]);
                float v4 = Math.fma(p4ny, ry, colBases[colBase6 + 4]);
                float v5 = Math.fma(p5ny, ry, colBases[colBase6 + 5]);
                inFrustum = (Float.floatToRawIntBits(v0)
                        | Float.floatToRawIntBits(v1)
                        | Float.floatToRawIntBits(v2)
                        | Float.floatToRawIntBits(v3)
                        | Float.floatToRawIntBits(v4)
                        | Float.floatToRawIntBits(v5)) >= 0;
            } else {
                float rx = (float) ((bx + 8.0) - camX);
                float rz = (float) ((bz + 8.0) - camZ);
                float b0 = Math.fma(p0nx, rx, Math.fma(p0nz, rz, p0cd));
                float b1 = Math.fma(p1nx, rx, Math.fma(p1nz, rz, p1cd));
                float b2 = Math.fma(p2nx, rx, Math.fma(p2nz, rz, p2cd));
                float b3 = Math.fma(p3nx, rx, Math.fma(p3nz, rz, p3cd));
                float b4 = Math.fma(p4nx, rx, Math.fma(p4nz, rz, p4cd));
                float b5 = Math.fma(p5nx, rx, Math.fma(p5nz, rz, p5cd));

                float d0 = Math.fma(p0ny, ryCol, b0);
                float d1 = Math.fma(p1ny, ryCol, b1);
                float d2 = Math.fma(p2ny, ryCol, b2);
                float d3 = Math.fma(p3ny, ryCol, b3);
                float d4 = Math.fma(p4ny, ryCol, b4);
                float d5 = Math.fma(p5ny, ryCol, b5);

                int outsideBits = Float.floatToRawIntBits(Math.fma(extraY, p0ay, d0))
                        | Float.floatToRawIntBits(Math.fma(extraY, p1ay, d1))
                        | Float.floatToRawIntBits(Math.fma(extraY, p2ay, d2))
                        | Float.floatToRawIntBits(Math.fma(extraY, p3ay, d3))
                        | Float.floatToRawIntBits(Math.fma(extraY, p4ay, d4))
                        | Float.floatToRawIntBits(Math.fma(extraY, p5ay, d5));
                if (outsideBits < 0) {
                    colStates[colIdx] = 1;
                    continue;
                }

                int insideBits = Float.floatToRawIntBits(Math.fma(negExtraY, p0ay, d0))
                        | Float.floatToRawIntBits(Math.fma(negExtraY, p1ay, d1))
                        | Float.floatToRawIntBits(Math.fma(negExtraY, p2ay, d2))
                        | Float.floatToRawIntBits(Math.fma(negExtraY, p3ay, d3))
                        | Float.floatToRawIntBits(Math.fma(negExtraY, p4ay, d4))
                        | Float.floatToRawIntBits(Math.fma(negExtraY, p5ay, d5));
                if (insideBits >= 0) {
                    colStates[colIdx] = 2;
                    inFrustum = true;
                } else {
                    colStates[colIdx] = 3;
                    int colBase6 = colIdx * 6;
                    colBases[colBase6] = b0;
                    colBases[colBase6 + 1] = b1;
                    colBases[colBase6 + 2] = b2;
                    colBases[colBase6 + 3] = b3;
                    colBases[colBase6 + 4] = b4;
                    colBases[colBase6 + 5] = b5;

                    float ry = (float) ((by + 8.0) - camY);
                    float v0 = Math.fma(p0ny, ry, b0);
                    float v1 = Math.fma(p1ny, ry, b1);
                    float v2 = Math.fma(p2ny, ry, b2);
                    float v3 = Math.fma(p3ny, ry, b3);
                    float v4 = Math.fma(p4ny, ry, b4);
                    float v5 = Math.fma(p5ny, ry, b5);
                    inFrustum = (Float.floatToRawIntBits(v0)
                            | Float.floatToRawIntBits(v1)
                            | Float.floatToRawIntBits(v2)
                            | Float.floatToRawIntBits(v3)
                            | Float.floatToRawIntBits(v4)
                            | Float.floatToRawIntBits(v5)) >= 0;
                }
            }

            if (inFrustum && useFogCull) {
                double fdx = nearestToZero(bx - camX, bx + 16.0 - camX);
                double fdz = nearestToZero(bz - camZ, bz + 16.0 - camZ);
                double fDistSq = fdx * fdx + fdz * fdz;
                if (fogSpherical) {
                    double fdy = nearestToZero(by - camY, by + 16.0 - camY);
                    fDistSq += fdy * fdy;
                }
                if (fDistSq > fogLimitSq) {
                    inFrustum = false;
                }
            }

            if (inFrustum) {
                visibleSections.add(sec);
                if (nearbyCX > (bx - nearbyMargin) && nearbyCX < (bx + 16 + nearbyMargin)
                        && nearbyCY > (by - nearbyMargin) && nearbyCY < (by + 16 + nearbyMargin)
                        && nearbyCZ > (bz - nearbyMargin) && nearbyCZ < (bz + 16 + nearbyMargin)) {
                    nearbyVisibleSections.add(sec);
                }
            }
        }

        final int extraCount = snap.nearbyExtraCount;
        final int[] extraIndices = snap.nearbyExtraIndices;
        for (int i = 0; i < extraCount; i++) {
            int idx = extraIndices[i];
            SectionRenderDispatcher.RenderSection sec = byIdx[idx];
            if (sec == null) {
                continue;
            }
            long liveNode = sec.getSectionNode();
            double bx, by, bz;
            if (liveNode != secNodes[idx]) {
                bx = SectionPos.sectionToBlockCoord(SectionPos.x(liveNode)) + 8.0 - camX;
                by = SectionPos.sectionToBlockCoord(SectionPos.y(liveNode)) + 8.0 - camY;
                bz = SectionPos.sectionToBlockCoord(SectionPos.z(liveNode)) + 8.0 - camZ;
            } else {
                if ((secFlags[idx] & 2) != 0) {
                    continue;
                }
                int cBase = idx * 3;
                bx = (secCoords[cBase] << 4) + 8.0 - camX;
                by = (secCoords[cBase + 1] << 4) + 8.0 - camY;
                bz = (secCoords[cBase + 2] << 4) + 8.0 - camZ;
            }
            if (frustum.cubeInFrustumRel((float) bx, (float) by, (float) bz, 10.125F) != XenoBranchlessFrustum.OUTSIDE) {
                visibleSections.add(sec);
                nearbyVisibleSections.add(sec);
            }
        }

        recordFrustumCullNs(System.nanoTime() - startNs);
        } finally {
            this.renderReadingSnapshot = null;
        }
    }

    private void workerLoop() {
        while (true) {
            FullUpdateRequest fullReq = null;
            PartialUpdateRequest partialReq = null;
            synchronized (this.workerLock) {
                while (this.pendingFullRequest == null && this.pendingPartialRequest == null) {
                    this.updateInFlight = false;
                    synchronized (this.publishSignal) {
                        this.publishSignal.notifyAll();
                    }
                    try {
                        this.workerLock.wait();
                    } catch (InterruptedException ignored) {
                    }
                }
                if (this.pendingFullRequest != null) {
                    fullReq = this.pendingFullRequest;
                    this.pendingFullRequest = null;
                    this.pendingPartialRequest = null;
                } else {
                    partialReq = this.pendingPartialRequest;
                    this.pendingPartialRequest = null;
                }
            }

            try {
                if (fullReq != null) {
                    executeFullUpdate(fullReq);
                } else if (partialReq != null) {
                    executePartialUpdate(partialReq);
                }
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }

    private void drainWorkerDeltas() {
        if (this.resetWorkerSets) {
            this.workerLoadedChunks.clear();
            this.workerEmptySections.clear();
            this.workerNonEmptySeeds.clear();
            this.resetWorkerSets = false;
        }
        synchronized (this.deltaAddedLoaded) {
            for (int i = 0; i < this.deltaAddedLoaded.size(); i++) {
                this.workerLoadedChunks.add(this.deltaAddedLoaded.getLong(i));
            }
            for (int i = 0; i < this.deltaRemovedLoaded.size(); i++) {
                this.workerLoadedChunks.remove(this.deltaRemovedLoaded.getLong(i));
            }
            this.deltaAddedLoaded.clear();
            this.deltaRemovedLoaded.clear();
        }
        synchronized (this.deltaAddedEmpty) {
            for (int i = 0; i < this.deltaAddedEmpty.size(); i++) {
                this.workerEmptySections.add(this.deltaAddedEmpty.getLong(i));
            }
            for (int i = 0; i < this.deltaRemovedEmpty.size(); i++) {
                long secNode = this.deltaRemovedEmpty.getLong(i);
                if (this.workerEmptySections.remove(secNode)) {
                    this.workerNonEmptySeeds.add(secNode);
                }
            }
            this.deltaAddedEmpty.clear();
            this.deltaRemovedEmpty.clear();
        }
    }

    private void executeFullUpdate(FullUpdateRequest req) {
        if (req.generation != this.fullGeneration.get()) {
            return;
        }
        drainWorkerDeltas();
        this.workerNonEmptySeeds.clear();

        XenoOcclusionSnapshot active = this.activeSnapshot.get();
        XenoOcclusionSnapshot target = this.acquireWritableSnapshot(active);

        if (target.totalSections != req.totalSections || target.sectionsByIndex.length < req.totalSections) {
            initSnapshotForViewArea(target, req.viewArea);
        } else {
            target.storageCenterX = req.storageCX;
            target.storageCenterZ = req.storageCZ;
            target.viewDistance = req.viewDistance;
            target.radius = req.viewDistance;
            target.minSectionY = req.minSectionY;
            target.maxSectionY = req.maxSectionY;
            target.gridY = req.gridY;
            target.gridXZ = req.viewDistance * 2 + 1;
        }

        int token = ++this.bfsToken;
        if (token == 0) {
            target.resetTokens();
            token = ++this.bfsToken;
        }

        target.clearVisibleBits();
        target.wideTreeCount = 0;
        target.regularTreeCount = 0;
        target.waitingCount = 0;
        target.emptyCount = 0;
        target.nearbyExtraCount = 0;
        target.waitingByChunk.clear();

        BlockPos camBlockPos = BlockPos.containing(req.camX, req.camY, req.camZ);
        int camSX = SectionPos.blockToSectionCoord(camBlockPos.getX());
        int camSY = SectionPos.blockToSectionCoord(camBlockPos.getY());
        int camSZ = SectionPos.blockToSectionCoord(camBlockPos.getZ());
        target.bfsCamSX = camSX;
        target.bfsCamSY = camSY;
        target.bfsCamSZ = camSZ;

        int seedCount = 0;
        RotatingSectionStorage<SectionRenderDispatcher.RenderSection> storage =
                ((XenoViewAreaExtension) req.viewArea).xeno$getSections();
        SectionRenderDispatcher.RenderSection camSec = storage.getValue(camSX, camSY, camSZ);
        boolean camInBounds = camSec != null;

        if (camInBounds) {
            target.seedIndices[0] = camSec.index;
            target.seedSrcDirs[0] = 0;
            seedCount = 1;
        } else {
            boolean belowMin = camSY < target.minSectionY;
            int clampY = belowMin ? target.minSectionY : target.maxSectionY;
            int vd = target.viewDistance;
            byte entryDirBit = (byte) (belowMin ? (1 << DIR_UP) : (1 << DIR_DOWN));
            for (int dx = -vd; dx <= vd; dx++) {
                for (int dz = -vd; dz <= vd; dz++) {
                    int sx = camSX + dx;
                    int sz = camSZ + dz;
                    SectionRenderDispatcher.RenderSection sec = storage.getValue(sx, clampY, sz);
                    if (sec != null && isInViewDistance(camSX, camSZ, vd, sx, sz)) {
                        target.seedIndices[seedCount] = sec.index;
                        target.seedSrcDirs[seedCount] = entryDirBit;
                        seedCount++;
                    }
                }
            }
        }

        long bfsStartNs = System.nanoTime();
        boolean completed = runBfs(
                target,
                camSX, camSY, camSZ,
                req.camX, req.camY, req.camZ,
                req.smartCull,
                true,
                camInBounds,
                seedCount,
                req.generation,
                token
        );
        if (!completed || req.generation != this.fullGeneration.get()) {
            return;
        }
        recordFullUpdateNs(System.nanoTime() - bfsStartNs);

        markEmptySections(target);
        rebuildWaitingByChunk(target);

        this.workerScratch.copyFrom(target);
        this.activeSnapshot.set(target);
        this.completedFullGeneration = req.generation;
        this.needsFrustumUpdate.set(true);
        synchronized (this.publishSignal) {
            this.publishSignal.notifyAll();
        }
    }

    private void executePartialUpdate(PartialUpdateRequest req) {
        if (req.generation != this.fullGeneration.get()) {
            return;
        }
        XenoOcclusionSnapshot active = this.activeSnapshot.get();
        if (active == null) {
            return;
        }
        drainWorkerDeltas();

        XenoOcclusionSnapshot work = this.workerScratch;
        if (work.totalSections != active.totalSections) {
            work.copyFrom(active);
        }

        int token = this.bfsToken;
        int seedCount = 0;
        int maxSeeds = work.totalSections;

        long[] loadedExpected = null;
        synchronized (this.pendingLoadedExpected) {
            if (!this.pendingLoadedExpected.isEmpty()) {
                loadedExpected = this.pendingLoadedExpected.toLongArray();
                this.pendingLoadedExpected.clear();
            }
        }

        if (loadedExpected != null && !work.waitingByChunk.isEmpty()) {
            for (long chunkLong : loadedExpected) {
                this.workerLoadedChunks.add(chunkLong);
                IntArrayList waiting = work.waitingByChunk.remove(chunkLong);
                if (waiting != null) {
                    for (int i = 0; i < waiting.size(); i++) {
                        int idx = waiting.getInt(i);
                        if (seedCount < maxSeeds) {
                            work.seedIndices[seedCount++] = idx;
                        }
                    }
                }
            }
        }

        if (!work.waitingByChunk.isEmpty() && !this.workerLoadedChunks.isEmpty()) {
            long[] remaining = work.waitingByChunk.keySet().toLongArray();
            for (long chunkLong : remaining) {
                if (this.workerLoadedChunks.contains(chunkLong)) {
                    IntArrayList waiting = work.waitingByChunk.remove(chunkLong);
                    if (waiting != null) {
                        for (int i = 0; i < waiting.size(); i++) {
                            int idx = waiting.getInt(i);
                            if (seedCount < maxSeeds) {
                                work.seedIndices[seedCount++] = idx;
                            }
                        }
                    }
                }
            }
        }

        if (!this.workerNonEmptySeeds.isEmpty()) {
            for (int i = 0; i < this.workerNonEmptySeeds.size(); i++) {
                long secNode = this.workerNonEmptySeeds.getLong(i);
                int sx = SectionPos.x(secNode);
                int sy = SectionPos.y(secNode);
                int sz = SectionPos.z(secNode);
                if (!isOutsideBounds(sx, sy, sz, work.storageCenterX, work.storageCenterZ, work.radius, work.minSectionY, work.maxSectionY)) {
                    int idx = getSectionIndex(sx, sy, sz, work.minSectionY, work.gridY, work.gridXZ);
                    if (work.visitToken[idx] == token && seedCount < maxSeeds) {
                        work.seedIndices[seedCount++] = idx;
                    }
                }
            }
            this.workerNonEmptySeeds.clear();
        }

        this.drainPropagations();
        ObjectArrayList<SectionRenderDispatcher.RenderSection> propagated = this.workerDrainList;
        for (int i = 0, len = propagated.size(); i < len; i++) {
            SectionRenderDispatcher.RenderSection polled = propagated.get(i);
            int idx = polled.index;
            if (idx >= 0 && idx < work.totalSections && work.sectionsByIndex[idx] == polled) {
                if (seedCount < maxSeeds) {
                    work.seedIndices[seedCount++] = idx;
                }
            }
        }

        if (seedCount > 0) {
            int prevWideCount = work.wideTreeCount;
            int prevRegCount = work.regularTreeCount;
            int prevExtraCount = work.nearbyExtraCount;
            int camSX = work.bfsCamSX;
            int camSY = work.bfsCamSY;
            int camSZ = work.bfsCamSZ;
            boolean camInBounds = !isOutsideBounds(
                    camSX, camSY, camSZ,
                    work.storageCenterX, work.storageCenterZ,
                    work.radius, work.minSectionY, work.maxSectionY
            );
            boolean completed = runBfs(
                    work,
                    camSX, camSY, camSZ,
                    req.camX, req.camY, req.camZ,
                    req.smartCull,
                    false,
                    camInBounds,
                    seedCount,
                    req.generation,
                    token
            );
            if (!completed || req.generation != this.fullGeneration.get()) {
                for (int i = 0, len = propagated.size(); i < len; i++) {
                    this.pendingPropagations.offer(propagated.get(i));
                }
                return;
            }

            markEmptySections(work);
            rebuildWaitingByChunk(work);

            XenoOcclusionSnapshot target = this.acquireWritableSnapshot(active);
            target.copyPublishedFrom(work);
            this.activeSnapshot.set(target);

            if (target.wideTreeCount != prevWideCount
                    || target.regularTreeCount != prevRegCount
                    || target.nearbyExtraCount != prevExtraCount) {
                this.needsFrustumUpdate.set(true);
            }
            synchronized (this.publishSignal) {
                this.publishSignal.notifyAll();
            }
        }
    }

    private boolean runBfs(
            XenoOcclusionSnapshot snap,
            int camSX,
            int camSY,
            int camSZ,
            double camX,
            double camY,
            double camZ,
            boolean smartCull,
            boolean isFullReset,
            boolean camInBounds,
            int seedCount,
            int generation,
            int token
    ) {
        int total = snap.totalSections;
        if (total <= 0 || seedCount <= 0) {
            if (isFullReset) {
                snap.wideTreeCount = 0;
                snap.regularTreeCount = 0;
                snap.clearVisibleBits();
            }
            snap.waitingCount = 0;
            snap.emptyCount = 0;
            return true;
        }

        SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;
        long[] secNodes = snap.secNodes;
        int[] visitToken = snap.visitToken;
        byte[] inQueue = snap.inQueue;
        byte[] inWideTree = snap.inWideTree;
        byte[] inRegularTree = snap.inRegularTree;
        byte[] wideSrcDirs = snap.wideSrcDirs;
        byte[] regularSrcDirs = snap.regularSrcDirs;
        long[] allowedAngles = snap.allowedAngles;
        int[] queue = snap.queue;
        int[] secCoords = snap.secCoords;
        byte[] secFlags = snap.secFlags;
        int[] wideTreeIndices = snap.wideTreeIndices;
        int[] regularTreeIndices = snap.regularTreeIndices;
        int[] waitingIndices = snap.waitingIndices;
        int[] emptyIndices = snap.emptyIndices;

        int qCap = queue.length;
        int qHead = 0;
        int qTail = 0;
        int qSize = 0;

        if (isFullReset) {
            for (int i = 0; i < seedCount; i++) {
                int idx = snap.seedIndices[i];
                if (idx < 0 || idx >= total) {
                    continue;
                }
                if (visitToken[idx] != token) {
                    visitToken[idx] = token;
                    inQueue[idx] = 1;
                    inWideTree[idx] = 0;
                    inRegularTree[idx] = 0;
                    wideSrcDirs[idx] = snap.seedSrcDirs[i];
                    regularSrcDirs[idx] = snap.seedSrcDirs[i];
                    allowedAngles[idx] = ANGLES_MAX_MASK;
                    queue[qTail] = idx;
                    qTail = (qTail + 1 == qCap) ? 0 : qTail + 1;
                    qSize++;
                } else {
                    wideSrcDirs[idx] |= snap.seedSrcDirs[i];
                    regularSrcDirs[idx] |= snap.seedSrcDirs[i];
                }
            }
        } else {
            for (int i = 0; i < seedCount; i++) {
                int idx = snap.seedIndices[i];
                if (idx < 0 || idx >= total) {
                    continue;
                }
                if (visitToken[idx] == token && inQueue[idx] == 0 && qSize < qCap) {
                    inQueue[idx] = 1;
                    queue[qTail] = idx;
                    qTail = (qTail + 1 == qCap) ? 0 : qTail + 1;
                    qSize++;
                }
            }
        }

        int wideTreeCount = isFullReset ? 0 : snap.wideTreeCount;
        int regularTreeCount = isFullReset ? 0 : snap.regularTreeCount;
        int waitingCount = 0;
        int emptyCount = 0;

        final int gridXZ = snap.gridXZ;
        final int gridY = snap.gridY;
        final int minSY = snap.minSectionY;
        final int maxSY = snap.maxSectionY;
        final int radius = snap.radius;
        final int viewDist = snap.viewDistance;
        final float searchDist = (viewDist + 1) * 16.0F;
        final double searchDistSq = (double) searchDist * (double) searchDist;
        final int storageCX = snap.storageCenterX;
        final int storageCZ = snap.storageCenterZ;
        final int rowStride = gridY * gridXZ;

        int pops = 0;
        while (qSize > 0) {
            if ((pops++ & 255) == 0 && generation != this.fullGeneration.get()) {
                return false;
            }
            int currIdx = queue[qHead];
            qHead = (qHead + 1 == qCap) ? 0 : qHead + 1;
            qSize--;
            inQueue[currIdx] = 0;

            SectionRenderDispatcher.RenderSection currSec = byIdx[currIdx];
            if (currSec == null) {
                continue;
            }
            long secNode = currSec.getSectionNode();
            int sx = SectionPos.x(secNode);
            int sy = SectionPos.y(secNode);
            int sz = SectionPos.z(secNode);
            secNodes[currIdx] = secNode;
            int cBase = currIdx * 3;
            secCoords[cBase] = sx;
            secCoords[cBase + 1] = sy;
            secCoords[cBase + 2] = sz;

            if (!this.workerLoadedChunks.contains(ChunkPos.fromSectionNode(secNode))) {
                secFlags[currIdx] = 0;
                waitingIndices[waitingCount++] = currIdx;
                continue;
            }

            boolean isOriginCell = camInBounds && sx == camSX && sy == camSY && sz == camSZ;
            boolean isEmpty = this.workerEmptySections.contains(secNode);
            if (isEmpty) {
                secFlags[currIdx] = 3;
                emptyIndices[emptyCount++] = currIdx;
            } else {
                secFlags[currIdx] = 1;
                snap.markWideVisible(currIdx);
                if (inWideTree[currIdx] == 0) {
                    inWideTree[currIdx] = 1;
                    wideTreeIndices[wideTreeCount++] = currIdx;
                }
                if ((regularSrcDirs[currIdx] != 0 || isOriginCell) && inRegularTree[currIdx] == 0) {
                    inRegularTree[currIdx] = 1;
                    regularTreeIndices[regularTreeCount++] = currIdx;
                }
            }

            int outwardWide = getOutwardDirectionsWide(camSX, camSY, camSZ, sx, sy, sz);
            int outwardReg = getOutwardDirections(camSX, camSY, camSZ, sx, sy, sz);

            int curWideSrc = wideSrcDirs[currIdx] & 0x3F;
            int curRegSrc = regularSrcDirs[currIdx] & 0x3F;
            boolean hasRegIncoming = curRegSrc != 0 || isOriginCell;

            long[] visMasks = getSectionVisMasks(currSec);
            long parentAngles = allowedAngles[currIdx];

            long wideVis = 0L;
            long regVis = 0L;

            if (smartCull) {
                wideVis = joinVisibilityData(visMasks, sx, sy, sz, camSX, camSY, camSZ, 2);
                if (hasRegIncoming) {
                    regVis = joinVisibilityData(visMasks, sx, sy, sz, camSX, camSY, camSZ, 1);
                }
            }

            int currMX = floorMod(sx, gridXZ);
            int currMZ = floorMod(sz, gridXZ);

            for (int outDir = 0; outDir < 6; outDir++) {
                int outBit = 1 << outDir;
                if ((outwardWide & outBit) == 0) {
                    continue;
                }

                boolean wideAllowed = true;
                boolean regAllowed = hasRegIncoming && (outwardReg & outBit) != 0;

                if (smartCull) {
                    if (curWideSrc != 0) {
                        int row = (int) ((wideVis >>> (outDir * 6)) & 0x3FL);
                        if ((row & curWideSrc) == 0) {
                            wideAllowed = false;
                        }
                    }
                    if (!wideAllowed) {
                        continue;
                    }
                    if (regAllowed && curRegSrc != 0) {
                        int row = (int) ((regVis >>> (outDir * 6)) & 0x3FL);
                        if ((row & curRegSrc) == 0) {
                            regAllowed = false;
                        }
                    }
                }

                int nx = sx + DIR_DX[outDir];
                int ny = sy + DIR_DY[outDir];
                int nz = sz + DIR_DZ[outDir];

                if (isOutsideBounds(nx, ny, nz, storageCX, storageCZ, radius, minSY, maxSY)) {
                    continue;
                }
                if (!isInViewDistance(camSX, camSZ, viewDist, nx, nz)) {
                    continue;
                }

                long nextAngles = parentAngles;
                if (smartCull && camInBounds && regAllowed) {
                    int adx = Math.abs(camSX - nx);
                    int ady = Math.abs(camSY - ny);
                    int adz = Math.abs(camSZ - nz);
                    if ((adx | ady | adz) < LUT_DIM) {
                        long baseAngles = (long) ANGLE_LUT[adx + (ady << LUT_SHIFT)]
                                | ((long) ANGLE_LUT[adz + (adx << LUT_SHIFT)] << (2 * ANGLE_BITS))
                                | ((long) ANGLE_LUT[ady + (adz << LUT_SHIFT)] << (4 * ANGLE_BITS));
                        nextAngles = parallelUnsignedMaxMin(parentAngles, baseAngles);
                        long borrows = parallelUnsignedLtMsbs((nextAngles & ANGLES_MAX_MASK) >>> ANGLE_BITS, nextAngles & ANGLES_MIN_MASK);
                        if (borrows != 0L) {
                            regAllowed = false;
                        }
                    }
                }

                int delta = switch (outDir) {
                    case DIR_DOWN -> -gridXZ;
                    case DIR_UP -> gridXZ;
                    case DIR_NORTH -> currMZ == 0 ? (gridXZ - 1) * rowStride : -rowStride;
                    case DIR_SOUTH -> (currMZ + 1 == gridXZ) ? -(gridXZ - 1) * rowStride : rowStride;
                    case DIR_WEST -> currMX == 0 ? (gridXZ - 1) : -1;
                    default -> (currMX + 1 == gridXZ) ? -(gridXZ - 1) : 1;
                };
                int nbrIdx = currIdx + delta;

                if (visitToken[nbrIdx] != token) {
                    double ox = (nx << 4) - camX;
                    double oz = (nz << 4) - camZ;
                    double cdx = nearestToZero(ox - 1.0, ox + 17.0);
                    double cdz = nearestToZero(oz - 1.0, oz + 17.0);
                    double xzSq = cdx * cdx + cdz * cdz;
                    if (xzSq >= searchDistSq) {
                        continue;
                    }
                    if (qSize >= qCap) {
                        continue;
                    }
                    visitToken[nbrIdx] = token;
                    inQueue[nbrIdx] = 1;
                    inWideTree[nbrIdx] = 0;
                    inRegularTree[nbrIdx] = 0;
                    wideSrcDirs[nbrIdx] = (byte) outBit;
                    regularSrcDirs[nbrIdx] = regAllowed ? (byte) outBit : 0;
                    allowedAngles[nbrIdx] = regAllowed ? nextAngles : ANGLES_MAX_MASK;
                    queue[qTail] = nbrIdx;
                    qTail = (qTail + 1 == qCap) ? 0 : qTail + 1;
                    qSize++;
                } else {
                    byte prevWide = wideSrcDirs[nbrIdx];
                    byte newWide = (byte) (prevWide | outBit);
                    boolean changed = newWide != prevWide;
                    wideSrcDirs[nbrIdx] = newWide;

                    if (regAllowed) {
                        byte prevReg = regularSrcDirs[nbrIdx];
                        byte newReg = (byte) (prevReg | outBit);
                        if (newReg != prevReg) {
                            regularSrcDirs[nbrIdx] = newReg;
                            changed = true;
                        }
                        if (smartCull && camInBounds) {
                            long prevAng = allowedAngles[nbrIdx];
                            long mergedAng = prevReg == 0 ? nextAngles : parallelUnsignedMinMax(nextAngles, prevAng);
                            if (mergedAng != prevAng) {
                                allowedAngles[nbrIdx] = mergedAng;
                                changed = true;
                            }
                        }
                    }

                    if (changed && inQueue[nbrIdx] == 0 && qSize < qCap) {
                        inQueue[nbrIdx] = 1;
                        queue[qTail] = nbrIdx;
                        qTail = (qTail + 1 == qCap) ? 0 : qTail + 1;
                        qSize++;
                    }
                }
            }
        }

        int extraCount = 0;
        int baseSY = Math.max(minSY, Math.min(maxSY, camSY));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (camInBounds && dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    int nx = camSX + dx;
                    int ny = baseSY + dy;
                    int nz = camSZ + dz;
                    if (isOutsideBounds(nx, ny, nz, storageCX, storageCZ, radius, minSY, maxSY)) {
                        continue;
                    }
                    int nIdx = getSectionIndex(nx, ny, nz, minSY, gridY, gridXZ);
                    if (visitToken[nIdx] != token || inRegularTree[nIdx] == 0) {
                        SectionRenderDispatcher.RenderSection nSec = byIdx[nIdx];
                        if (nSec == null) {
                            continue;
                        }
                        long nNode = nSec.getSectionNode();
                        if (this.workerLoadedChunks.contains(ChunkPos.fromSectionNode(nNode))
                                && !this.workerEmptySections.contains(nNode)) {
                            int ncBase = nIdx * 3;
                            secNodes[nIdx] = nNode;
                            secCoords[ncBase] = nx;
                            secCoords[ncBase + 1] = ny;
                            secCoords[ncBase + 2] = nz;
                            secFlags[nIdx] = 1;
                            snap.markWideVisible(nIdx);
                            if (extraCount < snap.nearbyExtraIndices.length) {
                                snap.nearbyExtraIndices[extraCount++] = nIdx;
                            }
                        }
                    }
                }
            }
        }
        snap.nearbyExtraCount = extraCount;

        snap.wideTreeCount = wideTreeCount;
        snap.regularTreeCount = regularTreeCount;
        snap.waitingCount = waitingCount;
        snap.emptyCount = emptyCount;
        return true;
    }

    private static double nearestToZero(double min, double max) {
        double clamped = Math.max(0.0, min);
        if (max < 0.0) {
            clamped = max;
        }
        return clamped;
    }

    private static long joinVisibilityData(
            long[] visMasks,
            int sx, int sy, int sz,
            int camSX, int camSY, int camSZ,
            int width
    ) {
        if (visMasks.length == 1) {
            return visMasks[0];
        }
        int camOriginX = camSX << 4;
        int camOriginY = camSY << 4;
        int camOriginZ = camSZ << 4;
        int secMinX = sx << 4;
        int secMinY = sy << 4;
        int secMinZ = sz << 4;

        int dirX = 0;
        int dirZ = 0;
        int dirY = 0;

        int posMargin = 16 * width;
        int negMargin = 16 * (width - 1);
        if (camOriginX + posMargin >= secMinX) dirX = 0b00001111;
        if (camOriginX - negMargin <= secMinX + 16) dirX |= 0b11110000;
        if (camOriginZ + posMargin >= secMinZ) dirZ = 0b00110011;
        if (camOriginZ - negMargin <= secMinZ + 16) dirZ |= 0b11001100;
        if (camOriginY + posMargin >= secMinY) dirY = 0b01010101;
        if (camOriginY - negMargin <= secMinY + 16) dirY |= 0b10101010;

        int sets = dirX & dirY & dirZ;
        long vis = 0L;
        if ((sets & 0b10000001) != 0) vis |= visMasks[0];
        if ((sets & 0b01000010) != 0) vis |= visMasks[1];
        if ((sets & 0b00100100) != 0) vis |= visMasks[2];
        if ((sets & 0b00011000) != 0) vis |= visMasks[3];
        return vis;
    }

    private static int getOutwardDirections(int camSX, int camSY, int camSZ, int sx, int sy, int sz) {
        int mask = 0;
        if (sy <= camSY) mask |= 1 << DIR_DOWN;
        if (sy >= camSY) mask |= 1 << DIR_UP;
        if (sz <= camSZ) mask |= 1 << DIR_NORTH;
        if (sz >= camSZ) mask |= 1 << DIR_SOUTH;
        if (sx <= camSX) mask |= 1 << DIR_WEST;
        if (sx >= camSX) mask |= 1 << DIR_EAST;
        return mask;
    }

    private static int getOutwardDirectionsWide(int camSX, int camSY, int camSZ, int sx, int sy, int sz) {
        int mask = 0;
        if (sy <= camSY + 1) mask |= 1 << DIR_DOWN;
        if (sy >= camSY - 1) mask |= 1 << DIR_UP;
        if (sz <= camSZ + 1) mask |= 1 << DIR_NORTH;
        if (sz >= camSZ - 1) mask |= 1 << DIR_SOUTH;
        if (sx <= camSX + 1) mask |= 1 << DIR_WEST;
        if (sx >= camSX - 1) mask |= 1 << DIR_EAST;
        return mask;
    }

    private static long parallelUnsignedLtMsbs(long a, long b) {
        long vhaddu = (~a & b) + (((~a ^ b) >>> 1) & LANE_NON_MSB_MASK);
        return vhaddu & LANE_MSB_MASK;
    }

    private static long parallelUnsignedBorrowMask(long a, long b) {
        long msbs = parallelUnsignedLtMsbs(a, b);
        return msbs + msbs - (msbs >>> (ANGLE_BITS - 1));
    }

    private static long parallelUnsignedMinMax(long a, long b) {
        long mask = parallelUnsignedBorrowMask(a, b) ^ ANGLES_MAX_MASK;
        return (a & mask) | (b & ~mask);
    }

    private static long parallelUnsignedMaxMin(long a, long b) {
        long mask = parallelUnsignedBorrowMask(a, b) ^ ANGLES_MIN_MASK;
        return (a & mask) | (b & ~mask);
    }

    private static void initSnapshotForViewArea(XenoOcclusionSnapshot snap, ViewArea va) {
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
        snap.resetTokens();
        RotatingSectionStorage<SectionRenderDispatcher.RenderSection> storage =
                ((XenoViewAreaExtension) va).xeno$getSections();
        SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;
        storage.forEach(sec -> byIdx[sec.index] = sec);
    }

    private static long[] getSectionVisMasks(SectionRenderDispatcher.RenderSection sec) {
        SectionMesh mesh = sec.getSectionMesh();
        if (mesh == CompiledSectionMesh.EMPTY || mesh == CompiledSectionMesh.UNCOMPILED) {
            return SINGLE_FULL_MASK;
        }
        if (mesh instanceof XenoCompiledSectionMeshExtension ext) {
            long[] dirMasks = ext.xeno$getDirectionalMasks();
            if (dirMasks != null && dirMasks.length > 0) {
                return dirMasks;
            }
        }
        return SINGLE_FULL_MASK;
    }

    private static void markEmptySections(XenoOcclusionSnapshot snap) {
        int emptyCount = snap.emptyCount;
        int[] emptyIndices = snap.emptyIndices;
        long[] secNodes = snap.secNodes;
        SectionRenderDispatcher.RenderSection[] byIdx = snap.sectionsByIndex;
        for (int i = 0; i < emptyCount; i++) {
            int idx = emptyIndices[i];
            SectionRenderDispatcher.RenderSection sec = byIdx[idx];
            if (sec != null
                    && sec.getSectionNode() == secNodes[idx]
                    && sec.sectionMesh.compareAndSet(CompiledSectionMesh.UNCOMPILED, CompiledSectionMesh.EMPTY)) {
                sec.updateUploadTime();
            }
        }
    }

    private static void rebuildWaitingByChunk(XenoOcclusionSnapshot snap) {
        int waitCount = snap.waitingCount;
        int[] waitingIndices = snap.waitingIndices;
        long[] secNodes = snap.secNodes;
        for (int i = 0; i < waitCount; i++) {
            int idx = waitingIndices[i];
            long chunkLong = ChunkPos.fromSectionNode(secNodes[idx]);
            IntArrayList list = snap.waitingByChunk.get(chunkLong);
            if (list == null) {
                list = new IntArrayList(4);
                snap.waitingByChunk.put(chunkLong, list);
            }
            if (!list.contains(idx)) {
                list.add(idx);
            }
        }
        snap.publishedWaitingChunks = snap.waitingByChunk.isEmpty()
                ? LongSets.EMPTY_SET
                : new LongOpenHashSet(snap.waitingByChunk.keySet());
    }

    private static int floorMod(int a, int b) {
        int r = a % b;
        return r < 0 ? r + b : r;
    }

    private static boolean isOutsideBounds(
            int sx, int sy, int sz,
            int storageCX, int storageCZ,
            int radius, int minSY, int maxSY
    ) {
        return sy < minSY || sy > maxSY
                || sx < storageCX - radius || sx > storageCX + radius
                || sz < storageCZ - radius || sz > storageCZ + radius;
    }

    private static int getSectionIndex(int sx, int sy, int sz, int minSY, int gridY, int gridXZ) {
        int mx = floorMod(sx, gridXZ);
        int my = sy - minSY;
        int mz = floorMod(sz, gridXZ);
        return (mz * gridY + my) * gridXZ + mx;
    }

    private static boolean isInViewDistance(int camSX, int camSZ, int viewDist, int sx, int sz) {
        long dx = Math.max(0, Math.abs(sx - camSX) - 1);
        long dz = Math.max(0, Math.abs(sz - camSZ) - 1);
        return (dx * dx + dz * dz) < ((long) viewDist * (long) viewDist);
    }

    public static boolean isSectionVisibleInSnapshot(XenoOcclusionSnapshot snap, int sx, int sy, int sz) {
        if (Math.abs(sx - snap.bfsCamSX) <= 1
                && Math.abs(sy - snap.bfsCamSY) <= 1
                && Math.abs(sz - snap.bfsCamSZ) <= 1) {
            return true;
        }
        if (isOutsideBounds(
                sx, sy, sz,
                snap.storageCenterX, snap.storageCenterZ,
                snap.radius, snap.minSectionY, snap.maxSectionY
        )) {
            return true;
        }
        int idx = getSectionIndex(sx, sy, sz, snap.minSectionY, snap.gridY, snap.gridXZ);
        if (idx < 0 || idx >= snap.totalSections) {
            return true;
        }
        return snap.isWideVisible(idx);
    }

    public static boolean isAabbInVisibleSections(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ
    ) {
        XenoOcclusionSnapshot snap = getActiveSnapshot();
        if (snap == null || snap.gridXZ <= 0 || snap.gridY <= 0) {
            return true;
        }
        int minSX = SectionPos.posToSectionCoord(minX - 0.5);
        int minSY = SectionPos.posToSectionCoord(minY - 0.5);
        int minSZ = SectionPos.posToSectionCoord(minZ - 0.5);
        int maxSX = SectionPos.posToSectionCoord(maxX + 0.5);
        int maxSY = SectionPos.posToSectionCoord(maxY + 0.5);
        int maxSZ = SectionPos.posToSectionCoord(maxZ + 0.5);

        int bfsSX = snap.bfsCamSX;
        int bfsSY = snap.bfsCamSY;
        int bfsSZ = snap.bfsCamSZ;
        if (maxSX >= bfsSX - 1 && minSX <= bfsSX + 1
                && maxSY >= bfsSY - 1 && minSY <= bfsSY + 1
                && maxSZ >= bfsSZ - 1 && minSZ <= bfsSZ + 1) {
            return true;
        }

        int gridXZ = snap.gridXZ;
        int gridY = snap.gridY;
        int minBoundY = snap.minSectionY;
        int maxBoundY = snap.maxSectionY;
        int storageCX = snap.storageCenterX;
        int storageCZ = snap.storageCenterZ;
        int radius = snap.radius;

        if (minSY > maxBoundY || maxSY < minBoundY) {
            return true;
        }
        int clampedMinY = Math.max(minSY, minBoundY);
        int clampedMaxY = Math.min(maxSY, maxBoundY);

        for (int sx = minSX; sx <= maxSX; sx++) {
            if (sx < storageCX - radius || sx > storageCX + radius) {
                return true;
            }
            int mx = floorMod(sx, gridXZ);
            for (int sz = minSZ; sz <= maxSZ; sz++) {
                if (sz < storageCZ - radius || sz > storageCZ + radius) {
                    return true;
                }
                int mz = floorMod(sz, gridXZ);
                int colBase = mz * gridY * gridXZ + mx;
                for (int sy = clampedMinY; sy <= clampedMaxY; sy++) {
                    int idx = colBase + (sy - minBoundY) * gridXZ;
                    if (snap.isWideVisible(idx)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}

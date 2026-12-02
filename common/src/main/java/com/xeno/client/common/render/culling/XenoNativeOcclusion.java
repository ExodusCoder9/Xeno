package com.xeno.client.common.render.culling;

import com.xeno.client.common.render.chunk.XenoNativeSorter;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

public final class XenoNativeOcclusion {
    private static final MethodHandle BFS_HANDLE;
    private static final MethodHandle FRUSTUM_CULL_HANDLE;
    private static final boolean AVAILABLE;
    private static volatile double avgFullBfsMs = 0.0;
    private static volatile double avgPartialBfsMs = 0.0;
    private static volatile double avgFrustumMs = 0.0;

    static {
        MethodHandle bfsH = null;
        MethodHandle cullH = null;
        boolean ok = false;
        try {
            SymbolLookup lookup = XenoNativeSorter.getSymbolLookup();
            if (lookup != null) {
                Linker linker = Linker.nativeLinker();
                MemorySegment bfsSym = lookup.find("xeno_run_occlusion_bfs").orElse(null);
                MemorySegment cullSym = lookup.find("xeno_frustum_cull_sections").orElse(null);
                if (bfsSym != null && cullSym != null) {
                    bfsH = linker.downcallHandle(bfsSym, FunctionDescriptor.of(
                            ValueLayout.JAVA_INT,
                            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                            ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE,
                            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS
                    ));
                    cullH = linker.downcallHandle(cullSym, FunctionDescriptor.ofVoid(
                            ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE,
                            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS
                    ));
                    ok = true;
                }
            }
        } catch (Throwable ignored) {
            bfsH = null;
            cullH = null;
            ok = false;
        }
        BFS_HANDLE = bfsH;
        FRUSTUM_CULL_HANDLE = cullH;
        AVAILABLE = ok;
    }

    private XenoNativeOcclusion() {
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static double getAverageFullBfsMs() {
        return avgFullBfsMs;
    }

    public static double getAveragePartialBfsMs() {
        return avgPartialBfsMs;
    }

    public static double getAverageFrustumMs() {
        return avgFrustumMs;
    }

    public static void recordFullUpdateNs(long elapsedNs) {
        double ms = elapsedNs * 1.0e-6;
        double prev = avgFullBfsMs;
        avgFullBfsMs = prev == 0.0 ? ms : (prev * 0.85 + ms * 0.15);
    }

    public static void recordPartialUpdateNs(long elapsedNs) {
        double ms = elapsedNs * 1.0e-6;
        double prev = avgPartialBfsMs;
        avgPartialBfsMs = prev == 0.0 ? ms : (prev * 0.85 + ms * 0.15);
    }

    public static void recordFrustumCullNs(long elapsedNs) {
        double ms = elapsedNs * 1.0e-6;
        double prev = avgFrustumMs;
        avgFrustumMs = prev == 0.0 ? ms : (prev * 0.85 + ms * 0.15);
    }

    public static int runOcclusionBfs(
            XenoOcclusionSnapshot snap,
            int camSX,
            int camSY,
            int camSZ,
            double camX,
            double camY,
            double camZ,
            boolean smartCull,
            boolean isFullReset,
            int seedCount
    ) {
        if (!AVAILABLE || snap.totalSections <= 0 || seedCount <= 0) {
            if (isFullReset) {
                snap.setTreeCount(0);
            }
            snap.setWaitingCount(0);
            snap.setEmptyCount(0);
            return snap.getTreeCount();
        }
        try {
            return (int) BFS_HANDLE.invokeExact(
                    snap.totalSections,
                    snap.gridXZ,
                    snap.gridY,
                    snap.minSectionY,
                    snap.maxSectionY,
                    snap.radius,
                    snap.viewDistance,
                    snap.storageCenterX,
                    snap.storageCenterZ,
                    camSX,
                    camSY,
                    camSZ,
                    camX,
                    camY,
                    camZ,
                    smartCull ? 1 : 0,
                    isFullReset ? 1 : 0,
                    MemorySegment.ofAddress(snap.secCoordsAddr),
                    MemorySegment.ofAddress(snap.visMasksAddr),
                    MemorySegment.ofAddress(snap.secFlagsAddr),
                    MemorySegment.ofAddress(snap.visitedAddr),
                    MemorySegment.ofAddress(snap.inTreeAddr),
                    MemorySegment.ofAddress(snap.sourceDirsAddr),
                    MemorySegment.ofAddress(snap.nodeDirsAddr),
                    MemorySegment.ofAddress(snap.stepsAddr),
                    MemorySegment.ofAddress(snap.queueAddr),
                    MemorySegment.ofAddress(snap.seedIndicesAddr),
                    MemorySegment.ofAddress(snap.seedDirsAddr),
                    MemorySegment.ofAddress(snap.seedSrcDirsAddr),
                    seedCount,
                    MemorySegment.ofAddress(snap.treeIndicesAddr),
                    MemorySegment.ofAddress(snap.treeCountAddr),
                    MemorySegment.ofAddress(snap.waitingIndicesAddr),
                    MemorySegment.ofAddress(snap.waitingCountAddr),
                    MemorySegment.ofAddress(snap.emptyIndicesAddr),
                    MemorySegment.ofAddress(snap.emptyCountAddr)
            );
        } catch (Throwable t) {
            throw new RuntimeException("Native occlusion BFS failed", t);
        }
    }

    public static void frustumCullSections(
            XenoOcclusionSnapshot snap,
            double camX,
            double camY,
            double camZ,
            int nearbyCX,
            int nearbyCY,
            int nearbyCZ,
            int nearbyMargin
    ) {
        int treeCount = snap.getTreeCount();
        if (!AVAILABLE || treeCount <= 0) {
            snap.setVisibleCount(0);
            snap.setNearbyCount(0);
            return;
        }
        try {
            FRUSTUM_CULL_HANDLE.invokeExact(
                    MemorySegment.ofAddress(snap.treeIndicesAddr),
                    treeCount,
                    MemorySegment.ofAddress(snap.secCoordsAddr),
                    MemorySegment.ofAddress(snap.secFlagsAddr),
                    MemorySegment.ofAddress(snap.planesAddr),
                    camX,
                    camY,
                    camZ,
                    nearbyCX,
                    nearbyCY,
                    nearbyCZ,
                    nearbyMargin,
                    MemorySegment.ofAddress(snap.visibleIndicesAddr),
                    MemorySegment.ofAddress(snap.visibleCountAddr),
                    MemorySegment.ofAddress(snap.nearbyIndicesAddr),
                    MemorySegment.ofAddress(snap.nearbyCountAddr)
            );
        } catch (Throwable t) {
            throw new RuntimeException("Native frustum cull failed", t);
        }
    }
}

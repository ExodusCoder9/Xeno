package com.xeno.client.common.render.culling;

import com.xeno.client.common.memory.MemoryAccess;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

public final class XenoOcclusionSnapshot {
    public SectionRenderDispatcher.RenderSection[] sectionsByIndex = new SectionRenderDispatcher.RenderSection[0];
    public final Long2ObjectOpenHashMap<IntArrayList> waitingByChunk = new Long2ObjectOpenHashMap<>();

    public int capacity = 0;
    public int totalSections = 0;
    public int gridXZ = 0;
    public int gridY = 0;
    public int minSectionY = 0;
    public int maxSectionY = 0;
    public int radius = 0;
    public int viewDistance = 0;
    public int storageCenterX = 0;
    public int storageCenterZ = 0;

    public long secCoordsAddr = 0L;
    public long visMasksAddr = 0L;
    public long secFlagsAddr = 0L;
    public long visitedAddr = 0L;
    public long inTreeAddr = 0L;
    public long sourceDirsAddr = 0L;
    public long nodeDirsAddr = 0L;
    public long stepsAddr = 0L;
    public long queueAddr = 0L;
    public long seedIndicesAddr = 0L;
    public long seedDirsAddr = 0L;
    public long seedSrcDirsAddr = 0L;
    public long treeIndicesAddr = 0L;
    public long waitingIndicesAddr = 0L;
    public long emptyIndicesAddr = 0L;
    public long visibleIndicesAddr = 0L;
    public long nearbyIndicesAddr = 0L;

    public final long planesAddr = MemoryAccess.allocateMemory(24L * 4L);
    private final long countsAddr = MemoryAccess.allocateMemory(5L * 4L);
    public final long treeCountAddr = this.countsAddr;
    public final long waitingCountAddr = this.countsAddr + 4L;
    public final long visibleCountAddr = this.countsAddr + 8L;
    public final long nearbyCountAddr = this.countsAddr + 12L;
    public final long emptyCountAddr = this.countsAddr + 16L;

    public void ensureCapacity(int sectionCount) {
        if (sectionCount > this.capacity) {
            int newCap = Math.max(sectionCount, Math.max(1024, this.capacity * 2));
            this.secCoordsAddr = MemoryAccess.reallocateMemory(this.secCoordsAddr, (long) newCap * 12L);
            this.visMasksAddr = MemoryAccess.reallocateMemory(this.visMasksAddr, (long) newCap * 8L);
            this.secFlagsAddr = MemoryAccess.reallocateMemory(this.secFlagsAddr, (long) newCap);
            this.visitedAddr = MemoryAccess.reallocateMemory(this.visitedAddr, (long) newCap);
            this.inTreeAddr = MemoryAccess.reallocateMemory(this.inTreeAddr, (long) newCap);
            this.sourceDirsAddr = MemoryAccess.reallocateMemory(this.sourceDirsAddr, (long) newCap);
            this.nodeDirsAddr = MemoryAccess.reallocateMemory(this.nodeDirsAddr, (long) newCap);
            this.stepsAddr = MemoryAccess.reallocateMemory(this.stepsAddr, (long) newCap * 4L);
            this.queueAddr = MemoryAccess.reallocateMemory(this.queueAddr, (long) newCap * 4L);
            this.seedIndicesAddr = MemoryAccess.reallocateMemory(this.seedIndicesAddr, (long) newCap * 4L);
            this.seedDirsAddr = MemoryAccess.reallocateMemory(this.seedDirsAddr, (long) newCap);
            this.seedSrcDirsAddr = MemoryAccess.reallocateMemory(this.seedSrcDirsAddr, (long) newCap);
            this.treeIndicesAddr = MemoryAccess.reallocateMemory(this.treeIndicesAddr, (long) newCap * 4L);
            this.waitingIndicesAddr = MemoryAccess.reallocateMemory(this.waitingIndicesAddr, (long) newCap * 4L);
            this.emptyIndicesAddr = MemoryAccess.reallocateMemory(this.emptyIndicesAddr, (long) newCap * 4L);
            this.visibleIndicesAddr = MemoryAccess.reallocateMemory(this.visibleIndicesAddr, (long) newCap * 4L);
            this.nearbyIndicesAddr = MemoryAccess.reallocateMemory(this.nearbyIndicesAddr, (long) newCap * 4L);
            this.capacity = newCap;
        }
        if (this.sectionsByIndex.length < sectionCount) {
            this.sectionsByIndex = new SectionRenderDispatcher.RenderSection[sectionCount];
        }
        this.totalSections = sectionCount;
    }

    public int getTreeCount() {
        return MemoryAccess.getInt(this.treeCountAddr);
    }

    public void setTreeCount(int count) {
        MemoryAccess.putInt(this.treeCountAddr, count);
    }

    public int getWaitingCount() {
        return MemoryAccess.getInt(this.waitingCountAddr);
    }

    public void setWaitingCount(int count) {
        MemoryAccess.putInt(this.waitingCountAddr, count);
    }

    public int getVisibleCount() {
        return MemoryAccess.getInt(this.visibleCountAddr);
    }

    public void setVisibleCount(int count) {
        MemoryAccess.putInt(this.visibleCountAddr, count);
    }

    public int getNearbyCount() {
        return MemoryAccess.getInt(this.nearbyCountAddr);
    }

    public void setNearbyCount(int count) {
        MemoryAccess.putInt(this.nearbyCountAddr, count);
    }

    public int getEmptyCount() {
        return MemoryAccess.getInt(this.emptyCountAddr);
    }

    public void setEmptyCount(int count) {
        MemoryAccess.putInt(this.emptyCountAddr, count);
    }
}

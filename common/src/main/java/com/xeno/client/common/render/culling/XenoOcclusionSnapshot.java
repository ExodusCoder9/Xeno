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

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

import java.util.Arrays;

public final class XenoOcclusionSnapshot {
    public SectionRenderDispatcher.RenderSection[] sectionsByIndex = new SectionRenderDispatcher.RenderSection[0];
    public final Long2ObjectOpenHashMap<IntArrayList> waitingByChunk = new Long2ObjectOpenHashMap<>();
    public volatile LongSet publishedWaitingChunks = LongSets.EMPTY_SET;

    public int capacity = 0;
    public int bitWordCapacity = 0;
    public int bitWords = 0;
    public int totalSections = 0;
    public int gridXZ = 0;
    public int gridY = 0;
    public int minSectionY = 0;
    public int maxSectionY = 0;
    public int radius = 0;
    public int viewDistance = 0;
    public int storageCenterX = 0;
    public int storageCenterZ = 0;
    public int bfsCamSX = 0;
    public int bfsCamSY = 0;
    public int bfsCamSZ = 0;

    public long[] secNodes = new long[0];
    public int[] secCoords = new int[0];
    public byte[] secFlags = new byte[0];
    public int[] visitToken = new int[0];
    public byte[] inQueue = new byte[0];
    public byte[] inWideTree = new byte[0];
    public byte[] inRegularTree = new byte[0];
    public long[] wideVisibleBits = new long[0];
    public byte[] wideSrcDirs = new byte[0];
    public byte[] regularSrcDirs = new byte[0];
    public long[] allowedAngles = new long[0];
    public int[] queue = new int[0];
    public int[] seedIndices = new int[0];
    public byte[] seedSrcDirs = new byte[0];
    public int[] wideTreeIndices = new int[0];
    public int[] regularTreeIndices = new int[0];
    public int[] waitingIndices = new int[0];
    public int[] emptyIndices = new int[0];
    public int[] nearbyExtraIndices = new int[26];

    public volatile int wideTreeCount = 0;
    public volatile int regularTreeCount = 0;
    public int waitingCount = 0;
    public int emptyCount = 0;
    public int nearbyExtraCount = 0;

    public void ensureCapacity(int sectionCount) {
        int words = (sectionCount + 63) >>> 6;
        if (sectionCount > this.capacity) {
            int newCap = Math.max(sectionCount, Math.max(1024, this.capacity * 2));
            int newWords = (newCap + 63) >>> 6;
            this.secNodes = new long[newCap];
            this.secCoords = new int[newCap * 3];
            this.secFlags = new byte[newCap];
            this.visitToken = new int[newCap];
            this.inQueue = new byte[newCap];
            this.inWideTree = new byte[newCap];
            this.inRegularTree = new byte[newCap];
            this.wideVisibleBits = new long[newWords];
            this.wideSrcDirs = new byte[newCap];
            this.regularSrcDirs = new byte[newCap];
            this.allowedAngles = new long[newCap];
            this.queue = new int[newCap];
            this.seedIndices = new int[newCap];
            this.seedSrcDirs = new byte[newCap];
            this.wideTreeIndices = new int[newCap];
            this.regularTreeIndices = new int[newCap];
            this.waitingIndices = new int[newCap];
            this.emptyIndices = new int[newCap];
            this.capacity = newCap;
            this.bitWordCapacity = newWords;
        }
        if (this.sectionsByIndex.length < sectionCount) {
            this.sectionsByIndex = new SectionRenderDispatcher.RenderSection[sectionCount];
        }
        this.totalSections = sectionCount;
        this.bitWords = words;
    }

    public void clearVisibleBits() {
        if (this.bitWords > 0) {
            Arrays.fill(this.wideVisibleBits, 0, this.bitWords, 0L);
        }
    }

    public void markWideVisible(int idx) {
        this.wideVisibleBits[idx >>> 6] |= 1L << (idx & 63);
    }

    public boolean isWideVisible(int idx) {
        int word = idx >>> 6;
        return word < this.bitWords && (this.wideVisibleBits[word] & (1L << (idx & 63))) != 0L;
    }

    public void copyPublishedFrom(XenoOcclusionSnapshot src) {
        this.ensureCapacity(src.totalSections);
        this.gridXZ = src.gridXZ;
        this.gridY = src.gridY;
        this.minSectionY = src.minSectionY;
        this.maxSectionY = src.maxSectionY;
        this.radius = src.radius;
        this.viewDistance = src.viewDistance;
        this.storageCenterX = src.storageCenterX;
        this.storageCenterZ = src.storageCenterZ;
        this.bfsCamSX = src.bfsCamSX;
        this.bfsCamSY = src.bfsCamSY;
        this.bfsCamSZ = src.bfsCamSZ;

        int total = src.totalSections;
        if (total > 0) {
            System.arraycopy(src.sectionsByIndex, 0, this.sectionsByIndex, 0, total);
            System.arraycopy(src.secNodes, 0, this.secNodes, 0, total);
            System.arraycopy(src.secCoords, 0, this.secCoords, 0, total * 3);
            System.arraycopy(src.secFlags, 0, this.secFlags, 0, total);
        }
        if (this.bitWords > 0) {
            System.arraycopy(src.wideVisibleBits, 0, this.wideVisibleBits, 0, this.bitWords);
        }
        this.wideTreeCount = src.wideTreeCount;
        if (src.wideTreeCount > 0) {
            System.arraycopy(src.wideTreeIndices, 0, this.wideTreeIndices, 0, src.wideTreeCount);
        }
        this.regularTreeCount = src.regularTreeCount;
        if (src.regularTreeCount > 0) {
            System.arraycopy(src.regularTreeIndices, 0, this.regularTreeIndices, 0, src.regularTreeCount);
        }
        this.nearbyExtraCount = src.nearbyExtraCount;
        if (src.nearbyExtraCount > 0) {
            System.arraycopy(src.nearbyExtraIndices, 0, this.nearbyExtraIndices, 0, src.nearbyExtraCount);
        }
        this.publishedWaitingChunks = src.publishedWaitingChunks;
    }

    public void copyFrom(XenoOcclusionSnapshot src) {
        this.copyPublishedFrom(src);
        int total = src.totalSections;
        if (total > 0) {
            System.arraycopy(src.visitToken, 0, this.visitToken, 0, total);
            System.arraycopy(src.inQueue, 0, this.inQueue, 0, total);
            System.arraycopy(src.inWideTree, 0, this.inWideTree, 0, total);
            System.arraycopy(src.inRegularTree, 0, this.inRegularTree, 0, total);
            System.arraycopy(src.wideSrcDirs, 0, this.wideSrcDirs, 0, total);
            System.arraycopy(src.regularSrcDirs, 0, this.regularSrcDirs, 0, total);
            System.arraycopy(src.allowedAngles, 0, this.allowedAngles, 0, total);
        }
        this.waitingCount = src.waitingCount;
        this.emptyCount = src.emptyCount;
        this.waitingByChunk.clear();
        for (var entry : src.waitingByChunk.long2ObjectEntrySet()) {
            this.waitingByChunk.put(entry.getLongKey(), new IntArrayList(entry.getValue()));
        }
    }

    public void resetTokens() {
        if (this.totalSections > 0) {
            Arrays.fill(this.visitToken, 0, this.totalSections, 0);
        }
        this.clearVisibleBits();
        this.wideTreeCount = 0;
        this.regularTreeCount = 0;
        this.waitingCount = 0;
        this.emptyCount = 0;
        this.nearbyExtraCount = 0;
        this.waitingByChunk.clear();
        this.publishedWaitingChunks = LongSets.EMPTY_SET;
    }
}

/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.xeno.client.common.debug;

import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.common.render.XenoChunkRenderer;
import com.xeno.client.common.render.culling.XenoNativeOcclusion;
import com.xeno.client.common.render.chunk.XenoChunkExecutorService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

public final class XenoDebugEntry implements DebugScreenEntry {
    public static final Identifier DEBUG_GROUP = Identifier.fromNamespaceAndPath("xeno", "debug_group");
    public static final Identifier DEBUG_ENTRY_FULL = Identifier.fromNamespaceAndPath("xeno", "debug_full");
    public static final Identifier DEBUG_ENTRY_REDUCED = Identifier.fromNamespaceAndPath("xeno", "debug_reduced");
    public static final Identifier FPS_PERCENTILES = Identifier.fromNamespaceAndPath("xeno", "fps_percentiles");

    private static final long REFRESH_INTERVAL_NANOS = 100_000_000L;
    private static volatile String version = "0.2.4";

    private final boolean verbose;
    private long lastRefreshNanos;
    private @Nullable String cachedVersion;
    private @Nullable String cachedHeader;
    private @Nullable String cachedLine1;
    private @Nullable String cachedLine2;
    private @Nullable String cachedLine3;

    public XenoDebugEntry(boolean verbose) {
        this.verbose = verbose;
    }

    public static void setVersion(String modVersion) {
        if (modVersion != null && !modVersion.isEmpty()) {
            version = modVersion;
        }
    }

    private static ChatFormatting getVersionColor() {
        String v = version;
        if (v.contains("-local")) {
            return ChatFormatting.RED;
        }
        return ChatFormatting.LIGHT_PURPLE;
    }

    @Override
    public void display(
            DebugScreenDisplayer displayer,
            @Nullable Level serverOrClientLevel,
            @Nullable LevelChunk clientChunk,
            @Nullable LevelChunk serverChunk
    ) {
        long now = System.nanoTime();
        String currentVersion = version;
        if (this.cachedHeader == null
                || !currentVersion.equals(this.cachedVersion)
                || (now - this.lastRefreshNanos) >= REFRESH_INTERVAL_NANOS) {
            this.lastRefreshNanos = now;
            this.cachedVersion = currentVersion;
            this.cachedHeader = getVersionColor() + "Xeno Renderer (" + currentVersion + ")";

            int scheduled = XenoChunkExecutorService.getScheduledJobCount();
            int busy = XenoChunkExecutorService.getBusyThreadCount();
            int total = XenoChunkExecutorService.getTotalThreadCount();

            Minecraft mc = Minecraft.getInstance();
            int unoccluded = mc.levelRenderer != null ? mc.levelRenderer.visibleSections.size() : 0;
            boolean nativeCulling = XenoConfig.isNativeOcclusionCulling() && XenoNativeOcclusion.isAvailable();
            String cullState = nativeCulling ? "Native" : "Vanilla";
            String avgDuration = nativeCulling
                    ? String.format(
                            Locale.ROOT,
                            "%.2fms | F %.2fms",
                            XenoNativeOcclusion.getAverageFullBfsMs(),
                            XenoNativeOcclusion.getAverageFrustumMs()
                    )
                    : "0.0ms";

            if (this.verbose) {
                int busyPct = total > 0 ? (busy * 100) / total : 0;
                this.cachedLine1 = String.format(
                        Locale.ROOT,
                        "Chunk Builder: Schd=%02d | Busy=%02d (%03d%%) | Total=%02d",
                        scheduled, busy, busyPct, total
                );
                this.cachedLine2 = String.format(
                        Locale.ROOT,
                        "AC: %s (avg %s) | Sections: %d",
                        cullState, avgDuration, unoccluded
                );
                int iboIndices = XenoChunkRenderer.SHARED_INDEX_BUFFER.indexCount();
                long iboMib = XenoChunkRenderer.SHARED_INDEX_BUFFER.byteSize() / (1024L * 1024L);
                this.cachedLine3 = String.format(
                        Locale.ROOT,
                        "Shared IBO: %d indices (%d MiB)",
                        iboIndices, iboMib
                );
            } else {
                this.cachedLine1 = String.format(
                        Locale.ROOT,
                        "B: S%02d/B%02d/T%02d | Async Culling: %s (avg %s) | %d",
                        scheduled, busy, total, cullState, avgDuration, unoccluded
                );
                this.cachedLine2 = null;
                this.cachedLine3 = null;
            }
        }

        displayer.addToGroup(DEBUG_GROUP, this.cachedHeader);
        displayer.addToGroup(DEBUG_GROUP, this.cachedLine1);
        if (this.cachedLine2 != null) {
            displayer.addToGroup(DEBUG_GROUP, this.cachedLine2);
        }
        if (this.cachedLine3 != null) {
            displayer.addToGroup(DEBUG_GROUP, this.cachedLine3);
        }
    }

    @Override
    public boolean isAllowed(boolean reducedDebugInfo) {
        return true;
    }
}

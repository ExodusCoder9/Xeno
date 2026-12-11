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

package com.xeno.client.common.debug;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class XenoFpsPercentilesEntry implements DebugScreenEntry {
    @Override
    public void display(
            @NonNull DebugScreenDisplayer displayer,
            @Nullable Level serverOrClientLevel,
            @Nullable LevelChunk clientChunk,
            @Nullable LevelChunk serverChunk
    ) {
        XenoFrameTimeStatistics stats = XenoFrameTimeStatistics.INSTANCE;
        if (!stats.hasSamples()) {
            return;
        }
        stats.updateIfNeeded();
        String formatted = ChatFormatting.GRAY + "p50=" + ChatFormatting.RESET + stats.p50Fps()
                + " " + ChatFormatting.GRAY + "p98=" + ChatFormatting.RESET + stats.p98Fps()
                + " " + ChatFormatting.GRAY + "p99.5=" + ChatFormatting.RESET + stats.p995Fps()
                + ChatFormatting.GRAY + " fps";
        displayer.addPriorityLine(formatted);
    }

    @Override
    public boolean isAllowed(boolean reducedDebugInfo) {
        return true;
    }
}

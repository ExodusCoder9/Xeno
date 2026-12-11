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

package com.xeno.client.mixin.storage;

import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PaletteResize;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PalettedContainer.class)
public abstract class PalettedContainerMixin {
    @Unique
    private static final ThreadLocal<int[]> XENO_REENCODE_SCRATCH = new ThreadLocal<>();

    /**
     * @author ExodusCoder9
     * @reason Reuse thread-local int[] scratch instead of allocating per reencode
     */
    @Overwrite
    private static <T> int[] reencodeContents(BitStorage storage, Palette<T> oldPalette, Palette<T> newPalette) {
        int size = storage.getSize();
        int[] buffer = XENO_REENCODE_SCRATCH.get();
        if (buffer == null || buffer.length < size) {
            buffer = new int[Math.max(size, 4096)];
            XENO_REENCODE_SCRATCH.set(buffer);
        }
        storage.unpack(buffer);
        PaletteResize<T> noResize = PaletteResize.noResizeExpected();
        int lastOldId = -1;
        int lastNewId = -1;
        for (int i = 0; i < size; i++) {
            int oldId = buffer[i];
            if (oldId != lastOldId) {
                lastOldId = oldId;
                lastNewId = newPalette.idFor(oldPalette.valueFor(oldId), noResize);
            }
            buffer[i] = lastNewId;
        }
        return buffer;
    }
}

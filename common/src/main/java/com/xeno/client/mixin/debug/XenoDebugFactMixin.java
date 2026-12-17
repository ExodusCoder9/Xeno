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

package com.xeno.client.mixin.debug;

import net.minecraft.client.gui.components.debug.DebugFact;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Formatter;
import java.util.Locale;

@Mixin(DebugFact.class)
public abstract class XenoDebugFactMixin {
    @Unique
    private static final ThreadLocal<ReusableFormatter> XENO_FORMATTER =
            ThreadLocal.withInitial(ReusableFormatter::new);

    @Shadow
    public abstract DebugFact value(String value);

    /**
     * @author ExodusCoder9
     * @reason formattedValue
     */
    @Overwrite
    public DebugFact formattedValue(String format, Object[] args) {
        ReusableFormatter rf = XENO_FORMATTER.get();
        rf.sb.setLength(0);
        rf.formatter.format(Locale.ROOT, format, args);
        return this.value(rf.sb.toString());
    }

    private static final class ReusableFormatter {
        final StringBuilder sb = new StringBuilder(64);
        final Formatter formatter = new Formatter(this.sb, Locale.ROOT);
    }
}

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

package com.xeno.client.mixin.gui;

import com.xeno.client.common.render.font.XenoBidiFastPath;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(StringSplitter.class)
public abstract class XenoStringSplitterMixin {
    @Shadow
    @Final
    private StringSplitter.WidthProvider widthProvider;

    @Unique
    private final ThreadLocal<WidthAccumulator> xeno$widthSink =
            ThreadLocal.withInitial(() -> new WidthAccumulator(this.widthProvider));

    /**
     * @author ExodusCoder9
     * @reason stringWidth
     */
    @Overwrite
    public float stringWidth(@Nullable String text) {
        if (text == null) {
            return 0.0F;
        }
        WidthAccumulator sink = this.xeno$widthSink.get();
        float prev = sink.width;
        sink.width = 0.0F;
        try {
            StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
            return sink.width;
        } finally {
            sink.width = prev;
        }
    }

    /**
     * @author ExodusCoder9
     * @reason stringWidth
     */
    @Overwrite
    public float stringWidth(FormattedText text) {
        WidthAccumulator sink = this.xeno$widthSink.get();
        float prev = sink.width;
        sink.width = 0.0F;
        try {
            if (text instanceof Component component) {
                XenoBidiFastPath.iterateComponent(component, Style.EMPTY, sink);
            } else {
                StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
            }
            return sink.width;
        } finally {
            sink.width = prev;
        }
    }

    /**
     * @author ExodusCoder9
     * @reason stringWidth
     */
    @Overwrite
    public float stringWidth(FormattedCharSequence text) {
        WidthAccumulator sink = this.xeno$widthSink.get();
        float prev = sink.width;
        sink.width = 0.0F;
        try {
            text.accept(sink);
            return sink.width;
        } finally {
            sink.width = prev;
        }
    }

    private static final class WidthAccumulator implements FormattedCharSink {
        private final StringSplitter.WidthProvider widthProvider;
        float width;

        WidthAccumulator(StringSplitter.WidthProvider widthProvider) {
            this.widthProvider = widthProvider;
        }

        @Override
        public boolean accept(int position, @NonNull Style style, int codePoint) {
            this.width += this.widthProvider.getWidth(codePoint, style);
            return true;
        }
    }
}

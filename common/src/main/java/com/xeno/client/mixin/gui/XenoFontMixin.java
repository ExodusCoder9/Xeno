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

import com.xeno.client.common.render.gui.XenoFontExtension;
import com.xeno.client.common.render.gui.XenoGuiFramePool;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Font.class)
public abstract class XenoFontMixin implements XenoFontExtension {
    @Shadow
    @Final
    private Font.Provider provider;

    @Shadow
    public abstract boolean isBidirectional();

    @Shadow
    public abstract String bidirectionalShaping(String text);

    @Override
    public Font.Provider xeno$getProvider() {
        return this.provider;
    }

    @Unique
    private Font.PreparedText xeno$acquireBuilder(
            float x,
            float y,
            int color,
            int backgroundColor,
            boolean dropShadow,
            boolean includeEmpty
    ) {
        Font self = (Font) (Object) this;
        XenoGuiFramePool pool = XenoGuiFramePool.get();
        if (pool.isTextScopeActive()) {
            Font.PreparedText builder = pool.pollPooledPreparedText(
                    self,
                    x,
                    y,
                    color,
                    backgroundColor,
                    dropShadow,
                    includeEmpty
            );
            if (builder != null) {
                return builder;
            }
            builder = XenoPreparedTextBuilderAccessor.xeno$create(
                    self,
                    x,
                    y,
                    color,
                    backgroundColor,
                    dropShadow,
                    includeEmpty
            );
            pool.registerNewPreparedText(builder);
            return builder;
        }
        return XenoPreparedTextBuilderAccessor.xeno$create(
                self,
                x,
                y,
                color,
                backgroundColor,
                dropShadow,
                includeEmpty
        );
    }

    /**
     * @author ExodusCoder9
     * @reason prepareText
     */
    @Overwrite
    public Font.PreparedText prepareText(
            String text,
            float x,
            float y,
            int color,
            boolean dropShadow,
            int backgroundColor
    ) {
        if (this.isBidirectional()) {
            text = this.bidirectionalShaping(text);
        }
        Font.PreparedText builder = this.xeno$acquireBuilder(x, y, color, backgroundColor, dropShadow, false);
        StringDecomposer.iterateFormatted(text, Style.EMPTY, (FormattedCharSink) builder);
        return builder;
    }

    /**
     * @author ExodusCoder9
     * @reason prepareText
     */
    @Overwrite
    public Font.PreparedText prepareText(
            FormattedCharSequence text,
            float x,
            float y,
            int color,
            boolean dropShadow,
            boolean includeEmpty,
            int backgroundColor
    ) {
        Font.PreparedText builder = this.xeno$acquireBuilder(x, y, color, backgroundColor, dropShadow, includeEmpty);
        text.accept((FormattedCharSink) builder);
        return builder;
    }
}

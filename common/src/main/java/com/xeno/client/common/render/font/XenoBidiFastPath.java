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

package com.xeno.client.common.render.font;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import net.minecraft.util.Unit;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class XenoBidiFastPath {
    private static final FormattedText.StyledContentConsumer<Unit> LTR_CHECKER = (_, str) ->
            isPureLtrString(str) ? Optional.empty() : FormattedText.STOP_ITERATION;

    private static final ThreadLocal<LtrForwardConsumer> FORWARDER =
            ThreadLocal.withInitial(LtrForwardConsumer::new);

    private XenoBidiFastPath() {
    }

    public static boolean isPureLtrString(String str) {
        for (int i = 0, len = str.length(); i < len; i++) {
            if (str.charAt(i) >= 0x0590) {
                return false;
            }
        }
        return true;
    }

    private static @Nullable String tryFastTranslate(TranslatableContents tc) {
        if (tc.getArgs().length != 0) {
            return null;
        }
        String fallback = tc.getFallback();
        String resolved = fallback != null
                ? Language.getInstance().getOrDefault(tc.getKey(), fallback)
                : Language.getInstance().getOrDefault(tc.getKey());
        if (resolved.indexOf('%') >= 0) {
            return null;
        }
        return resolved;
    }

    private static boolean isComponentPureLtr(Component component) {
        ComponentContents contents = component.getContents();
        if (contents instanceof PlainTextContents plain) {
            if (!isPureLtrString(plain.text())) {
                return false;
            }
        } else if (contents instanceof TranslatableContents tc) {
            String fast = tryFastTranslate(tc);
            if (fast != null) {
                if (!isPureLtrString(fast)) {
                    return false;
                }
            } else if (contents.visitUnbounded(LTR_CHECKER, Style.EMPTY).isPresent()) {
                return false;
            }
        } else if (contents.visitUnbounded(LTR_CHECKER, Style.EMPTY).isPresent()) {
            return false;
        }
        List<Component> siblings = component.getSiblings();
        for (int i = 0, len = siblings.size(); i < len; i++) {
            if (!isComponentPureLtr(siblings.get(i))) {
                return false;
            }
        }
        return true;
    }

    public static boolean isPureLtr(FormattedText text) {
        if (text instanceof Component component) {
            return isComponentPureLtr(component);
        }
        return text.visitUnbounded(LTR_CHECKER, Style.EMPTY).isEmpty();
    }

    public static boolean iterateComponent(Component component, Style parentStyle, FormattedCharSink sink) {
        LtrForwardConsumer forwarder = FORWARDER.get();
        FormattedCharSink prev = forwarder.sink;
        forwarder.sink = sink;
        try {
            return forwardComponent(component, parentStyle, forwarder);
        } finally {
            forwarder.sink = prev;
        }
    }

    private static boolean forwardComponent(
            Component component,
            Style parentStyle,
            LtrForwardConsumer forwarder
    ) {
        Style selfStyle = component.getStyle().applyTo(parentStyle);
        ComponentContents contents = component.getContents();
        if (contents instanceof PlainTextContents plain) {
            if (!StringDecomposer.iterateFormatted(plain.text(), selfStyle, forwarder.sink)) {
                return false;
            }
        } else if (contents instanceof TranslatableContents tc) {
            String fast = tryFastTranslate(tc);
            if (fast != null) {
                if (!StringDecomposer.iterateFormatted(fast, selfStyle, forwarder.sink)) {
                    return false;
                }
            } else if (contents.visitUnbounded(forwarder, selfStyle).isPresent()) {
                return false;
            }
        } else if (contents.visitUnbounded(forwarder, selfStyle).isPresent()) {
            return false;
        }
        List<Component> siblings = component.getSiblings();
        for (int i = 0, len = siblings.size(); i < len; i++) {
            if (!forwardComponent(siblings.get(i), selfStyle, forwarder)) {
                return false;
            }
        }
        return true;
    }

    public static FormattedCharSequence createLtrSequence(FormattedText text) {
        return new LtrCharSequence(text);
    }

    public static final class LtrCharSequence implements FormattedCharSequence {
        private final FormattedText text;

        public LtrCharSequence(FormattedText text) {
            this.text = text;
        }

        @Override
        public boolean accept(@NonNull FormattedCharSink sink) {
            LtrForwardConsumer forwarder = FORWARDER.get();
            FormattedCharSink prev = forwarder.sink;
            forwarder.sink = sink;
            try {
                if (this.text instanceof Component component) {
                    return forwardComponent(component, Style.EMPTY, forwarder);
                }
                return this.text.visitUnbounded(forwarder, Style.EMPTY).isEmpty();
            } finally {
                forwarder.sink = prev;
            }
        }
    }

    private static final class LtrForwardConsumer implements FormattedText.StyledContentConsumer<Unit> {
        FormattedCharSink sink;

        @Override
        public @NonNull Optional<Unit> accept(@NonNull Style style, @NonNull String str) {
            return StringDecomposer.iterateFormatted(str, style, this.sink)
                    ? Optional.empty()
                    : FormattedText.STOP_ITERATION;
        }
    }
}

package com.xeno.client.mixin.gui;

import net.minecraft.ChatFormatting;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChatFormatting.class)
public abstract class XenoChatFormattingMixin {

    @Shadow
    @Final
    private char code;

    @Unique
    private static final ChatFormatting[] XENO$VALUES = ChatFormatting.values();

    @Unique
    private static final @Nullable ChatFormatting[] XENO$ASCII_LOOKUP = xeno$buildAsciiLookup();

    @Unique
    private static @Nullable ChatFormatting[] xeno$buildAsciiLookup() {
        ChatFormatting[] table = new ChatFormatting[128];
        for (ChatFormatting fmt : XENO$VALUES) {
            char c = Character.toLowerCase(((XenoChatFormattingMixin) (Object) fmt).code);
            if (c < 128) {
                table[c] = fmt;
            }
            char upper = Character.toUpperCase(c);
            if (upper < 128) {
                table[upper] = fmt;
            }
        }
        return table;
    }

    /**
     * @author Xeno
     * @reason getByCode
     */
    @Overwrite
    public static @Nullable ChatFormatting getByCode(char code) {
        if (code < 128) {
            return XENO$ASCII_LOOKUP[code];
        }
        char lower = Character.toLowerCase(code);
        for (ChatFormatting fmt : XENO$VALUES) {
            if (((XenoChatFormattingMixin) (Object) fmt).code == lower) {
                return fmt;
            }
        }
        return null;
    }
}

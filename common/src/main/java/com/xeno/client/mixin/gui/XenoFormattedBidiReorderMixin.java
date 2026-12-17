package com.xeno.client.mixin.gui;

import com.ibm.icu.text.Bidi;
import com.ibm.icu.text.BidiRun;
import com.xeno.client.common.render.font.XenoBidiFastPath;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.SubStringSource;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.List;

@Mixin(FormattedBidiReorder.class)
public abstract class XenoFormattedBidiReorderMixin {
    @Shadow
    private static String shape(String text) {
        throw new AssertionError();
    }

    /**
     * @author ExodusCoder9
     * @reason reorder
     */
    @Overwrite
    public static FormattedCharSequence reorder(FormattedText text, boolean defaultRightToLeft) {
        if (!defaultRightToLeft && XenoBidiFastPath.isPureLtr(text)) {
            return XenoBidiFastPath.createLtrSequence(text);
        }
        SubStringSource source = SubStringSource.create(text, i -> i, XenoFormattedBidiReorderMixin::shape);
        Bidi bidi = new Bidi(source.getPlainText(), defaultRightToLeft ? 127 : 126);
        bidi.setReorderingMode(0);
        List<FormattedCharSequence> runs = new ArrayList<>();
        int runCount = bidi.countRuns();
        for (int i = 0; i < runCount; i++) {
            BidiRun run = bidi.getVisualRun(i);
            runs.addAll(source.substring(run.getStart(), run.getLength(), run.isOddRun()));
        }
        return FormattedCharSequence.composite(runs);
    }
}

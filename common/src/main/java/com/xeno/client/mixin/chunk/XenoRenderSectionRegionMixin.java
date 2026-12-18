package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.chunk.XenoRenderSectionRegionLifecycle;
import com.xeno.client.common.render.chunk.XenoSectionCopyLifecycleExtension;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCopy;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(RenderSectionRegion.class)
public abstract class XenoRenderSectionRegionMixin implements XenoRenderSectionRegionLifecycle {
    @Shadow @Final private SectionCopy[] sections;

    @Unique
    private boolean xeno$released;

    @Override
    public void xeno$releaseSections() {
        if (this.xeno$released) {
            return;
        }
        this.xeno$released = true;
        SectionCopy[] copies = this.sections;
        for (int i = 0; i < copies.length; i++) {
            SectionCopy copy = copies[i];
            if (copy != null) {
                ((XenoSectionCopyLifecycleExtension) copy).xeno$release();
            }
        }
    }
}

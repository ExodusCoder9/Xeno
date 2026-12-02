package com.xeno.client.mixin;

import com.xeno.client.common.render.culling.XenoViewAreaExtension;
import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ViewArea.class)
public abstract class XenoViewAreaMixin implements XenoViewAreaExtension {
    @Shadow
    @Final
    private RotatingSectionStorage<SectionRenderDispatcher.RenderSection> sections;

    @Override
    public RotatingSectionStorage<SectionRenderDispatcher.RenderSection> xeno$getSections() {
        return this.sections;
    }
}

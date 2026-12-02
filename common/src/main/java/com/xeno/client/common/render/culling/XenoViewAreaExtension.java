package com.xeno.client.common.render.culling;

import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

public interface XenoViewAreaExtension {
    RotatingSectionStorage<SectionRenderDispatcher.RenderSection> xeno$getSections();
}

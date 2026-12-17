package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.chunk.XenoSectionStagingCoordinator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$ResortTransparencyTask")
public abstract class XenoResortTransparencyTaskMixin {
    @Redirect(
        method = "doTask",
        at = @At(value = "INVOKE", target = "Ljava/lang/Thread;onSpinWait()V")
    )
    private void xeno$onSpinWait() {
        XenoSectionStagingCoordinator.awaitSpace();
    }
}

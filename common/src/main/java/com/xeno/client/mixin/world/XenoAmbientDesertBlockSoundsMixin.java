package com.xeno.client.mixin.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.sounds.AmbientDesertBlockSoundsPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AmbientDesertBlockSoundsPlayer.class)
public abstract class XenoAmbientDesertBlockSoundsMixin {

    @Unique
    private static final ThreadLocal<BlockPos.MutableBlockPos> XENO$ABOVE_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Redirect(
            method = "playAmbientSandSounds",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;")
    )
    private static BlockPos xeno$reuseAbovePos(BlockPos pos) {
        return XENO$ABOVE_POS.get().setWithOffset(pos, Direction.UP);
    }
}

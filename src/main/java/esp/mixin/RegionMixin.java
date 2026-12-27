package esp.mixin;

import esp.XRay;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSectionRegion.class)
public class RegionMixin {
    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void xray(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        var visible = XRay.visible;
        if (visible != null && !visible.contains(cir.getReturnValue().getBlock()))
            cir.setReturnValue(Blocks.AIR.defaultBlockState());
    }
}

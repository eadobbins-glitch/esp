package esp.mixin;

import esp.FreeCam;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class TurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void freecam(double dx, double dy, CallbackInfo ci) {
        if (FreeCam.active && (Object) this instanceof LocalPlayer) {
            FreeCam.look(dx, dy);
            ci.cancel();
        }
    }
}

package esp;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class FreeCam {
    public static boolean active;
    public static float yaw, pitch;
    static float speed = 0.6f;
    private static Vec3 pos = Vec3.ZERO, last = Vec3.ZERO;

    static void toggle(Minecraft mc) {
        if (active) { active = false; return; }
        if (mc.player == null || !BlockEsp.allowed(mc)) return;
        pos = last = mc.player.getEyePosition();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        active = true;
    }

    public static Vec3 position(float partial) { return last.lerp(pos, partial); }

    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
    }

    static void tick(Minecraft mc) {
        if (!active) return;
        last = pos;
        if (mc.gui.screen() != null) return;
        float forward = axis(mc.options.keyUp, mc.options.keyDown);
        float side = axis(mc.options.keyLeft, mc.options.keyRight);
        float up = axis(mc.options.keyJump, mc.options.keyShift);
        double sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw));
        double v = mc.options.keySprint.isDown() ? speed * 3 : speed;
        pos = pos.add((-sin * forward + cos * side) * v, up * v, (cos * forward + sin * side) * v);
    }

    private static float axis(KeyMapping plus, KeyMapping minus) {
        return (plus.isDown() ? 1 : 0) - (minus.isDown() ? 1 : 0);
    }

    /** Stops your body mining or placing while you look around. */
    static void blockClicks(Minecraft mc) {
        if (!active) return;
        for (KeyMapping k : new KeyMapping[] {mc.options.keyAttack, mc.options.keyUse}) {
            while (k.consumeClick()) {}
            k.setDown(false);
        }
    }
}

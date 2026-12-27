package esp;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class FreeCam {
    public static boolean active;
    public static float yaw, pitch;
    static float speed = 0.6f;
    private static Vec3 pos = Vec3.ZERO;

    private static long lastFrame;

    static void toggle(Minecraft mc) {
        if (active) { off(mc); return; }
        if (mc.player == null || !BlockEsp.allowed(mc)) return;
        pos = mc.player.getEyePosition();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        lastFrame = System.nanoTime();
        active = true;
        mc.levelExtractor.allChanged(); // rebuild so caves don't hide chunks
    }

    static void off(Minecraft mc) {
        if (!active) return;
        active = false;
        if (mc.level != null) mc.levelExtractor.allChanged();
    }

    static Vec3 current() { return pos; }

    /** Moves once per frame, so it is smooth at any FPS. */
    public static Vec3 position() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        double seconds = Math.min((now - lastFrame) / 1e9, 0.1);
        lastFrame = now;
        if (mc.gui.screen() != null) return pos;
        float forward = axis(mc.options.keyUp, mc.options.keyDown);
        float side = axis(mc.options.keyLeft, mc.options.keyRight);
        float up = axis(mc.options.keyJump, mc.options.keyShift);
        double sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw));
        double v = speed * 20 * seconds * (mc.options.keySprint.isDown() ? 3 : 1);
        pos = pos.add((-sin * forward + cos * side) * v, up * v, (cos * forward + sin * side) * v);
        return pos;
    }

    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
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

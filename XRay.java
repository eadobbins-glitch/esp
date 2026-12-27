package esp;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;

public class XRay {
    static final Set<Block> TARGETS = new HashSet<>();
    /** Read by the chunk-building threads. null means X-ray is off. */
    public static volatile Set<Block> visible;
    private static boolean gaveNightVision;

    static void addDefaults() {
        for (Block b : BuiltInRegistries.BLOCK) {
            String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
            if (id.endsWith("_ore") || id.equals("ancient_debris")) TARGETS.add(b);
        }
    }

    static void toggle(Minecraft mc) {
        if (visible != null) off(mc);
        else if (mc.level != null && BlockEsp.allowed(mc)) apply(mc);
    }

    static void apply(Minecraft mc) {
        visible = Set.copyOf(TARGETS);
        mc.levelExtractor.allChanged();
    }

    static void off(Minecraft mc) {
        if (visible == null) return;
        visible = null;
        if (gaveNightVision && mc.player != null) mc.player.removeEffect(MobEffects.NIGHT_VISION);
        gaveNightVision = false;
        if (mc.level != null) mc.levelExtractor.allChanged();
    }

    /** Client-side night vision so ores in the dark can be seen. */
    static void tick(Minecraft mc) {
        if (visible != null && (gaveNightVision || !mc.player.hasEffect(MobEffects.NIGHT_VISION))) {
            mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false));
            gaveNightVision = true;
        }
    }
}

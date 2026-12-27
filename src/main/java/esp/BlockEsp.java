package esp;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

public class BlockEsp implements ClientModInitializer {
    static final Set<Block> TARGETS = new HashSet<>();
    static boolean enabled = true;
    static int radius = 64;
    static KeyMapping xrayKey, camKey;

    private static final int[] COLORS = {0xFF00FFFF, 0xFFFF55FF, 0xFFFFFF00, 0xFF55FF55, 0xFFFF8800, 0xFFFF3333};
    private static final int MAX_BOXES = 1500;

    private record Hit(BlockPos pos, Block block) {}
    private static List<Hit> shown = new ArrayList<>();
    private static List<Hit> found = new ArrayList<>();
    private static final ArrayDeque<int[]> queue = new ArrayDeque<>();
    private static Object lastLevel;

    /** Only your own world, and not while it is opened to LAN. */
    static boolean allowed(Minecraft mc) {
        return mc.hasSingleplayerServer() && !mc.getSingleplayerServer().isPublished();
    }

    static void reset() {
        shown = new ArrayList<>();
        found = new ArrayList<>();
        queue.clear();
    }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("blockesp", "main"));
        KeyMapping menuKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.blockesp.menu", InputConstants.KEY_B, category));

        xrayKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.blockesp.xray", InputConstants.KEY_H, category));
        camKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.blockesp.freecam", InputConstants.KEY_N, category));
        XRay.addDefaults();
        ClientTickEvents.START_CLIENT_TICK.register(FreeCam::blockClicks);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.consumeClick()) {
                if (allowed(mc)) mc.gui.setScreen(new BlockMenu());
            }
            while (xrayKey.consumeClick()) XRay.toggle(mc);
            while (camKey.consumeClick()) FreeCam.toggle(mc);
            if (mc.level != lastLevel) {
                XRay.off(mc);
                FreeCam.active = false;
                lastLevel = mc.level;
                reset();
            }
            if (mc.level == null || mc.player == null) return;
            if (!allowed(mc)) { XRay.off(mc); FreeCam.active = false; return; }
            XRay.tick(mc);
            FreeCam.tick(mc);
            if ( !enabled || TARGETS.isEmpty()) return;
            scan(mc);
            draw(mc);
        });
    }

    private static void scan(Minecraft mc) {
        BlockPos me = mc.player.blockPosition();
        if (queue.isEmpty()) {
            int r = (radius >> 4) + 1;
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    queue.add(new int[] {(me.getX() >> 4) + x, (me.getZ() >> 4) + z});
        }
        // A few chunks per tick so the game doesn't stutter.
        for (int n = 0; n < 6 && !queue.isEmpty(); n++) {
            int[] c = queue.poll();
            LevelChunk chunk = mc.level.getChunkSource().getChunkNow(c[0], c[1]);
            if (chunk == null) continue;
            LevelChunkSection[] sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                LevelChunkSection s = sections[i];
                if (!s.maybeHas(state -> TARGETS.contains(state.getBlock()))) continue;
                int baseY = SectionPos.sectionToBlockCoord(mc.level.getSectionYFromSectionIndex(i));
                for (int x = 0; x < 16; x++)
                    for (int y = 0; y < 16; y++)
                        for (int z = 0; z < 16; z++) {
                            Block b = s.getBlockState(x, y, z).getBlock();
                            if (!TARGETS.contains(b)) continue;
                            BlockPos p = new BlockPos((c[0] << 4) + x, baseY + y, (c[1] << 4) + z);
                            if (p.distSqr(me) <= (double) radius * radius) found.add(new Hit(p, b));
                        }
            }
        }
        if (queue.isEmpty()) {
            found.sort(Comparator.comparingDouble(h -> h.pos().distSqr(me)));
            shown = new ArrayList<>(found.subList(0, Math.min(found.size(), MAX_BOXES)));
            found = new ArrayList<>();
        }
    }

    private static void draw(Minecraft mc) {
        try (var ignored = mc.collectPerTickGizmos()) {
            for (Hit h : shown) {
                if (!mc.level.getBlockState(h.pos()).is(h.block())) continue; // mined since the scan
                int color = COLORS[Math.floorMod(h.block().getDescriptionId().hashCode(), COLORS.length)];
                Gizmos.cuboid(h.pos(), GizmoStyle.stroke(color)).setAlwaysOnTop();
            }
        }
    }
}

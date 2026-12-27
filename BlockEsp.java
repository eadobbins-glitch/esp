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
import net.minecraft.core.registries.BuiltInRegistries;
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
    private static final int MAX_BOXES = 4000;

    private record Hit(BlockPos pos, Block block) {}
    private static List<Hit> shown = new ArrayList<>();
    private static final Map<Long, List<Hit>> cache = new HashMap<>();
    private static final ArrayDeque<int[]> queue = new ArrayDeque<>();
    private static Set<Block> wanted = Set.of();
    private static int ticks;
    private static Object lastLevel;

    /** Only your own world, and not while it is opened to LAN. */
    static boolean allowed(Minecraft mc) {
        return mc.hasSingleplayerServer() && !mc.getSingleplayerServer().isPublished();
    }

    static void reset() {
        shown = new ArrayList<>();
        cache.clear();
        queue.clear();
        wanted = expand(TARGETS);
        ticks = 0;
    }

    /** Picking an ore also finds its deepslate and nether versions. */
    private static Set<Block> expand(Set<Block> picked) {
        Set<String> names = new HashSet<>();
        for (Block b : picked) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(b);
            String path = id.getPath();
            names.add(id.toString());
            if (!path.endsWith("_ore")) continue;
            String base = path.replaceFirst("^(deepslate|nether)_", "");
            for (String prefix : new String[] {"", "deepslate_", "nether_"})
                names.add(id.getNamespace() + ":" + prefix + base);
        }
        Set<Block> out = new HashSet<>();
        for (Block b : BuiltInRegistries.BLOCK)
            if (names.contains(BuiltInRegistries.BLOCK.getKey(b).toString())) out.add(b);
        return out;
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
                FreeCam.off(mc);
                lastLevel = mc.level;
                reset();
            }
            if (mc.level == null || mc.player == null) return;
            if (!allowed(mc)) { XRay.off(mc); FreeCam.off(mc); return; }
            XRay.tick(mc);
            if ( !enabled || TARGETS.isEmpty()) return;
            scan(mc);
            draw(mc);
        });
    }

    private static void scan(Minecraft mc) {
        BlockPos me = FreeCam.active ? BlockPos.containing(FreeCam.current()) : mc.player.blockPosition();
        if (queue.isEmpty()) {
            int r = (radius >> 4) + 1;
            int cx = me.getX() >> 4, cz = me.getZ() >> 4;
            List<int[]> order = new ArrayList<>();
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    order.add(new int[] {cx + x, cz + z});
            order.sort(Comparator.comparingInt(c -> (c[0] - cx) * (c[0] - cx) + (c[1] - cz) * (c[1] - cz)));
            queue.addAll(order);
        }
        // Nearest chunks first, for up to 4 ms per tick.
        long stop = System.nanoTime() + 4_000_000L;
        while (!queue.isEmpty() && System.nanoTime() < stop) {
            int[] c = queue.poll();
            long key = ((long) c[0] << 32) | (c[1] & 0xFFFFFFFFL);
            LevelChunk chunk = mc.level.getChunkSource().getChunkNow(c[0], c[1]);
            if (chunk == null) { cache.remove(key); continue; }
            List<Hit> hits = new ArrayList<>();
            LevelChunkSection[] sections = chunk.getSections();
            for (int i = 0; i < sections.length && hits.size() < MAX_BOXES; i++) {
                LevelChunkSection s = sections[i];
                if (!s.maybeHas(state -> wanted.contains(state.getBlock()))) continue;
                int baseY = SectionPos.sectionToBlockCoord(mc.level.getSectionYFromSectionIndex(i));
                for (int x = 0; x < 16; x++)
                    for (int y = 0; y < 16; y++)
                        for (int z = 0; z < 16; z++) {
                            Block b = s.getBlockState(x, y, z).getBlock();
                            if (wanted.contains(b))
                                hits.add(new Hit(new BlockPos((c[0] << 4) + x, baseY + y, (c[1] << 4) + z), b));
                        }
            }
            cache.put(key, hits);
        }
        // Refresh the boxes twice a second.
        if (ticks++ % 10 == 0) {
            double max = (double) radius * radius;
            List<Hit> near = new ArrayList<>();
            for (List<Hit> hits : cache.values())
                for (Hit h : hits)
                    if (h.pos().distSqr(me) <= max) near.add(h);
            near.sort(Comparator.comparingDouble(h -> h.pos().distSqr(me)));
            shown = new ArrayList<>(near.subList(0, Math.min(near.size(), MAX_BOXES)));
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

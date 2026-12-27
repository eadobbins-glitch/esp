package esp;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class BlockMenu extends Screen {
    private static final int ROWS = 6;
    private final List<Block> matches = new ArrayList<>();
    private final Button[] rows = new Button[ROWS];
    private String query = "";
    private int page;

    public BlockMenu() {
        super(Component.literal("Block ESP - click blocks to select"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 110;
        EditBox search = new EditBox(font, x, 24, 220, 18, Component.literal("Search"));
        search.setValue(query);
        search.setResponder(text -> { query = text; page = 0; refresh(); });
        addRenderableWidget(search);
        setInitialFocus(search);

        for (int i = 0; i < ROWS; i++) {
            int row = i;
            rows[i] = addRenderableWidget(Button.builder(Component.empty(), b -> toggle(row))
                    .bounds(x, 46 + i * 21, 220, 20).build());
        }
        int y = 46 + ROWS * 21 + 4;
        addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> turn(-1)).bounds(x, y, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Next >"), b -> turn(1)).bounds(x + 112, y, 108, 20).build());
        addRenderableWidget(Button.builder(onOff(), b -> {
            BlockEsp.enabled = !BlockEsp.enabled;
            b.setMessage(onOff());
        }).bounds(x, y + 22, 108, 20).build());
        addRenderableWidget(Button.builder(range(), b -> {
            BlockEsp.radius = BlockEsp.radius >= 128 ? 32 : BlockEsp.radius + 32;
            BlockEsp.reset();
            b.setMessage(range());
        }).bounds(x + 112, y + 22, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Clear selection"), b -> {
            BlockEsp.TARGETS.clear();
            BlockEsp.reset();
            refresh();
        }).bounds(x, y + 44, 220, 20).build());
        refresh();
    }

    private static Component onOff() { return Component.literal("ESP: " + (BlockEsp.enabled ? "ON" : "OFF")); }
    private static Component range() { return Component.literal("Range: " + BlockEsp.radius); }

    private void refresh() {
        String q = query.toLowerCase(Locale.ROOT).trim();
        matches.clear();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b == Blocks.AIR || b == Blocks.CAVE_AIR || b == Blocks.VOID_AIR) continue;
            String id = BuiltInRegistries.BLOCK.getKey(b).toString();
            if (id.contains(q.replace(' ', '_')) || b.getName().getString().toLowerCase(Locale.ROOT).contains(q))
                matches.add(b);
        }
        // Selected blocks first.
        matches.sort(Comparator.comparing((Block b) -> !BlockEsp.TARGETS.contains(b)));
        show();
    }

    private void show() {
        for (int i = 0; i < ROWS; i++) {
            int index = page * ROWS + i;
            rows[i].visible = index < matches.size();
            if (!rows[i].visible) continue;
            Block b = matches.get(index);
            String mark = BlockEsp.TARGETS.contains(b) ? "[X] " : "[ ] ";
            rows[i].setMessage(Component.literal(mark).append(b.getName()));
        }
    }

    private void toggle(int row) {
        int index = page * ROWS + row;
        if (index >= matches.size()) return;
        Block b = matches.get(index);
        if (!BlockEsp.TARGETS.remove(b)) BlockEsp.TARGETS.add(b);
        BlockEsp.reset();
        show();
    }

    private void turn(int by) {
        int last = Math.max(0, (matches.size() - 1) / ROWS);
        page = Math.max(0, Math.min(last, page + by));
        show();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

package esp;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class BlockMenu extends Screen {
    private static final int ROWS = 5;
    private static final String[] TABS = {"ESP", "X-ray", "Free cam"};
    private static int tab;
    private final List<Block> matches = new ArrayList<>();
    private final Button[] rows = new Button[ROWS];
    private String query = "";
    private int page;
    private boolean binding, xrayDirty;

    public BlockMenu() {
        super(Component.literal("Block ESP"));
    }

    private Set<Block> selected() { return tab == 0 ? BlockEsp.TARGETS : XRay.TARGETS; }

    private KeyMapping key() { return tab == 1 ? BlockEsp.xrayKey : BlockEsp.camKey; }

    private Button add(String label, int x, int y, int w, Button.OnPress press) {
        return addRenderableWidget(Button.builder(Component.literal(label), press).bounds(x, y, w, 20).build());
    }

    private void redo() { clearWidgets(); init(); }

    @Override
    protected void init() {
        int x = width / 2 - 110;
        for (int i = 0; i < TABS.length; i++) {
            int t = i;
            add(TABS[i], x + i * 74, 20, 72, b -> {
                tab = t; page = 0; query = ""; binding = false; redo();
            }).active = tab != i;
        }
        if (tab == 2) {
            add("Free cam: " + (FreeCam.active ? "ON" : "OFF"), x, 46, 220, b -> {
                FreeCam.toggle(minecraft); redo();
            });
            add(keyLabel(), x, 68, 220, b -> { binding = true; b.setMessage(Component.literal("Press a key...")); });
            add("Speed: " + Math.round(FreeCam.speed / 0.3f), x, 90, 220, b -> {
                FreeCam.speed = FreeCam.speed > 1.4f ? 0.3f : FreeCam.speed + 0.3f; redo();
            });
            return;
        }
        EditBox search = new EditBox(font, x, 44, 220, 18, Component.literal("Search"));
        search.setValue(query);
        search.setResponder(text -> { query = text; page = 0; refresh(); });
        addRenderableWidget(search);
        setInitialFocus(search);

        for (int i = 0; i < ROWS; i++) {
            int row = i;
            rows[i] = add("", x, 65 + i * 21, 220, b -> toggle(row));
        }
        int y = 65 + ROWS * 21 + 2;
        add("< Prev", x, y, 108, b -> turn(-1));
        add("Next >", x + 112, y, 108, b -> turn(1));
        if (tab == 0) {
            add("ESP: " + (BlockEsp.enabled ? "ON" : "OFF"), x, y + 22, 108, b -> {
                BlockEsp.enabled = !BlockEsp.enabled; redo();
            });
            add("Range: " + BlockEsp.radius, x + 112, y + 22, 108, b -> {
                BlockEsp.radius = BlockEsp.radius >= 128 ? 32 : BlockEsp.radius + 32;
                BlockEsp.reset();
                redo();
            });
        } else {
            add("X-ray: " + (XRay.visible != null ? "ON" : "OFF"), x, y + 22, 108, b -> {
                XRay.toggle(minecraft); redo();
            });
            add(keyLabel(), x + 112, y + 22, 108, b -> { binding = true; b.setMessage(Component.literal("Press a key...")); });
        }
        add("Clear selection", x, y + 44, 220, b -> { selected().clear(); changed(); refresh(); });
        refresh();
    }

    private String keyLabel() { return "Key: " + key().getTranslatedKeyMessage().getString(); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!binding) return super.keyPressed(event);
        binding = false;
        if (!event.isEscape()) {
            key().setKey(InputConstants.getKey(event));
            KeyMapping.resetMapping();
            minecraft.options.save();
        }
        redo();
        return true;
    }

    private void changed() {
        if (tab == 0) BlockEsp.reset();
        else xrayDirty = true;
    }

    /** Rebuild the world once when the menu closes, not on every click. */
    @Override
    public void removed() {
        if (xrayDirty && XRay.visible != null) XRay.apply(minecraft);
        xrayDirty = false;
    }

    private void refresh() {
        String q = query.toLowerCase(Locale.ROOT).trim();
        matches.clear();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b == Blocks.AIR || b == Blocks.CAVE_AIR || b == Blocks.VOID_AIR) continue;
            String id = BuiltInRegistries.BLOCK.getKey(b).toString();
            if (id.contains(q.replace(' ', '_')) || b.getName().getString().toLowerCase(Locale.ROOT).contains(q))
                matches.add(b);
        }
        matches.sort(Comparator.comparing((Block b) -> !selected().contains(b)));
        show();
    }

    private void show() {
        for (int i = 0; i < ROWS; i++) {
            int index = page * ROWS + i;
            rows[i].visible = index < matches.size();
            if (!rows[i].visible) continue;
            Block b = matches.get(index);
            String mark = selected().contains(b) ? "[X] " : "[ ] ";
            rows[i].setMessage(Component.literal(mark).append(b.getName()));
        }
    }

    private void toggle(int row) {
        int index = page * ROWS + row;
        if (index >= matches.size()) return;
        Block b = matches.get(index);
        if (!selected().remove(b)) selected().add(b);
        changed();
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
        graphics.centeredText(font, title, width / 2, 7, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

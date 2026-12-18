package ru.he3hauka.toolvisuals.client.hud.layout;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.gui.input.GuiMovement;
import ru.he3hauka.toolvisuals.client.gui.input.MovementScreen;
import ru.he3hauka.toolvisuals.client.gui.layout.UiViewport;
import ru.he3hauka.toolvisuals.client.gui.module.VisualsButton;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.hud.ExtraHud;
import ru.he3hauka.toolvisuals.client.hud.HudFormats;
import ru.he3hauka.toolvisuals.client.hud.layout.resize.HudResize;
import ru.he3hauka.toolvisuals.client.hud.layout.resize.HudScale;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;

import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

public final class HudEditorScreen extends Screen implements MovementScreen {
    private static final int BAR = 638, HEIGHT = 54, DRAWER = 110, GAP = 5;
    private static final int MAIN = -3, FILTERS = -2, TABS = -1;
    private static final String[] EFFECTS = {"opacity","blur","outline","shadow","gradient","motion"};
    private record Control(VisualsButton button, int row, int x, int y, BooleanSupplier selected) {}

    private final Screen parent;
    final HudEdits edits = new HudEdits();
    private final List<Control> controls = new ArrayList<>();
    private boolean grid, moved, snap = true;
    public boolean samples = true;
    private HudFilter filter = HudFilter.ACTIVE;
    private int page;
    private boolean filtersOpen, settingsOpen;
    private HudElement selected, dragging;
    private float grabX, grabY, scale;
    private Map<HudElement, HudPlacement.Bounds> bounds = Map.of();
    private VisualsButton filterButton, spreadButton, undo, redo, fill, blur;
    private int toolbarX, toolbarY, drawerY, canvasWidth, canvasHeight;
    private boolean draggingToolbar, toolbarMoved;
    private long frame, messageUntil;
    private String message = "";

    public HudEditorScreen(Screen parent) {
        super(tr("editor"));
        this.parent = parent;
        edits.locked = ToolVisualsClient.CONFIG.hudLocks();
        edits.theme = ToolVisualsClient.CONFIG.hudTheme();
        edits.positions.putAll(ToolVisualsClient.CONFIG.hudPositions());
        edits.scales.putAll(ToolVisualsClient.CONFIG.hudScales());
        KeyMapping.releaseAll();
    }

    private static Component tr(String key, Object... args) {
        return UiI18n.tr("toolvisuals.hud." + key, args);
    }

    @Override protected void init() {
        saveToolbar();
        draggingToolbar = false;
        dragging = null;
        var viewport = new UiViewport(width, height, minecraft.getWindow().getGuiScale());
        scale = Math.min(viewport.scale, Math.min(width / (BAR + 16f), height / 300f));
        canvasWidth = (int)(width / scale);
        canvasHeight = (int)(height / scale);
        var position = ToolVisualsClient.CONFIG.hudEditorToolbar();
        toolbarX = Math.round(HudFormats.position(canvasWidth, BAR, position.x));
        toolbarY = Math.round(HudFormats.position(canvasHeight, HEIGHT, position.y));
        controls.clear();
        filterButton = main(10, 132, filter.key, CHIP, UiPaint.Icon.HUD, "filters_hint", () -> {
            filtersOpen = !filtersOpen;
            settingsOpen = false;
        }, () -> filtersOpen);
        spreadButton = main(147, 94, "spread", CHIP, null, "spread_hint", this::spread, null);
        main(246, 132, "settings", CHIP, UiPaint.Icon.SETTINGS, "", () -> {
            settingsOpen = !settingsOpen;
            filtersOpen = false;
        }, () -> settingsOpen);
        undo = main(383, 32, "undo", ICON, UiPaint.Icon.BACK, "undo", () -> restore(false), null);
        redo = main(420, 32, "redo", ICON, UiPaint.Icon.ARROW, "redo", () -> restore(true), null);
        main(457, 78, "cancel", GHOST, null, "", () -> minecraft.gui.setScreen(parent), null);
        main(540, 88, "done", PRIMARY, null, "", this::saveAndClose, null);

        for (var scope : HudFilter.values()) {
            int i = scope.ordinal();
            cell(FILTERS, i % 4, 4, 30 + 37 * (i / 4), scope.key, () -> {
                filter = scope;
                filterButton.setMessage(tr(scope.key));
                filtersOpen = false;
                edits.selection.clear();
                selected = dragging = null;
                bounds = Map.of();
            }, () -> filter == scope);
        }
        String[] tabs = {"layout","align","styles","effects_page"};
        for (int i = 0; i < tabs.length; i++) {
            int tab = i;
            cell(TABS, i, 4, 30, tabs[i], () -> page = tab, () -> page == tab);
        }
        cell(0, 0, 4, 67, "grid", () -> grid = !grid, () -> grid);
        cell(0, 1, 4, 67, "snap", () -> snap = !snap, () -> snap);
        cell(0, 2, 4, 67, "samples", () -> samples = !samples, () -> samples);
        cell(0, 3, 4, 67, "reset", () -> { edits.reset(); selected = null; }, null);
        for (var align : HudEdits.Align.values())
            cell(1, align.ordinal(), 6, 67, align.name().toLowerCase(java.util.Locale.ROOT),
                    () -> edits.align(align, bounds, width, height), null);
        for (var preset : HudStyle.Preset.values())
            cell(2, preset.ordinal(), 4, 67, preset.name().toLowerCase(java.util.Locale.ROOT),
                    () -> style(old -> HudStyle.of(preset)), () -> current().preset() == preset);
        for (int i = 0; i < EFFECTS.length; i++) {
            int option = i;
            var button = cell(3, i, 6, 67, EFFECTS[i], () -> style(old -> old.cycle(option)), () -> enabled(option));
            if (i == 0) fill = button;
            if (i == 1) blur = button;
        }
        positionToolbar();
        frame = System.nanoTime();
    }

    private void spread() {
        closeDrawer();
        var bar = new HudPlacement.Bounds(toolbarX * scale, toolbarY * scale, BAR * scale, HEIGHT * scale);
        var result = edits.spread(bounds, bar, width, height, 7 * scale);
        message = tr(result.name().toLowerCase(java.util.Locale.ROOT)).getString();
        messageUntil = System.nanoTime() + 2_500_000_000L;
    }

    private void closeDrawer() {
        filtersOpen = settingsOpen = false;
        positionToolbar();
    }

    private VisualsButton main(int x, int w, String key, VisualsButton.Kind kind, UiPaint.Icon icon,
                               String hint, Runnable action, BooleanSupplier on) {
        var b = addWidget(new VisualsButton(0, 0, w, 31, tr(key), kind, icon,
                hint.isEmpty() ? Component.empty() : tr(hint), action, on));
        controls.add(new Control(b, MAIN, x, 14, on));
        return b;
    }

    private VisualsButton cell(int row, int i, int count, int y, String key, Runnable action, BooleanSupplier on) {
        int span = BAR - 20 + GAP;
        int x = i * span / count;
        int w = (i + 1) * span / count - x - GAP;
        var b = addWidget(new VisualsButton(0, 0, w, 31, tr(key), row == TABS ? TAB : CHIP,
                null, Component.empty(), action, on));
        controls.add(new Control(b, row, 10 + x, y, on));
        return b;
    }

    private void positionToolbar() {
        drawerY = toolbarY >= DRAWER + GAP ? toolbarY - DRAWER - GAP : toolbarY + HEIGHT + GAP;
        for (var control : controls) {
            var b = control.button;
            b.setX(toolbarX + control.x);
            b.setY((control.row == MAIN ? toolbarY : drawerY) + control.y);
            b.visible = control.row == MAIN || (control.row == FILTERS && filtersOpen)
                    || (settingsOpen && (control.row == TABS || control.row == page));
            b.active = b.visible && (control.row != 1 || !edits.selection.isEmpty());
            if (!b.active && b.isFocused()) setFocused(null);
        }
        undo.active = edits.canUndo();
        redo.active = edits.canRedo();
        spreadButton.active = !bounds.isEmpty();
    }

    private boolean overTools(double x, double y) {
        return x >= toolbarX && x < toolbarX + BAR && (y >= toolbarY && y < toolbarY + HEIGHT
                || (settingsOpen || filtersOpen) && y >= drawerY && y < drawerY + DRAWER);
    }

    private void moveToolbar(float x, float y) {
        toolbarX = Math.round(Math.clamp(x, 0, canvasWidth - BAR));
        toolbarY = Math.round(Math.clamp(y, 0, canvasHeight - HEIGHT));
        toolbarMoved = true;
        positionToolbar();
    }

    private void saveToolbar() {
        if (!toolbarMoved) return;
        ToolVisualsClient.CONFIG.setHudEditorToolbar(HudPosition.fromPixels(toolbarX, toolbarY, canvasWidth, canvasHeight, BAR, HEIGHT));
        toolbarMoved = false;
    }

    private HudStyle current() { return selected==null ? edits.theme.base() : edits.theme.get(selected); }
    private boolean enabled(int option) {
        var style=current();
        return switch(option) {
            case 0 -> style.opacity()>0;
            case 1 -> style.blur()>0;
            case 2 -> style.bordered();
            case 3 -> style.shadow();
            case 4 -> style.gradient();
            default -> style.motion();
        };
    }
    private void style(java.util.function.UnaryOperator<HudStyle> change) {
        edits.checkpoint();
        edits.theme=edits.theme.edit(edits.selection,change);
    }
    private void restore(boolean redo) {
        dragging=null;
        messageUntil = 0;
        edits.restore(redo);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x70070810);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var config = ToolVisualsClient.CONFIG;
        var palette = new UiPalette(config.lightTheme() ? 1 : 0, config.menuAppearance().accent().color);
        long now = System.nanoTime();
        float dt = Math.clamp((now - frame) / 1_000_000_000f, 0, .1f);
        frame = now;
        if (grid) {
            int step = Math.max(2, Math.round(8 * scale));
            int color = dragging == null ? 0x05ffffff : 0x0bffffff;
            for (int x = 0; x < width; x += step) g.fill(x, 0, x + 1, height, color);
            for (int y = 0; y < height; y += step) g.fill(0, y, width, y + 1, color);
        }
        HudPlacement.drawPreview(g, filter);
        bounds = HudPlacement.bounds();
        edits.selection.retainAll(bounds.keySet());
        if (!edits.selection.contains(selected)) selected = edits.selection.stream().findFirst().orElse(null);
        if (dragging != null && !bounds.containsKey(dragging)) dragging = null;
        g.nextStratum();
        if (dragging != null && moved) {
            int gx = Math.round(edits.guideX), gy = Math.round(edits.guideY);
            if (gx >= 0) g.fill(Math.min(width-1,gx), 0, Math.min(width,gx+1), height, palette.accent);
            if (gy >= 0) g.fill(0, Math.min(height-1,gy), width, Math.min(height,gy+1), palette.accent);
        }

        float mouseX = mx / scale, mouseY = my / scale;
        var hovered = draggingToolbar || dragging != null || overTools(mouseX, mouseY)
                ? null : HudDragging.pick(bounds, value -> true, mx, my);
        for (var entry : bounds.entrySet()) {
            var element = entry.getKey();
            var box = entry.getValue();
            boolean chosen = edits.selection.contains(element);
            if (!chosen && element != hovered) continue;
            g.outline(Math.round(box.x) - 1, Math.round(box.y) - 1, Math.round(box.width) + 2, Math.round(box.height) + 2,
                    UiPaint.alpha(palette.accent, chosen ? 1 : .65f));
        }

        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        var focus = hovered != null ? hovered : selected;
        if (focus != null && !draggingToolbar && dragging == null) {
            var box = bounds.get(focus);
            String text = tr("element." + focus.id).getString();
            if (edits.locked.contains(focus)) text += " · " + tr("locked").getString();
            else if (focus == selected && HudScale.enabled(focus,config))
                text += " · " + Math.round(edits.scales.getOrDefault(focus,1d) * 100) + "%";
            if (!HudFilter.ACTIVE.shows(focus.module, config)) text += " · " + UiI18n.tr("toolvisuals.ui.off").getString();
            float y = box.y / scale - 23;
            if (y < 0) y = (box.y + box.height) / scale + 3;
            badge(g, text, box.x / scale, y, palette);
        }
        positionToolbar();
        boolean grip = mouseX >= toolbarX && mouseX < toolbarX + BAR && mouseY >= toolbarY && mouseY < toolbarY + 14;
        UiPaint.surface(g, toolbarX, toolbarY, BAR, HEIGHT, 12, palette.panel, palette.border, 1);
        UiPaint.rounded(g, toolbarX + BAR/2f - 18, toolbarY + 5, 36, 3, 1.5f,
                grip || draggingToolbar ? palette.accent : palette.border);
        if (settingsOpen || filtersOpen) {
            UiPaint.surface(g, toolbarX, drawerY, BAR, DRAWER, 12, palette.panel, palette.border, 1);
            String hint = filtersOpen ? tr("filters_hint").getString() : switch (page) {
                case 1 -> tr(selected == null ? "select_hint" : "align_hint").getString();
                case 2, 3 -> selected == null ? tr("scope_hint").getString() : edits.selection.size() > 1
                        ? tr("selected_count", edits.selection.size()).getString() : tr("element." + selected.id).getString();
                default -> tr("drag_hint").getString();
            };
            UiPaint.centered(g, UiPaint.fit(g, Component.literal(hint), BAR - 24, .73f),
                    toolbarX, drawerY + 2, BAR, 26, .73f, palette.muted, 1);
            if (settingsOpen && page == 3) {
                fill.setMessage(Component.literal(tr("opacity").getString() + " " + current().opacity() + "%"));
                blur.setMessage(Component.literal(tr("blur").getString() + " " + current().blur()));
            }
        }
        String tip = null;
        for (var control : controls) {
            var b = control.button;
            if (!b.visible) continue;
            b.frame(palette, 1, dt);
            b.extractRenderState(g, Math.round(mouseX), Math.round(mouseY), partial);
            if (control.selected != null && control.selected.getAsBoolean())
                UiPaint.rounded(g, b.getX() + b.getWidth()/2f - 9, b.getY() + 27, 18, 2, 1, palette.accent);
            if (b.showsHint() && b.active) tip = b.detail.getString();
        }
        if (!settingsOpen && !filtersOpen && !draggingToolbar && dragging == null) {
            if (bounds.isEmpty()) tip = tr("empty").getString();
            if (now < messageUntil) tip = message;
            if (tip != null) {
                float x = toolbarX + (BAR - UiPaint.textWidth(g, tip, .75f) - 16) / 2;
                badge(g, tip, x, toolbarY >= 26 ? toolbarY - 25 : toolbarY + HEIGHT + 5, palette);
            }
        }
        g.pose().popMatrix();
    }

    private void badge(GuiGraphicsExtractor g, String text, float x, float y, UiPalette palette) {
        float w = UiPaint.textWidth(g, text, .75f) + 16;
        x = Math.clamp(x, 2, Math.max(2, canvasWidth - w - 2));
        y = Math.clamp(y, 2, canvasHeight - 22);
        UiPaint.rounded(g, x, y, w, 20, 6, palette.panel);
        UiPaint.centered(g, text, x, y, w, 20, .75f, palette.text, 1);
    }

    private MouseButtonEvent adjusted(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        var local=adjusted(event);
        messageUntil = 0;
        if (overTools(local.x(), local.y())) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && local.y() >= toolbarY && local.y() < toolbarY + 14) {
                draggingToolbar = true;
                dragging = null;
                grabX = (float)local.x() - toolbarX;
                grabY = (float)local.y() - toolbarY;
                return true;
            }
            super.mouseClicked(local, twice);
            positionToolbar();
            return true;
        }
        if (filtersOpen) closeDrawer();
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        var element=HudDragging.pick(bounds,value->true,event.x(),event.y());
        if(element!=null){
            if(Minecraft.getInstance().hasShiftDown()) {
                if(!edits.selection.add(element)) {
                    edits.selection.remove(element);
                    selected=edits.selection.stream().findFirst().orElse(null);
                    return true;
                }
            } else if(!edits.selection.contains(element)) {
                edits.selection.clear();
                edits.selection.add(element);
            }
            selected=element;
            if (edits.locked.contains(element)) { dragging=null; return true; }
            dragging=element;
            edits.start(bounds);
            moved=false;
            grabX=(float)event.x(); grabY=(float)event.y();
            return true;
        }
        edits.selection.clear(); selected=null; return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if(draggingToolbar){var local=adjusted(event);moveToolbar((float)local.x()-grabX,(float)local.y()-grabY);return true;}
        if(dragging==null) return false;
        if(!moved) { closeDrawer(); edits.checkpoint(); moved=true; }
        edits.move((float)event.x()-grabX,(float)event.y()-grabY,width,height,snap?8*scale:0,bounds);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if(draggingToolbar){draggingToolbar=false;saveToolbar();return true;}
        if (dragging != null) { dragging = null; return true; }
        return super.mouseReleased(adjusted(event));
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        float localX=(float)(x/scale),localY=(float)(y/scale);
        if(overTools(localX,localY))return super.mouseScrolled(x/scale,y/scale,horizontal,vertical);
        if(selected==null||edits.locked.contains(selected)||!bounds.containsKey(selected)||!HudScale.enabled(selected,ToolVisualsClient.CONFIG)||vertical==0||!Double.isFinite(vertical))return false;
        var box=bounds.get(selected);
        if(edits.selection.size()!=1)return false;
        if(dragging==selected)box=HudResize.positioned(box,edits.positions.get(selected),width,height);
        if(!box.contains(x,y))return false;
        var change=HudResize.change(selected,box,edits.scales.getOrDefault(selected,1d),vertical,width,height,0);
        if(change!=null){
            edits.checkpoint();
            edits.scales.put(selected,change.scale());edits.positions.put(selected,change.position());
            HudPlacement.updateBounds(selected,change.bounds());bounds=HudPlacement.bounds();
            if(dragging==selected){edits.start(bounds);moved=false;grabX=(float)x;grabY=(float)y;}
        }
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE || ToolVisualsClient.openMenuKey.matches(event)) { saveAndClose(); return true; }
        if(event.hasControlDown() && (event.key()==InputConstants.KEY_Z || event.key()==InputConstants.KEY_Y)) {
            restore(event.key()==InputConstants.KEY_Y); return true;
        }
        if (GuiMovement.movementKey(minecraft.options,event)) return true;
        if (selected!=null && dragging==null) {
            float step = snap ? 8 * scale : scale;
            float dx=0,dy=0;
            switch(event.key()) {
                case InputConstants.KEY_LEFT -> dx=-step;
                case InputConstants.KEY_RIGHT -> dx=step;
                case InputConstants.KEY_UP -> dy=-step;
                case InputConstants.KEY_DOWN -> dy=step;
                default -> { return super.keyPressed(event); }
            }
            if(edits.start(bounds)) {
                edits.checkpoint();
                edits.move(dx,dy,width,height,0,bounds);
            }
            return true;
        }
        return super.keyPressed(event);
    }
    private void saveAndClose() { ToolVisualsClient.CONFIG.applyHudLayout(edits.positions,edits.scales,edits.resetDefaults,edits.theme); minecraft.gui.setScreen(parent); }
    @Override public void onClose() { saveAndClose(); }
    @Override public void removed() { saveToolbar();super.removed(); ExtraHud.reset(); }
}

package ru.he3hauka.toolvisuals.client.config;

public record MenuAppearance(Layout layout, Opening opening, Density density, Accent accent, boolean translucent,
                             boolean activeStripe, Alignment alignment, Boolean glass) {
    public MenuAppearance(Layout layout, Opening opening, Density density, Accent accent, boolean translucent,
                          boolean activeStripe, Alignment alignment) {
        this(layout, opening, density, accent, translucent, activeStripe, alignment, true);
    }

    public enum Alignment { LEFT, RIGHT, FREE }
    public enum Layout { NEW, OLD }
    public enum Opening { SLIDE, FADE, INSTANT }
    public enum Density { GRID, LIST }
    public enum Accent {
        DEFAULT(0), BLUE(0xff74a8ff), MINT(0xff59d5ba), ROSE(0xffee90ae), GOLD(0xffeac171);

        public final int color;

        Accent(int color) {
            this.color = color;
        }
    }

    public static final MenuAppearance DEFAULT = new MenuAppearance(Layout.NEW, Opening.SLIDE, Density.GRID, Accent.DEFAULT, false, false, Alignment.LEFT);

    public MenuAppearance {
        if (glass == null) glass = true;
        if (alignment == null) alignment = Alignment.LEFT;
        if (layout == null) layout = Layout.NEW;
        if (opening == null) opening = Opening.SLIDE;
        if (density == null) density = Density.GRID;
        if (accent == null) accent = Accent.DEFAULT;
    }
}

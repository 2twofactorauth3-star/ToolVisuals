package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.Map;
import java.util.function.UnaryOperator;

/** Immutable so a config snapshot and the editor may share unmodified styles. */
public record HudStyle(Preset preset, int opacity, int blur, boolean bordered, boolean shadow,
                       boolean gradient, boolean motion) {
    public enum Preset { CLASSIC, MINIMAL, PVP, GLASS }
    public static final HudStyle CLASSIC = new HudStyle(Preset.CLASSIC,100,0,false,false,false,false);

    public HudStyle {
        if (preset == null) preset = Preset.CLASSIC;
        opacity = Math.clamp(opacity,0,100);
        blur = Math.clamp(blur,0,3);
    }

    public static HudStyle of(Preset preset) {
        return switch (preset) {
            case CLASSIC -> CLASSIC;
            case MINIMAL -> new HudStyle(preset,65,0,false,false,false,true);
            case PVP -> new HudStyle(preset,95,0,true,true,false,true);
            case GLASS -> new HudStyle(preset,60,2,true,true,true,true);
        };
    }

    public HudStyle cycle(int option) {
        return switch (option) {
            case 0 -> new HudStyle(preset,opacity>=100?0:Math.min(100,opacity+10),blur,bordered,shadow,gradient,motion);
            case 1 -> new HudStyle(preset,opacity,(blur+1)%4,bordered,shadow,gradient,motion);
            case 2 -> new HudStyle(preset,opacity,blur,!bordered,shadow,gradient,motion);
            case 3 -> new HudStyle(preset,opacity,blur,bordered,!shadow,gradient,motion);
            case 4 -> new HudStyle(preset,opacity,blur,bordered,shadow,!gradient,motion);
            case 5 -> new HudStyle(preset,opacity,blur,bordered,shadow,gradient,!motion);
            default -> throw new IllegalArgumentException();
        };
    }

    public record Theme(HudStyle base, Map<String,HudStyle> overrides) {
        public static final Theme DEFAULT = new Theme(CLASSIC,Map.of());
        public Theme {
            if (base == null) base = CLASSIC;
            var valid = new java.util.LinkedHashMap<String,HudStyle>();
            if (overrides != null) for (var element : HudElement.values()) {
                var value = overrides.get(element.id);
                if (value != null && !value.equals(base)) valid.put(element.id,value);
            }
            overrides = Map.copyOf(valid);
        }

        public HudStyle get(HudElement element) { return overrides.getOrDefault(element.id,base); }

        public Theme edit(java.util.Set<HudElement> selection, UnaryOperator<HudStyle> change) {
            if (selection.isEmpty()) return new Theme(change.apply(base),Map.of());
            var next = new java.util.HashMap<>(overrides);
            for (var element : selection) next.put(element.id,change.apply(get(element)));
            return new Theme(base,next);
        }
    }
}

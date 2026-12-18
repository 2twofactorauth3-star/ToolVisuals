package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement.Bounds;

/** Editor-local transactions. Geometry here is always in scaled GUI coordinates. */
final class HudEdits {
    final Map<HudElement,HudPosition> positions = new EnumMap<>(HudElement.class);
    final Map<HudElement,Double> scales = new EnumMap<>(HudElement.class);
    final Set<HudElement> selection = EnumSet.noneOf(HudElement.class);
    Set<HudElement> locked = Set.of();
    HudStyle.Theme theme;
    boolean resetDefaults;
    private record State(Map<HudElement,HudPosition> positions, Map<HudElement,Double> scales,
                         HudStyle.Theme theme, boolean reset) {}
    private final ArrayDeque<State> past = new ArrayDeque<>(), future = new ArrayDeque<>();
    private State state() { return new State(Map.copyOf(positions),Map.copyOf(scales),theme,resetDefaults); }
    boolean canUndo() { return !past.isEmpty(); }
    boolean canRedo() { return !future.isEmpty(); }

    enum Result { MOVED, CLEAR, FULL }
    Result spread(Map<HudElement,Bounds> boxes, Bounds toolbar, int width, int height, float gap) {
        var changes = HudArrange.spread(boxes, toolbar, width, height, gap, locked);
        if (changes == null) return Result.FULL;
        if (changes.isEmpty()) return Result.CLEAR;
        checkpoint();
        positions.putAll(changes);
        return Result.MOVED;
    }

    void checkpoint() {
        if (past.size() == 64) past.removeFirst();
        past.addLast(state());
        future.clear();
    }
    void restore(boolean redo) {
        var from = redo ? future : past;
        if (from.isEmpty()) return;
        (redo ? past : future).addLast(state());
        var s = from.removeLast();
        positions.clear(); positions.putAll(s.positions);
        scales.clear(); scales.putAll(s.scales);
        theme = s.theme; resetDefaults = s.reset;
    }
    void reset() {
        checkpoint();
        positions.keySet().retainAll(locked); scales.keySet().retainAll(locked); selection.clear();
        theme = HudStyle.Theme.DEFAULT;
        resetDefaults = true;
    }

    enum Align { LEFT, CENTER, RIGHT, TOP, MIDDLE, BOTTOM }
    private Map<HudElement,Bounds> origin = Map.of();
    private Bounds group;
    float guideX = -1, guideY = -1;

    boolean start(Map<HudElement,Bounds> boxes) {
        var items = new EnumMap<HudElement,Bounds>(HudElement.class);
        float left = Float.MAX_VALUE, top = left, right = 0, bottom = 0;
        for (var e : selection) {
            if (locked.contains(e)) continue;
            var b = boxes.get(e);
            if (b == null) continue;
            items.put(e,b);
            left = Math.min(left,b.x); top = Math.min(top,b.y);
            right = Math.max(right,b.x+b.width); bottom = Math.max(bottom,b.y+b.height);
        }
        group = new Bounds(left,top,right-left,bottom-top);
        origin = items;
        return !items.isEmpty();
    }

    void align(Align align, Map<HudElement,Bounds> boxes, int w, int h) {
        if (!start(boxes)) return;
        checkpoint();
        var area = origin.size()==1 ? new Bounds(0,0,w,h) : group;
        origin.forEach((element,b) -> {
            float x=b.x, y=b.y;
            switch (align) {
                case LEFT -> x=area.x;
                case CENTER -> x=area.x+(area.width-b.width)/2;
                case RIGHT -> x=area.x+area.width-b.width;
                case TOP -> y=area.y;
                case MIDDLE -> y=area.y+(area.height-b.height)/2;
                case BOTTOM -> y=area.y+area.height-b.height;
            }
            positions.put(element,HudPosition.fromPixels(x,y,w,h,b.width,b.height));
        });
    }

    private float snapAxis(boolean horizontal, float value, float size, float limit, float grid,
                           Map<HudElement,Bounds> boxes) {
        float nearest = grid*.55f, offset = 0, guide = -1;
        for (int i=0;i<3;i++) {
            float anchor = value + size*i/2;
            float target = limit*i/2;
            if (Math.abs(target-anchor)<nearest) {
                offset=target-anchor; nearest=Math.abs(offset); guide=target;
            }
            for (var entry : boxes.entrySet()) {
                if (origin.containsKey(entry.getKey())) continue;
                var b = entry.getValue();
                for (int j=0;j<3;j++) {
                    if ((i==1)!=(j==1)) continue;
                    target = horizontal ? b.x+b.width*j/2 : b.y+b.height*j/2;
                    if (Math.abs(target-anchor)<nearest) {
                        offset=target-anchor; nearest=Math.abs(offset); guide=target;
                    }
                }
            }
        }
        if (horizontal) guideX=guide; else guideY=guide;
        return guide<0 ? Math.round(value/grid)*grid : value+offset;
    }

    void move(float dx,float dy,int w,int h,float grid,Map<HudElement,Bounds> boxes) {
        float x=group.x+dx, y=group.y+dy;
        guideX=guideY=-1;
        if (grid>0) {
            x=snapAxis(true,x,group.width,w,grid,boxes);
            y=snapAxis(false,y,group.height,h,grid,boxes);
        }
        float tx=Math.clamp(x,0,Math.max(0,w-group.width))-group.x;
        float ty=Math.clamp(y,0,Math.max(0,h-group.height))-group.y;
        origin.forEach((e,b)->positions.put(e,HudPosition.fromPixels(b.x+tx,b.y+ty,w,h,b.width,b.height)));
    }
}

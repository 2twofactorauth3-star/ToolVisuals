package ru.he3hauka.toolvisuals.client.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.animation.EffectTime;
import ru.he3hauka.toolvisuals.client.effects.EffectBudget;
import ru.he3hauka.toolvisuals.client.effects.WorldEffects;
import ru.he3hauka.toolvisuals.client.effects.render.EffectRenderer;
import ru.he3hauka.toolvisuals.client.hud.agents.HudAgents;
import ru.he3hauka.toolvisuals.client.hud.target.VisualTarget;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.Diagnostics;
import ru.he3hauka.toolvisuals.client.optimization.geometry.LineMesh;
import ru.he3hauka.toolvisuals.client.optimization.geometry.UnitCircle;
import ru.he3hauka.toolvisuals.client.pvp.ShieldStatus;
import ru.he3hauka.toolvisuals.client.pvp.SmartAim;
import ru.he3hauka.toolvisuals.client.pvp.ReachGuide;
import ru.he3hauka.toolvisuals.client.render.blockoverlay.BlockOverlay;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.waypoint.WorldLabels;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class VisualWorld {
    private static final int SEGMENTS = 64;
    private static final List<Bubble> BUBBLES = new ArrayList<>();
    private static volatile Frame frame = new Frame(LineMesh.Snapshot.EMPTY, null);
    private static ClientLevel level;
    static final Vec3 RIGHT = new Vec3(1, 0, 0), FORWARD = new Vec3(0, 0, 1);

    private static final LineMesh STROKES=new LineMesh();
    private static final class Hat {
        public final Vec3 center;
        public final float radius, height;
        public final int color;
        Hat(Vec3 center, float radius, float height, int color) { this.center = center; this.radius = radius; this.height = height; this.color = color; }
    }
    private static final class Frame {
        public final LineMesh.Snapshot strokes;
        public final Hat hat;
        Frame(LineMesh.Snapshot strokes, Hat hat) { this.strokes = strokes; this.hat = hat; }
    }
    private static final class Bubble {
        public final Vec3 center;
        public final long started;
        public final int duration, color;
        public final float radius;
        Bubble(Vec3 center, long started, int duration, int color, float radius) {
            this.center = center; this.started = started; this.duration = duration; this.color = color; this.radius = radius;
        }
    }

    public static void tick(Minecraft client) {
        SmartAim.tick(client);
        ShieldStatus.tick(client);
        if (level != client.level || client.player == null) {
            if (level != client.level) HudAgents.clear();
            level = client.level; BUBBLES.clear(); frame = new Frame(LineMesh.Snapshot.EMPTY, null);
        }
        if (level != null) BUBBLES.removeIf(bubble -> level.getGameTime() - bubble.started > bubble.duration);
        if (!ToolVisualsClient.CONFIG.active(HIT_BUBBLES)) BUBBLES.clear();
        int limit = EffectBudget.limit(OPT_MAX_BUBBLES, 24);
        while (BUBBLES.size() > limit) BUBBLES.removeFirst();
    }

    public static void hit(LivingEntity entity) {
        var config = ToolVisualsClient.CONFIG;
        if (!config.active(HIT_BUBBLES) || level == null || entity.level() != level) return;
        if (BUBBLES.size() >= EffectBudget.limit(OPT_MAX_BUBBLES, 24)) BUBBLES.removeFirst();
        BUBBLES.add(new Bubble(entity.position().add(0, entity.getBbHeight() * .55, 0), level.getGameTime(),
                (int)config.value(BUBBLE_DURATION), config.color(BUBBLE_COLOR), config.number(BUBBLE_RADIUS)));
    }

     
    public static void extract(LevelRenderState state) {
        long started=Diagnostics.start(Diagnostics.Section.WORLD_EXTRACT);
        try{extractFrame(state);}finally{Diagnostics.end(Diagnostics.Section.WORLD_EXTRACT,started);}
    }
    private static void extractFrame(LevelRenderState state) {
        WorldLabels.extract(state);
        SmartAim.extract(state);
        WorldEffects.extract(state);
        var client = Minecraft.getInstance();
        var config = ToolVisualsClient.CONFIG;
        if (client.player == null || client.level == null || client.level != level) {
            BlockOverlay.clear();
            frame = new Frame(LineMesh.Snapshot.EMPTY, null); return;
        }
        float partial = state.worldPartialTicks;
        double time = EffectTime.at(state.gameTime, partial);
        var strokes=STROKES;strokes.clear();
        BlockOverlay.extract(strokes);
        WorldGuides.extract(client, strokes, partial);
        ReachGuide.extract(client, strokes, partial);
        var target = VisualTarget.current();
        if (config.active(TARGET_ESP) && target != null && !NoRender.hidesEntity(target)) {
            Vec3 pos = target.getPosition(partial);
            double radius = target.getBbWidth() * .65 + .12;
            double h = target.getBbHeight();
            double phase = time * .1 * config.number(TARGET_SPEED);
            float width = config.number(TARGET_LINE_WIDTH);
            int color = config.color(TARGET_COLOR);
            ring(strokes, pos.add(0, h * (.5 + Math.sin(phase) * .35), 0), RIGHT, FORWARD, radius, color, .95f, width);
            if (config.value(TARGET_STYLE) == 1)
                ring(strokes, pos.add(0, h * (.5 - Math.sin(phase) * .35), 0), RIGHT, FORWARD, radius * 1.12, color, .6f, width);
        }
        if (config.active(HIT_BUBBLES)) {
            var right = new Vector3f(1, 0, 0).rotate(state.cameraRenderState.orientation);
            var up = new Vector3f(0, 1, 0).rotate(state.cameraRenderState.orientation);
            Vec3 ringRight = new Vec3(right), ringUp = new Vec3(up);
            for (Bubble bubble : BUBBLES) {
                float t = (float)Math.clamp((time - bubble.started) / bubble.duration, 0, 1);
                ring(strokes, bubble.center.add(0, t * .35, 0), ringRight, ringUp,
                        bubble.radius * (.2 + t * .8), config.color(BUBBLE_COLOR), (1 - t) * .9f, 2);
            }
        }
        Hat hat = null;
        if (config.active(CHINA_HAT) && !state.cameraRenderState.isFirstPerson && !client.player.isInvisible()
                && !NoRender.hidesEntity(client.player)) {
            Vec3 center = client.player.getPosition(partial).add(0, client.player.getBbHeight() + .08, 0);
            int color = Math.round(config.number(HAT_OPACITY) * 255) << 24 | config.color(HAT_COLOR);
            hat = new Hat(center, config.number(HAT_RADIUS), config.number(HAT_HEIGHT), color);
            ring(strokes, center, RIGHT, FORWARD, hat.radius, color & 0xffffff, .85f, 1.5f);
        }
        frame = new Frame(strokes.snapshot(), hat);
    }

    static void ring(LineMesh strokes, Vec3 center, Vec3 right, Vec3 up, double radius, int color, float opacity, float width) {
        if (opacity <= .01f) return;
        int segments = EffectBudget.segments(center.distanceToSqr(Minecraft.getInstance().player.position()), SEGMENTS);
        boolean fast = Optimizations.enabled(OPT_FAST_VISUALS);
        int glow = Math.round(opacity * .16f * 255) << 24 | color;
        int main = Math.round(opacity * 255) << 24 | color;
        double px=center.x+right.x*radius,py=center.y+right.y*radius,pz=center.z+right.z*radius;
        for(int i=1;i<=segments;i++){
            double angle=i*Math.PI*2/segments;
            double x=(fast?UnitCircle.x(i,segments):Math.cos(angle))*radius,z=(fast?UnitCircle.z(i,segments):Math.sin(angle))*radius;
            double nx=center.x+right.x*x+up.x*z,ny=center.y+right.y*x+up.y*z,nz=center.z+right.z*x+up.z*z;
            strokes.line(px,py,pz,nx,ny,nz,glow,width*3);strokes.line(px,py,pz,nx,ny,nz,main,width);
            px=nx;py=ny;pz=nz;
        }
    }

    public static void submit(LevelRenderState state, SubmitNodeCollector collector) {
        BlockOverlay.submit(state,collector);
        EffectRenderer.submit(collector);
        Frame current = frame;
        Vec3 camera = state.cameraRenderState.pos;
        var pose = new PoseStack();
        if(current.strokes.size>0)collector.submitCustomGeometry(pose,RenderTypes.linesTranslucentNoDepthWrite(),(matrix,vertices)->{
            long started=Diagnostics.start(Diagnostics.Section.WORLD_SUBMIT);
            try{current.strokes.emit((ax,ay,az,bx,by,bz,color,width)->{
                double dx=bx-ax,dy=by-ay,dz=bz-az,length=Math.sqrt(dx*dx+dy*dy+dz*dz);
                float nx=length<1e-4?0:(float)(dx/length),ny=length<1e-4?0:(float)(dy/length),nz=length<1e-4?0:(float)(dz/length);
                vertex(vertices,matrix,ax,ay,az,camera,nx,ny,nz,color,width);vertex(vertices,matrix,bx,by,bz,camera,nx,ny,nz,color,width);
            });}finally{Diagnostics.end(Diagnostics.Section.WORLD_SUBMIT,started);}
        });
        Hat hat = current.hat;
        boolean fast = Optimizations.enabled(OPT_FAST_VISUALS);
        if (hat != null) collector.submitCustomGeometry(pose, RenderTypes.debugTriangleFan(), (matrix, vertices) -> {
            Vec3 center = hat.center.subtract(camera);
            vertices.addVertex(matrix, (float)center.x, (float)center.y + hat.height, (float)center.z).setColor(hat.color);
            for (int i = 0; i <= SEGMENTS; i++) {
                double angle = i * Math.PI * 2 / SEGMENTS;
                vertices.addVertex(matrix, (float)(center.x + (fast ? UnitCircle.x(i, SEGMENTS) : Math.cos(angle)) * hat.radius), (float)center.y,
                        (float)(center.z - (fast ? UnitCircle.z(i, SEGMENTS) : Math.sin(angle)) * hat.radius)).setColor(hat.color);
            }
        });
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, double x,double y,double z, Vec3 camera,
                               float nx, float ny, float nz, int color, float width) {
        vertices.addVertex(pose, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z)).setColor(color)
                .setNormal(pose, nx, ny, nz).setLineWidth(width);
    }
}

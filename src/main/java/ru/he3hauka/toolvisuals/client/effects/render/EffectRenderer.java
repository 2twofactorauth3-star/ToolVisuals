package ru.he3hauka.toolvisuals.client.effects.render;

import ru.he3hauka.toolvisuals.client.graffiti.GraffitiSurface;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.animation.EffectTime;
import ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.AccessoryPipeline;
import ru.he3hauka.toolvisuals.client.cosmetic.companion.CompanionScene;
import ru.he3hauka.toolvisuals.client.effects.*;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer.Part;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.Diagnostics;
import ru.he3hauka.toolvisuals.client.optimization.frame.FrameMonitor;
import ru.he3hauka.toolvisuals.client.world.ambience.SeasonParticles;
import ru.he3hauka.toolvisuals.client.world.ambience.SeasonGeometry;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class EffectRenderer {
    private record RenderFrame(EffectGeometry.Frame effects,SeasonParticles.Snapshot seasons,
                               java.util.List<BetterRain.Drop> rain, java.util.List<KillEffects.Burst> kills, CompanionScene companion) {}
    private static volatile RenderFrame frame;
    public static void clear(){frame=null;GraffitiSurface.clear();CompanionScene.clear();}
    public static void extract(LevelRenderState state,EffectTimeline timeline){
        GraffitiSurface.extract(state.cameraRenderState.pos);
        var client=Minecraft.getInstance();
        var effects=timeline.snapshot(client.player.getPosition(state.worldPartialTicks),EffectTime.at(state.gameTime-1,state.worldPartialTicks));
        var seasons=SeasonParticles.snapshot();
        var rain = BetterRain.snapshot();
        var kills = KillEffects.snapshot();
        var companion = CompanionScene.capture(client, state.worldPartialTicks, state.gameTime + (double)state.worldPartialTicks);
        if(companion == null && effects.empty() && seasons.sprites().length == 0 && rain.isEmpty() && kills.isEmpty()){frame=null;return;}
        var config=ToolVisualsClient.CONFIG;
        Vec3 right=new Vec3(new Vector3f(1,0,0).rotate(state.cameraRenderState.orientation));
        Vec3 up=new Vec3(new Vector3f(0,1,0).rotate(state.cameraRenderState.orientation));
        frame=new RenderFrame(new EffectGeometry.Frame(effects,EffectTime.at(state.gameTime,state.worldPartialTicks),state.cameraRenderState.pos,right,up,
                config.color(CIRCLE_COLOR),config.color(TRAIL_COLOR),config.color(AMBIENT_COLOR),config.color(HIT_PARTICLE_COLOR),
                config.number(CIRCLE_WIDTH),config.number(CIRCLE_GLOW),config.number(TRAIL_SIZE),(int)config.value(TRAIL_DURATION),Math.max(EffectBudget.quality(),FrameMonitor.detail())),seasons,rain,kills,companion);
    }
    public static void submit(SubmitNodeCollector collector){
        GraffitiSurface.submit(collector);
        var current=frame;if(current==null)return;
        if (current.companion != null && current.companion.pet() != 0) {
            collector.submitCustomGeometry(new PoseStack(), AccessoryPipeline.TYPE, (matrix, vertices) ->
                    current.companion.solid(current.effects,
                            (x, y, z, color) -> vertices.addVertex(matrix, x, y, z).setColor(color)));
        }
        if (KillGeometry.approaching(current.kills, current.effects.time())) {
            collector.submitCustomGeometry(new PoseStack(), AccessoryPipeline.TYPE, (matrix, vertices) -> {
                long start = PerformanceAnalyzer.start();
                KillGeometry.solid(current.kills, current.effects,
                        (x, y, z, color) -> vertices.addVertex(matrix, x, y, z).setColor(color));
                PerformanceAnalyzer.end(Part.KillEffects, start);
            });
        }
        collector.submitCustomGeometry(new PoseStack(),EffectPipeline.TYPE,(matrix,vertices)->{
            long started=Diagnostics.start(Diagnostics.Section.WORLD_SUBMIT);
            try{
                EffectGeometry.VertexSink sink=(x,y,z,color)->vertices.addVertex(matrix,x,y,z).setColor(color);
                if (current.companion != null) current.companion.particles(current.effects, sink);
                if (!current.rain.isEmpty()) {
                    long start = PerformanceAnalyzer.start();
                    BetterRain.emit(current.rain, current.effects, sink);
                    PerformanceAnalyzer.end(Part.BetterRain, start);
                }
                if (!current.kills.isEmpty()) {
                    long start = PerformanceAnalyzer.start();
                    KillGeometry.translucent(current.kills, current.effects, sink);
                    PerformanceAnalyzer.end(Part.KillEffects, start);
                }
                EffectGeometry.emit(current.effects,sink);SeasonGeometry.emit(current.effects,current.seasons.sprites(),current.seasons.color(),sink);
            }
            finally{Diagnostics.end(Diagnostics.Section.WORLD_SUBMIT,started);}
        });
    }
}

package ru.he3hauka.toolvisuals.client.optimization.frame;

import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.optimization.benchmark.Benchmark;
import ru.he3hauka.toolvisuals.client.hud.near.SmartRadar;
import ru.he3hauka.toolvisuals.client.optimization.MassPvp;
import ru.he3hauka.toolvisuals.client.optimization.AnimationPreload;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer.Part;
import net.minecraft.client.Options;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.Diagnostics;
import ru.he3hauka.toolvisuals.client.optimization.equipment.PreparedEquipment;
import ru.he3hauka.toolvisuals.client.optimization.scene.NearbyEntities;
import ru.he3hauka.toolvisuals.client.optimization.texture.TextureUploads;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.OPTIMIZATION;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class FrameMonitor {
    private static final AdaptiveQuality QUALITY=new AdaptiveQuality();
    private static long previous,renderStarted,tickStarted,nextTargetRefresh;
    private static int target;
    public static int target() {
        return target > 0 ? target : (int)ToolVisualsClient.CONFIG.value(OPT_ADAPTIVE_TARGET);
    }

    public static void resetSample() {
        QUALITY.reset();
        nextTargetRefresh = 0;
    }
    private static Object world;


    public static int detail() { return FramePolicy.detail(); }

    public static void begin(){
        long now=System.nanoTime();
        long interval=previous==0?0:now-previous;
        previous=now;
        PerformanceAnalyzer.begin(Minecraft.getInstance(), now, interval);
        renderStarted=Diagnostics.start(Diagnostics.Section.RENDER);
        updateQuality(Minecraft.getInstance(),now,interval);
        TextureUploads.drain();
    }

    private static void updateQuality(Minecraft client,long now,long interval){
        var config=ToolVisualsClient.CONFIG;
        if(world!=client.level){
            FramePolicy.activity();
            world=client.level;
            PreparedEquipment.clear();
            QUALITY.reset();
            nextTargetRefresh=0;
        }
        Benchmark.frame(client, now, interval);
        boolean playing=client.player!=null&&client.level!=null&&client.isWindowActive()
                &&!client.isPaused()&&(client.gui.screen()==null || Benchmark.running())&&client.gui.overlay()==null;
        if(!playing || !config.active(OPTIMIZATION) || !(Benchmark.running() || config.flag(OPT_ADAPTIVE_QUALITY)
                || Benchmark.trial(OPT_ADAPTIVE_QUALITY) || FramePolicy.enabled(OPT_DYNAMIC_RESOLUTION)
                || FramePolicy.enabled(OPT_SMART_WEATHER))){
            QUALITY.reset();
            FramePolicy.update(client, now, false, 0);
            return;
        }
        if(now>=nextTargetRefresh){
            target=(int)config.value(OPT_ADAPTIVE_TARGET);
            int limit=client.options.framerateLimit().get();
            if(limit>0&&limit<Options.UNLIMITED_FRAMERATE_CUTOFF)target=Math.min(target,limit);
            if(client.options.enableVsync().get()){
                var mode=client.getWindow().getActiveVideoMode();
                if(mode!=null&&mode.getRefreshRate()>0)target=Math.min(target,Math.round(mode.getRefreshRate()));
            }
            nextTargetRefresh=now+1_000_000_000L;
        }
        if (!config.flag(OPT_ADAPTIVE_QUALITY) && !Benchmark.trial(OPT_ADAPTIVE_QUALITY)
                && !FramePolicy.enabled(OPT_DYNAMIC_RESOLUTION) && !FramePolicy.enabled(OPT_SMART_WEATHER)) {
            FramePolicy.update(client, now, false, 0);
            return;
        }
        QUALITY.sample(now,interval,target);
        FramePolicy.update(client, now, true, QUALITY.level());
    }

    public static void end(){Diagnostics.end(Diagnostics.Section.RENDER,renderStarted);}

    public static void beginTick(Minecraft client){
        tickStarted=Diagnostics.start(Diagnostics.Section.CLIENT_TICK);
        FluidActivity.tick(client);
        SmartRadar.beginTick();
        NearbyEntities.beginTick(client);
    }

    public static void endTick(Minecraft client) {
        long start = PerformanceAnalyzer.start();
        MassPvp.tick(client);
        PerformanceAnalyzer.end(Part.MassPvP, start);
        if (AnimationPreload.pending()) {
            start = PerformanceAnalyzer.start();
            AnimationPreload.tick(client);
            PerformanceAnalyzer.end(Part.AnimationPreload, start);
        }
        Diagnostics.end(Diagnostics.Section.CLIENT_TICK, tickStarted);
    }
}

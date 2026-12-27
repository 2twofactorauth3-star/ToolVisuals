package ru.he3hauka.toolvisuals.client.hud.layout;

import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_SMART_BLUR;

public final class HudMask {
    public static final int LIMIT=64;
    private static final float[] data=new float[4+8*LIMIT];
    private static int count;
    private static long updated;
    static void clear() { count=0; }
    public static void add(float x,float y,float width,float height,float radius,int level,int w,int h) {
        if(count>=LIMIT || w<=0 || h<=0 || width<=0 || height<=0) return;
        int i=4+count++*8;
        data[i]=x/w; data[i+1]=y/h; data[i+2]=width/w; data[i+3]=height/h;
        data[i+4]=radius/h; data[i+5]=level;
        updated=System.nanoTime();
    }
    public static float[] snapshot() {
        if(count==0 || System.nanoTime()-updated>250_000_000L) return null;
        data[0]=count;
        long start = PerformanceAnalyzer.start();
        var copy = data.clone();
        if (Optimizations.enabled(OPT_SMART_BLUR)) BlurTiles.index(copy, count);
        PerformanceAnalyzer.end(PerformanceAnalyzer.Part.SmartBlur, start);
        return copy;
    }
}

package ru.he3hauka.toolvisuals.client.graffiti;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;
import ru.he3hauka.toolvisuals.client.effects.render.EffectPipeline;
import ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.*;

public final class GraffitiSurface {
    private record Frame(Vec3 camera, List<Mark> marks) {}
    private static volatile Frame frame;

    private GraffitiSurface() {}

    public static void clear() { frame = null; }

    public static void extract(Vec3 camera) {
        var entries = GraffitiClient.visible();
        if (entries.isEmpty()) {
            clear();
            return;
        }
        frame = new Frame(camera, entries.stream().filter(mark ->
                mark.face().distance(camera.x, camera.y, camera.z) <= 32 * 32 && GraffitiClient.valid(mark.face())).toList());
    }

    public static void submit(SubmitNodeCollector collector) {
        var snapshot = frame;
        if (snapshot == null || snapshot.marks.isEmpty()) return;
        collector.submitCustomGeometry(new PoseStack(), EffectPipeline.TYPE, (matrix, vertices) -> {
            VertexSink sink = (x, y, z, color) -> vertices.addVertex(matrix, x, y, z).setColor(color);
            for (var mark : snapshot.marks) emit(mark, snapshot.camera, sink);
        });
    }

    static void emit(Mark mark, Vec3 camera, VertexSink sink) {
        var face = mark.face();
        for (int row = 0; row < 16; row++) {
            for (int x = 0; x < 16;) {
                int ink = mark.drawing().pixel(x, row);
                int start = x++;
                while (x < 16 && mark.drawing().pixel(x, row) == ink) x++;
                if (ink == 0) continue;
                int color = SprayArt.COLORS[ink];
                vertex(face, camera, start, row, color, sink);
                vertex(face, camera, start, row + 1, color, sink);
                vertex(face, camera, x, row + 1, color, sink);
                vertex(face, camera, x, row, color, sink);
            }
        }
    }

    private static void vertex(Face face, Vec3 camera, int column, int row, int color, VertexSink sink) {
        double u = column / 16.0, v = row / 16.0;
        double x = face.x() - camera.x, y = face.y() - camera.y, z = face.z() - camera.z;
        double offset = .002;
        switch (face.side()) {
            case 0 -> { x += u; y -= offset; z += 1 - v; }
            case 1 -> { x += u; y += 1 + offset; z += v; }
            case 2 -> { x += 1 - u; y += 1 - v; z -= offset; }
            case 3 -> { x += u; y += 1 - v; z += 1 + offset; }
            case 4 -> { x -= offset; y += 1 - v; z += u; }
            case 5 -> { x += 1 + offset; y += 1 - v; z += 1 - u; }
        }
        sink.vertex((float)x, (float)y, (float)z, color);
    }
}

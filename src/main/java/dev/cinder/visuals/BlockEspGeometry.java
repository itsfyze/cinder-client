package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

final class BlockEspGeometry {
    private record Line(int axis, int u, int v) {}
    record Segment(Vec3 from, Vec3 to) {}
    record Mesh(List<Segment> edges, List<Vec3[]> faces) {}

    @FunctionalInterface
    interface Membership {
        boolean contains(int x, int y, int z);
    }

    private BlockEspGeometry() {}

    static Mesh build(PassiveChunkDetector.Marker box, Membership same) {
        var blocks = new ArrayList<net.minecraft.util.math.BlockPos>();
        for (int x = box.x(); x < box.x() + box.width(); x++)
            for (int y = box.y(); y < box.y() + box.height(); y++)
                for (int z = box.z(); z < box.z() + box.length(); z++)
                    blocks.add(new net.minecraft.util.math.BlockPos(x, y, z));
        var mesh = dev.cinder.basefinding.BlockClusterGeometry.build(blocks, same::contains);
        var edges = new ArrayList<Segment>();
        for (var edge : mesh.edges()) edges.add(new Segment(vec(edge.a()), vec(edge.b())));
        var faces = new ArrayList<Vec3[]>();
        for (var face : mesh.faces()) faces.add(new Vec3[]{vec(face.a()), vec(face.b()), vec(face.c()), vec(face.d())});
        return new Mesh(edges, faces);
    }

    private static Vec3 vec(net.minecraft.util.math.Vec3d p) { return new Vec3(p.x, p.y, p.z); }
}
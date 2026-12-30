package dev.cinder.basefinding.cave;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import dev.cinder.basefinding.cave.TunnelLayerFinder.End;
import dev.cinder.basefinding.cave.TunnelLayerFinder.Segment;

public final class CaveGeometryCheck {
    private static void require(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }

    public static void main(String[] args) throws Exception {
        mesh();
        world();
        trackers();
        rays();
        System.out.println("Cave geometry, chunk seams, coordinates, bearings, stable nearest markers, refresh and fluid rays passed");
    }

    private static void mesh() {
        byte[] grid = new byte[128 * 5];
        int cell = ChunkVoxelGrid.index(7, -2, 3, -4);
        ChunkVoxelGrid.setNibblePublic(grid, cell, ChunkVoxelGrid.AIR);
        var block = WallMesher.mesh(0, 29_000_000, -25_000_000, -4, 0, grid,
                null, 0, -4, 0x334455, 0x112233, true);
        require(block.quadCount == 6 && block.minY == -2 && block.maxY == -1, "isolated voxel");
        var faces = new HashSet<String>();
        for (int face = 0; face < block.quadCount; face++) {
            var vertices = new HashSet<String>();
            int[] min = {20,20,20}, max = {-20,-20,-20};
            for (int v = 0; v < 4; v++) {
                int offset = face * 12 + v * 3;
                vertices.add(Arrays.toString(Arrays.copyOfRange(block.positions, offset, offset + 3)));
                for (int axis = 0; axis < 3; axis++) {
                    int coord = block.positions[offset + axis];
                    min[axis] = Math.min(min[axis], coord);
                    max[axis] = Math.max(max[axis], coord);
                }
            }
            require(vertices.size() == 4, "collapsed quad");
            int planar = 0;
            for (int axis = 0; axis < 3; axis++) {
                if (min[axis] == max[axis]) {
                    faces.add(axis + "/" + min[axis]);
                    planar++;
                } else require(max[axis] - min[axis] == 1, "non-unit face");
            }
            require(planar == 1, "non-planar face");
        }
        require(faces.equals(java.util.Set.of("0/7","0/8","1/-2","1/-1","2/3","2/4")), "wrong cell");
        byte[] edge = new byte[grid.length];
        ChunkVoxelGrid.setNibblePublic(edge, ChunkVoxelGrid.index(15, -2, 8, -4), ChunkVoxelGrid.WATER);
        byte[][] neighbors = new byte[4][];
        var partial = WallMesher.mesh(1,0,0,-4,0,edge,neighbors,0,-4,0,0,true);
        require(partial.quadCount == 5, "missing neighbor");
        neighbors[0] = new byte[edge.length];
        var closed = WallMesher.mesh(1,0,0,-4,0,edge,neighbors,0,-4,0,0,true);
        require(closed.quadCount == 6 && closed.colors[0] != 0xff000000, "water boundary");
        ChunkVoxelGrid.setNibblePublic(neighbors[0], ChunkVoxelGrid.index(0,-2,8,-4), 1);
        var connected = WallMesher.mesh(1,0,0,-4,0,edge,neighbors,0,-4,0,0,false);
        require(connected.quadCount == 5 && connected.colors[0] == 0xff000000, "shared boundary");
        require(block.positions[0] == 8 && block.colors[0] == 0xff223344, "published copies or color");
        byte[] dense = new byte[128 * 32];
        for (int y = 0; y < 32; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (((x + y + z) & 1) == 0) ChunkVoxelGrid.setNibblePublic(dense, ChunkVoxelGrid.index(x,y,z,0),1);
        }
        var cap = WallMesher.mesh(0,0,0,0,31,dense,null,31,0,0,0,false);
        require(cap.quadCount == 4096 && cap.positions.length == 4096 * 12, "geometry budget");
    }

    private static void world() {
        int w = 48, h = 18, lo = -47;
        byte[] cells = new byte[w * w * h];
        Arrays.fill(cells, (byte) 1);
        for (int y = 4; y < 7; y++) for (int z = 18; z <= 20; z++) {
            Arrays.fill(cells, y * w * w + z * w + 5, y * w * w + z * w + 41, (byte) 3);
        }
        var scan = new CaveScanner();
        var origin = scan.detect(cells, h, lo, 1, 1, 1, 12, System.nanoTime());
        var far = scan.detect(cells, h, lo, -14, 7, 1, 12, System.nanoTime());
        require(far.caves().size() == 1, "single room");
        var room = far.caves().getFirst();
        require(room.x == -240 + 22.5f && room.z == 96 + 19f && room.y == lo + 5.5f, "world centroid");
        require(!origin.tunnels().isEmpty() && far.tunnels().size() == origin.tunnels().size(), "tunnel fixture");
        for (int i = 0; i < origin.tunnels().size(); i++) {
            var a = origin.tunnels().get(i);
            var b = far.tunnels().get(i);
            require(b.x1() == a.x1() - 240 && b.x2() == a.x2() - 240
                    && b.z1() == a.z1() + 96 && b.z2() == a.z2() + 96, "shifted tunnel");
        }
        require(CaveAnalyzerModule.heading(0,-1).equals("north")
                && CaveAnalyzerModule.heading(1,0).equals("east")
                && CaveAnalyzerModule.heading(0,1).equals("south")
                && CaveAnalyzerModule.heading(-1,0).equals("west"), "compass");
    }

    private static CaveScanner.Cave cave(int rating, float x, float y, float z) {
        return new CaveScanner.Cave(rating, x, y, z, y, 5, 3, 7);
    }

    private static void trackers() {
        var caves = new CaveTracker();
        var old = new CaveScanner.Result(List.of(cave(2,0,0,0),cave(6,10,0,0)),List.of(),1);
        caves.update(old,0,0,0,100,5);
        var saved = caves.closest();
        saved.fade = .6f;
        var fresh = new CaveScanner.Result(List.of(cave(7,9,0,0)),List.of(),1);
        caves.update(fresh,0,0,0,100,5);
        require(saved == caves.closest() && saved.cave.x == 9 && saved.cave.rating == 7 && saved.fade == .6f, "geometry refresh");
        caves.clear();
        require(caves.closest() == null && caves.tracked().isEmpty(),"clear closest");
        var random = new Random(752);
        for (int i=0; i<1000; i++) caves.tracked().add(new CaveTracker.Tracked(
                cave(1+random.nextInt(7),random.nextInt(20),random.nextInt(10),random.nextInt(20))));
        for (int n=1; n<=16; n++) for (int rating=1; rating<=7; rating++) {
            int min = rating;
            var expected = caves.tracked().stream().filter(e -> e.cave.rating >= min)
                    .sorted(Comparator.comparingDouble(e -> Math.sqrt(e.cave.x*e.cave.x + e.cave.y*e.cave.y
                            + e.cave.z*e.cave.z))).limit(n).toList();
            require(caves.visible(0,0,0,min,5,n).equals(expected),"unstable nearest " + n);
        }
        var tunnels = new TunnelTracker();
        tunnels.update(List.of(new Segment(0,0,0,20,0,End.OPEN,End.OPEN)),0,0,50);
        var previous = tunnels.takeDiscovered().getFirst();
        previous.fade = .8f;
        tunnels.update(List.of(new Segment(0,0,0,23,0,End.OPEN,End.DEAD)),0,0,50);
        require(tunnels.takeDiscovered().isEmpty() && previous.length() == 23 && previous.fade == .8f, "updated tunnel");
        tunnels.update(List.of(new Segment(10,0,0,23,0,End.OPEN,End.DEAD)),0,0,50);
        require(tunnels.takeDiscovered().size() == 1,"vertically distinct tunnel");
        tunnels.clear();
        require(tunnels.tracked().isEmpty() && tunnels.takeDiscovered().isEmpty(), "reset tunnels");
    }

    private static void rays() throws Exception {
        int w = 11;
        byte[] cells = new byte[w*w*5];
        Arrays.fill(cells,(byte)1);
        for(int y=1;y<=3;y++) for(int z=0;z<w;z++) {
            Arrays.fill(cells,y*w*w+z*w+4,y*w*w+z*w+7,(byte)3);
            cells[y*w*w+z*w+7] = (byte)129;
        }
        var finder = new TunnelLayerFinder();
        finder.find(cells,w,w,5,12,new java.util.ArrayList<>());
        var volume = TunnelLayerFinder.class.getDeclaredField("V");
        volume.setAccessible(true);
        volume.set(finder,cells);
        var sample = TunnelLayerFinder.class.getDeclaredMethod("sample", int.class, float.class, float.class,
                float.class, float.class);
        sample.setAccessible(true);
        int left = (int)sample.invoke(finder,1,5.5f,5.5f,1f,0f);
        int right = (int)sample.invoke(finder,1,5.5f,5.5f,-1f,0f);
        require((left & 1) != 0 && (left & 4) == 0 && left == right, "one-sided fluid flags");
    }
}

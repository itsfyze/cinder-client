package dev.cinder.visuals;

/** Registry host for the Sus Chunks module (id "sus_chunks"). */
public final class SusChunksModule extends VisualModule {
    public enum MarkerStyle { Chunkfinder, Theme }

    public enum Theme { Accent, Gold, Toxic, Blood, Ocean, Amethyst, Sunset, Ice, Rainbow, Custom }

    public enum Shape { Flat, Box, Corners, Grid, Pulse, Hologram, Target }

    public enum Beam { Off, Laser, Rings, Spiral }

    public boolean scanChunks = true;
    public int belowY = 16;
    public int threshold = 8;
    public int areaSize = 0;

    public boolean serverData = true;
    public boolean bases = true;
    public boolean bedrockHoles = true;
    public boolean protectBases = true;
    public boolean liveActivity = true;
    public int serverArea = 2;
    public int fuzz = 1;

    public MarkerStyle markerStyle = MarkerStyle.Chunkfinder;
    public int markerY = 64;
    public int baseColor = 0x4EE6FF;
    public int holeColor = 0xFFAA00;
    public int protectColor = 0xFF3C3C;
    public boolean tracers = false;
    public int maxDistance = 32;

    public Theme theme = Theme.Gold;
    public int mainColor = 0xFF5CF4;
    public int secondColor = 0x5C7CFF;
    public Shape shape = Shape.Hologram;
    public Beam beam = Beam.Rings;
    public int beamHeight = 96;
    public int boxHeight = 12;
    public boolean followMyY = true;
    public int yLevel = 0;
    public int opacity = 85;
    public float lineWidth = 2.0F;
    public boolean animate = true;
    public boolean labels = true;

    public boolean chat = true;
    public boolean sound = true;
    public boolean notifications = true;

    @Override
    public String id() {
        return "sus_chunks";
    }
}

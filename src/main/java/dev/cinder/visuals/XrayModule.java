package dev.cinder.visuals;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;

/** Independent Cinder Xray. Anubis JAR was consulted only for its setting names and defaults. */
public final class XrayModule extends VisualModule {
    public static XrayModule instance;
    public int opacity = 10;
    public boolean exposedOnly = false;
    public boolean coalOre = true;
    public int coalOreColor = -1;
    public boolean deepslateCoalOre = true;
    public int deepslateCoalOreColor = -1;
    public boolean ironOre = true;
    public int ironOreColor = -1;
    public boolean deepslateIronOre = true;
    public int deepslateIronOreColor = -1;
    public boolean copperOre = true;
    public int copperOreColor = -1;
    public boolean deepslateCopperOre = true;
    public int deepslateCopperOreColor = -1;
    public boolean goldOre = true;
    public int goldOreColor = -1;
    public boolean deepslateGoldOre = true;
    public int deepslateGoldOreColor = -1;
    public boolean redstoneOre = true;
    public int redstoneOreColor = -1;
    public boolean deepslateRedstoneOre = true;
    public int deepslateRedstoneOreColor = -1;
    public boolean lapisOre = true;
    public int lapisOreColor = -1;
    public boolean deepslateLapisOre = true;
    public int deepslateLapisOreColor = -1;
    public boolean diamondOre = true;
    public int diamondOreColor = -1;
    public boolean deepslateDiamondOre = true;
    public int deepslateDiamondOreColor = -1;
    public boolean emeraldOre = true;
    public int emeraldOreColor = -1;
    public boolean deepslateEmeraldOre = true;
    public int deepslateEmeraldOreColor = -1;
    public boolean netherGoldOre = true;
    public int netherGoldOreColor = -1;
    public boolean netherQuartzOre = true;
    public int netherQuartzOreColor = -1;
    public boolean ancientDebris = true;
    public int ancientDebrisColor = -1;

    private record Snapshot(Map<Block, Integer> ores, int opacity, boolean exposedOnly) {}
    private static final Direction[] SIDES = Direction.values();
    private static final int NATURAL_ORE = -1;
    private static volatile Snapshot snapshot;
    private net.minecraft.client.world.ClientWorld lastWorld;
    private int rebuildCooldown;

    public XrayModule() { instance = this; }
    @Override public String id() { return "xray"; }

    private Snapshot makeSnapshot() {
        Map<Block, Integer> ores = new HashMap<>();
        if (coalOre) ores.put(Blocks.COAL_ORE, coalOreColor);
        if (deepslateCoalOre) ores.put(Blocks.DEEPSLATE_COAL_ORE, deepslateCoalOreColor);
        if (ironOre) ores.put(Blocks.IRON_ORE, ironOreColor);
        if (deepslateIronOre) ores.put(Blocks.DEEPSLATE_IRON_ORE, deepslateIronOreColor);
        if (copperOre) ores.put(Blocks.COPPER_ORE, copperOreColor);
        if (deepslateCopperOre) ores.put(Blocks.DEEPSLATE_COPPER_ORE, deepslateCopperOreColor);
        if (goldOre) ores.put(Blocks.GOLD_ORE, goldOreColor);
        if (deepslateGoldOre) ores.put(Blocks.DEEPSLATE_GOLD_ORE, deepslateGoldOreColor);
        if (redstoneOre) ores.put(Blocks.REDSTONE_ORE, redstoneOreColor);
        if (deepslateRedstoneOre) ores.put(Blocks.DEEPSLATE_REDSTONE_ORE, deepslateRedstoneOreColor);
        if (lapisOre) ores.put(Blocks.LAPIS_ORE, lapisOreColor);
        if (deepslateLapisOre) ores.put(Blocks.DEEPSLATE_LAPIS_ORE, deepslateLapisOreColor);
        if (diamondOre) ores.put(Blocks.DIAMOND_ORE, diamondOreColor);
        if (deepslateDiamondOre) ores.put(Blocks.DEEPSLATE_DIAMOND_ORE, deepslateDiamondOreColor);
        if (emeraldOre) ores.put(Blocks.EMERALD_ORE, emeraldOreColor);
        if (deepslateEmeraldOre) ores.put(Blocks.DEEPSLATE_EMERALD_ORE, deepslateEmeraldOreColor);
        if (netherGoldOre) ores.put(Blocks.NETHER_GOLD_ORE, netherGoldOreColor);
        if (netherQuartzOre) ores.put(Blocks.NETHER_QUARTZ_ORE, netherQuartzOreColor);
        if (ancientDebris) ores.put(Blocks.ANCIENT_DEBRIS, ancientDebrisColor);

        return new Snapshot(Map.copyOf(ores), Math.clamp(opacity, 0, 100), exposedOnly);
    }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        if (client.world == null) return;
        if (lastWorld == client.world && rebuildCooldown > 0) {
            rebuildCooldown--;
            return;
        }
        Snapshot next = makeSnapshot();
        if (lastWorld == client.world && next.equals(snapshot)) return;
        lastWorld = client.world;
        snapshot = next;
        rebuildCooldown = 2;
        client.worldRenderer.reload();
    }

    @Override public void clear() {
        boolean wasActive = snapshot != null;
        snapshot = null;
        lastWorld = null;
        rebuildCooldown = 0;
        var client = MinecraftClient.getInstance();
        if (wasActive && client != null && client.world != null) client.worldRenderer.reload();
    }

    // Selected ore styles are negative. Other values denote terrain opacity.
    public static int terrainStyle(BlockState state, BlockPos pos, BlockRenderView world) {
        Snapshot current = snapshot;
        if (current == null || state == null) return 100;
        Integer color = current.ores.get(state.getBlock());
        if (color != null && (!current.exposedOnly || exposed(pos, world))) {
            return color == NATURAL_ORE ? NATURAL_ORE : color | 0x80000000;
        }
        return current.opacity;
    }

    private static boolean exposed(BlockPos pos, BlockRenderView world) {
        if (world == null || pos == null) return false;
        var neighbor = new BlockPos.Mutable();
        for (Direction side : SIDES) {
            neighbor.set(pos, side);
            if (!world.getBlockState(neighbor).isOpaqueFullCube()) return true;
        }
        return false;
    }

    public static boolean isActive() { return snapshot != null; }

    public static boolean isVisibleOre(BlockState state, BlockPos pos, BlockRenderView world) {
        return terrainStyle(state, pos, world) < 0;
    }

    public static boolean isWhitelisted(BlockState state) {
        Snapshot current = snapshot;
        return current != null && state != null && current.ores.containsKey(state.getBlock());
    }

    /** True while an active Xray snapshot has the exposed-faces-only rule enabled. */
    public static boolean exposedOnlyActive() {
        Snapshot current = snapshot;
        return current != null && current.exposedOnly;
    }

    public static void styleQuad(net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView quad, int style) {
        if (style < 0) {
            quad.emissive(true);
            quad.diffuseShade(false);
            quad.ambientOcclusion(net.fabricmc.fabric.api.util.TriState.FALSE);
            if (style != NATURAL_ORE) {
                for (int vertex = 0; vertex < 4; vertex++) {
                    quad.color(vertex, (quad.color(vertex) & 0xFF000000) | (style & 0xFFFFFF));
                }
            }
        } else if (style < 100) {
            quad.renderLayer(net.minecraft.client.render.BlockRenderLayer.TRANSLUCENT);
            for (int vertex = 0; vertex < 4; vertex++) {
                int color = quad.color(vertex);
                quad.color(vertex, (color & 0xFFFFFF) | ((color >>> 24) * style / 100 << 24));
            }
        }
    }
}

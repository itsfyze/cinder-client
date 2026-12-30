package dev.cinder.visuals;

import dev.cinder.basefinding.setting.ProfileColor;

import dev.cinder.basefinding.render.Color;
import dev.cinder.basefinding.render.Render3D;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import java.util.Iterator;
import java.util.ArrayDeque;

import dev.cinder.fabric.ui.CinderNotifications;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BaseFinderModule extends VisualModule {
    enum View { BLOCK_ENTITIES, STORAGE, SPAWNERS, BLOCKS, LIGHT, SHAFTS }

    public float range = 64;
    public int color = 0x70CFE0;
    public boolean throughWalls = false;
    public enum BlockFilter { ORES, BUILDING, HIVES }
    private final View view;
    private final Index index;
    private final String id;

    private BaseFinderModule(String id, View view, Index index, int color) {
        this.id = id;
        this.view = view;
        this.index = index;
        this.color = color;
    }

    public static void register(VisualRegistry registry) {
        Index index = new Index();
        registry.register(new BlockEntityEsp(index));
        registry.register(new StorageEsp(index));
        registry.register(new SpawnerBeam(index));
        registry.register(new BlockDiscoveryModule(index));
        registry.register(new Survey("block_survey", View.BLOCKS, index, 0x76CBE6));
        registry.register(new Survey("light_survey", View.LIGHT, index, 0xF3C26E));
        registry.register(new Survey("shaft_survey", View.SHAFTS, index, 0xBE9DF2));
    }

    @Override public String id() { return id; }

    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        if (this instanceof Survey survey) {
            survey.draw(context, renderer);
            return;
        }
        if (this instanceof SpawnerBeam) {
            return;
        }
    }

    public enum Shape { LINES, SIDES, BOTH }
    public enum StorageMode { OUTLINE, FULL }

    public static final class BlockEntityEsp extends BaseFinderModule {
        public Shape shape = Shape.BOTH;
        public boolean tracers = false;

        public boolean storage = true;
        public int storageColor = 16755200; public int storageColorAlpha = 255, utilityColorAlpha = 255, furnacesColorAlpha = 255, signsColorAlpha = 255, bedsColorAlpha = 255, bannersColorAlpha = 255, headsColorAlpha = 255, workshopColorAlpha = 255, naturalColorAlpha = 255;
        public boolean utility = true;
        public int utilityColor = 10395294;
        public boolean furnaces = true;
        public int furnacesColor = 16740419;
        public boolean signs = true;
        public int signsColor = 14136183;
        public boolean beds = true;
        public int bedsColor = 15022389;
        public boolean banners = true;
        public int bannersColor = 4367861;
        public boolean heads = true;
        public int headsColor = 11225020;
        public boolean workshop = true;
        public int workshopColor = 2541274;
        public boolean natural = false;
        public int naturalColor = 6732650;

        private record Found(BlockPos pos, String type) {}
        private final List<Found> found = new ArrayList<>();
        private int rescan;

        @Override public void clear() {
            found.clear();
            rescan = 0;
        }

        int groupColor(String type) {
            return switch (type) {
                case "chest", "trapped_chest", "ender_chest", "shulker_box", "barrel" -> storage ? storageColor : -1;
                case "hopper", "dropper", "dispenser", "crafter" -> utility ? utilityColor : -1;
                case "furnace", "blast_furnace", "smoker" -> furnaces ? furnacesColor : -1;
                case "sign", "hanging_sign" -> signs ? signsColor : -1;
                case "bed" -> beds ? bedsColor : -1;
                case "banner" -> banners ? bannersColor : -1;
                case "skull" -> heads ? headsColor : -1;
                case "brewing_stand", "enchanting_table", "beacon", "lectern", "jukebox", "campfire",
                     "decorated_pot", "chiseled_bookshelf", "shelf", "comparator", "piston", "conduit" -> workshop ? workshopColor : -1;
                case "mob_spawner", "trial_spawner", "vault", "beehive", "bell", "sculk_sensor",
                     "calibrated_sculk_sensor", "sculk_catalyst", "sculk_shrieker", "end_gateway",
                     "end_portal", "structure_block", "jigsaw" -> natural ? naturalColor : -1;
                default -> -1;
            };
        }

   void update(MinecraftClient mc) {
      if (enabled() && mc.world != null && mc.player != null && --this.rescan <= 0) {
         this.rescan = 10;
         this.found.clear();
         double max = (double)this.range * this.range;
         int radius = Math.min((int)Math.ceil(this.range / 16.0) + 1, mc.options.getClampedViewDistance() + 1);
         ChunkPos center = mc.player.getChunkPos();

         for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
               WorldChunk chunk = mc.world.getChunkManager().getChunk(center.x + dx, center.z + dz, ChunkStatus.FULL, false);
               if (chunk != null) {
                  for (BlockEntity entity : chunk.getBlockEntities().values()) {
                     String type = net.minecraft.registry.Registries.BLOCK_ENTITY_TYPE.getId(entity.getType()).getPath();
                     int rgb = groupColor(type);
                     if (rgb >= 0) {
                        BlockPos pos = entity.getPos();
                        if (!(mc.player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > max)) {
                           this.found.add(new Found(pos.toImmutable(), type));
                           if (this.found.size() >= 4096) {
                              return;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public void renderOriginal(Render3D renderer) {
      var mode = dev.cinder.basefinding.render.ShapeMode.valueOf(this.shape.name().charAt(0) + this.shape.name().substring(1).toLowerCase(java.util.Locale.ROOT));
      boolean lines = this.tracers;

      renderer.setDepthTest(!throughWalls);
      for (Found entry : this.found) {
         int rgb = groupColor(entry.type());
         if (rgb < 0) continue;
         Color color = Color.fromPacked(0xFF000000 | rgb);
         BlockPos pos = entry.pos();
         renderer.box(pos, color, color, mode);
         if (lines) {
            renderer.tracer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, color, 1.0F, false);
         }
      }
      renderer.setDepthTest(false);
   }

        public int detectionCount() { return found.size(); }
        BlockEntityEsp(Index index) {
            super("block_entity_finder", View.BLOCK_ENTITIES, index, 0x70CFE0);
            range = 128;
        }
    }

    public static final class StorageEsp extends BaseFinderModule {
        public StorageMode mode = StorageMode.OUTLINE;
        public int maxYLevel = 319;
        public int highlightAlpha = 200;
        public boolean tracers = false;

        StorageEsp(Index index) {
            super("storage_finder", View.STORAGE, index, 0xF6B778);
            range = 128;
        }

        public boolean chest = true;
        public boolean trappedChest = true;
        public boolean enderChest = true;
        public boolean shulkerBox = true;
        public boolean barrel = true;
        public boolean spawner = true;
        public boolean hopper = false;
        public boolean furnace = false;
        public boolean perTypeColors = true;
        public int chestColor = 0xFFAA00, trappedChestColor = 0xFF0000, enderChestColor = 0x7800FF;
        public int shulkerBoxColor = 0xFF44FF, barrelColor = 0x885500, spawnerColor = 0x00FF00;
        public int hopperColor = 0x888888, furnaceColor = 0x8C8C8C, openedColor = 0x646464;
        public boolean hideOpened = false;
        private final Set<BlockPos> opened = new HashSet<>();

        @Override public void clear() { opened.clear(); }

        private static BlockPos partner(BlockPos pos, net.minecraft.block.BlockState state) {
            if (!(state.getBlock() instanceof net.minecraft.block.ChestBlock)) return null;
            var type = state.get(net.minecraft.block.ChestBlock.CHEST_TYPE);
            if (type == net.minecraft.block.enums.ChestType.SINGLE) return null;
            return pos.offset(net.minecraft.block.ChestBlock.getFacing(state));
        }

        void rememberOpened(MinecraftClient client) {
            if (!enabled() || client.world == null || opened.size() >= 8192) return;
            if (!(client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>)
                    || client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen
                    || client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen
                    || !(client.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit)
                    || hit.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;
            var pos = hit.getBlockPos();
            if (kindOf(client.world.getBlockState(pos).getBlock()) == null) return;
            opened.add(pos.toImmutable());
            var other = partner(pos, client.world.getBlockState(pos));
            if (other != null) opened.add(other);
        }

        boolean accepts(Observation observation) {
            if (observation.pos.getY() > maxYLevel) return false;
            return switch (observation.type) {
                case "chest" -> chest;
                case "trapped_chest" -> trappedChest;
                case "ender_chest" -> enderChest;
                case "shulker_box" -> shulkerBox;
                case "barrel" -> barrel;
                case "mob_spawner" -> spawner;
                case "hopper", "dropper", "dispenser" -> hopper;
                case "furnace", "blast_furnace", "smoker", "brewing_stand" -> furnace;
                default -> false;
            };
        }

        // Direct StorageESP kindOf mapping; only inspect actual client-loaded block states.
        private static String kindOf(net.minecraft.block.Block block) {
            if (block instanceof net.minecraft.block.TrappedChestBlock) return "trapped_chest";
            if (block instanceof net.minecraft.block.ChestBlock) return "chest";
            if (block instanceof net.minecraft.block.EnderChestBlock) return "ender_chest";
            if (block instanceof net.minecraft.block.ShulkerBoxBlock) return "shulker_box";
            if (block instanceof net.minecraft.block.BarrelBlock) return "barrel";
            if (block instanceof net.minecraft.block.SpawnerBlock) return "mob_spawner";
            if (block instanceof net.minecraft.block.HopperBlock) return "hopper";
            if (block instanceof net.minecraft.block.AbstractFurnaceBlock) return "furnace";
            if (block instanceof net.minecraft.block.BrewingStandBlock) return "brewing_stand";
            if (block instanceof net.minecraft.block.DispenserBlock) return "dispenser";
            return null;
        }

        public void renderOriginal(VisualContext context, Render3D renderer) {
            var mc = MinecraftClient.getInstance();
            var player = mc.player;
            if (mc.world == null || player == null) return;
            double reach = Math.clamp(range, 16, 256), reachSq = reach * reach;
            var origin = player.getLerpedPos(context.partialTick());
            int radius = Math.min((int)Math.ceil(reach / 16.0), mc.options.getViewDistance().getValue() + 1);
            var center = player.getChunkPos();
            renderer.setDepthTest(!throughWalls);
            try {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        WorldChunk chunk = mc.world.getChunkManager().getChunk(center.x + dx, center.z + dz, ChunkStatus.FULL, false);
                        if (chunk == null) continue;
                        for (BlockEntity entity : chunk.getBlockEntities().values()) {
                            BlockPos pos = entity.getPos();
                            if (pos.getY() > maxYLevel || origin.squaredDistanceTo(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > reachSq)
                                continue;
                            BlockState state = chunk.getBlockState(pos);
                            String kind = kindOf(state.getBlock());
                            if (kind == null) continue;
                            var observation = new Observation(pos, true, kind.equals("mob_spawner"), kind, state);
                            if (accepts(observation)) draw(renderer, observation, 0xFF000000 | color);
                        }
                    }
                }
            } finally {
                renderer.setDepthTest(false);
            }
        }

        void draw(Render3D renderer, Observation observation, int color) {
            var other = partner(observation.pos, observation.state);
            if (other != null && observation.state.get(net.minecraft.block.ChestBlock.CHEST_TYPE) == net.minecraft.block.enums.ChestType.RIGHT) return;
            boolean wasOpened = opened.contains(observation.pos) || other != null && opened.contains(other);
            if (wasOpened && hideOpened) return;
            if (wasOpened) color = 0xFF000000 | openedColor;
            else if (perTypeColors) color = 0xFF000000 | switch (observation.type) {
                case "chest" -> chestColor;
                case "trapped_chest" -> trappedChestColor;
                case "ender_chest" -> enderChestColor;
                case "shulker_box" -> shulkerBoxColor;
                case "barrel" -> barrelColor;
                case "mob_spawner" -> spawnerColor;
                case "hopper", "dropper", "dispenser" -> hopperColor;
                default -> furnaceColor;
            };
            var pos = observation.pos;
            double x = pos.getX(), y = pos.getY(), z = pos.getZ();
            var lower = new VisualContext.Vec3(x, y, z);
            var upper = lower.add(1, 1, 1);
            if (other != null) {
                lower = new VisualContext.Vec3(Math.min(x, other.getX()), y, Math.min(z, other.getZ()));
                upper = new VisualContext.Vec3(Math.max(x, other.getX()) + 1, y + 1, Math.max(z, other.getZ()) + 1);
            }
            if (observation.type.equals("chest") || observation.type.equals("trapped_chest")
                    || observation.type.equals("ender_chest")) {
                lower = lower.add(.0625, 0, .0625);
                upper = upper.add(-.0625, -.125, -.0625);
            }
            Color box = Color.fromPacked(Math.clamp(highlightAlpha, 0, 255) << 24 | (color & 0xFFFFFF));
            if (mode == StorageMode.FULL)
                renderer.boxSides(lower.x() - .002, lower.y() - .002, lower.z() - .002,
                    upper.x() + .002, upper.y() + .002, upper.z() + .002, box);
            else renderer.boxLines(lower.x(), lower.y(), lower.z(), upper.x(), upper.y(), upper.z(), box);
            if (tracers) {
                var center = lower.mix(upper, .5);
                renderer.tracer(center.x(), center.y(), center.z(), box.withAlpha(180), 1.0F, false);
            }

        }
    }

    public static final class SpawnerBeam extends BaseFinderModule {
        public int colorAlpha = 255; public boolean rainbow = false;
        public int beamHeight = 120;
        public int beamWidth = 4;
        public boolean pulse = true;
        public boolean outline = true;
        public boolean tracers = false;
        public boolean notify = true;

        private final Map<BlockPos, Long> spawners = new HashMap<>();
        private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
        private int perTick = 16;
        private int ticks;
        private int pendingAlerts;
        private BlockPos pendingPos;
        private boolean initialized;

        @Override public void clear() {
            spawners.clear();
            queue.clear();
            perTick = 16;
            ticks = 0;
            pendingAlerts = 0;
            pendingPos = null;
            initialized = false;
        }

       private void onEnable(MinecraftClient mc) {
          this.spawners.clear();
          this.ticks = 0;

          for (WorldChunk chunk : BedrockVoidEsp.loadedChunks(mc)) {
             this.scan(mc, chunk, false);
          }
       }

       public void onChunkLoad(MinecraftClient mc, int x, int z) {
          if (!enabled() || !initialized || mc.world == null) return;
          var chunk = mc.world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
          if (chunk != null) this.scan(mc, chunk, true);
       }

       public void onBlockUpdate(MinecraftClient mc, BlockPos pos, BlockState oldState, BlockState newState) {
          if (!enabled() || !initialized) return;
          if (newState.isOf(Blocks.SPAWNER)) {
             this.found(mc, pos.toImmutable(), true);
          } else if (oldState.isOf(Blocks.SPAWNER)) {
             this.spawners.remove(pos);
          }
       }

       public void updateAlerts(MinecraftClient mc) {
          if (!enabled() || mc.world == null || mc.player == null) return;
          if (!initialized) {
             onEnable(mc);
             initialized = true;
          }
          if (this.ticks % 60 == 0) {
             this.flushAlerts(mc);
          }

          this.ticks++;
          if (mc.player != null && mc.world != null) {
             if (this.queue.isEmpty() && this.ticks % 100 == 0) {
                for (WorldChunk chunk : BedrockVoidEsp.loadedChunks(mc)) {
                   this.queue.add(chunk.getPos());
                }

                this.perTick = Math.max(16, (this.queue.size() + 37) / 38);
             }

             for (int i = 0; i < this.perTick && !this.queue.isEmpty(); i++) {
                ChunkPos pos = this.queue.poll();
                var chunk = mc.world.getChunkManager().getChunk(pos.x, pos.z, ChunkStatus.FULL, false);
                if (chunk != null) {
                   this.scan(mc, chunk, true);
                }
             }

             if (this.ticks % 40 == 0) {
                ChunkPos center = mc.player.getChunkPos();
                int range = mc.options.getClampedViewDistance() + 2;
                Iterator<BlockPos> it = this.spawners.keySet().iterator();

                while (it.hasNext()) {
                   BlockPos pos = it.next();
                   if (Math.abs((pos.getX() >> 4) - center.x) <= range && Math.abs((pos.getZ() >> 4) - center.z) <= range) {
                      if (mc.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
                         && !mc.world.getBlockState(pos).isOf(Blocks.SPAWNER)) {
                         it.remove();
                      }
                   } else {
                      it.remove();
                   }
                }
             }
          }
       }

       private void scan(MinecraftClient mc, WorldChunk chunk, boolean alert) {
          for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
             if (blockEntity instanceof MobSpawnerBlockEntity) {
                this.found(mc, blockEntity.getPos().toImmutable(), alert);
             }
          }
       }

       private void found(MinecraftClient mc, BlockPos pos, boolean alert) {
          if (this.spawners.putIfAbsent(pos, System.currentTimeMillis()) == null && alert && this.notify) {
             this.pendingAlerts++;
             if (this.pendingPos == null
                || mc.player != null && mc.player.squaredDistanceTo(pos.toCenterPos()) < mc.player.squaredDistanceTo(this.pendingPos.toCenterPos())) {
                this.pendingPos = pos;
             }
          }
       }

       private void flushAlerts(MinecraftClient mc) {
          if (this.pendingAlerts != 0 && this.pendingPos != null) {
             if (this.pendingAlerts == 1) {
                info(mc, "Spawner found at %d, %d, %d", this.pendingPos.getX(), this.pendingPos.getY(), this.pendingPos.getZ());
             } else {
                info(mc,
                   "%d spawners found, closest at %d, %d, %d",
                   this.pendingAlerts,
                   this.pendingPos.getX(),
                   this.pendingPos.getY(),
                   this.pendingPos.getZ()
                );
             }

             this.pendingAlerts = 0;
             this.pendingPos = null;
          }
       }

        private static void info(MinecraftClient mc, String message, Object... args) {
            mc.player.sendMessage(net.minecraft.text.Text.literal("[Cinder Client] " + message.formatted(args)), false);
        }

        private final ProfileColor beamColor = new ProfileColor("Color", "Color of the spawner beam.", 0xFFAA6EFF);
        SpawnerBeam(Index index) {
            super("spawner_beam", View.SPAWNERS, index, 0xAA6EFF);
            throughWalls = true;
        }

   public void renderOriginal(VisualContext context, Render3D renderer) {
      if (!this.spawners.isEmpty()) {
         long now = System.currentTimeMillis();
         renderer.setDepthTest(!this.throughWalls);

         for (Map.Entry<BlockPos, Long> entry : this.spawners.entrySet()) {
            BlockPos pos = entry.getKey();
            var center = new VisualContext.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (context.self().position().distanceSq(center) > (double)range * range) continue;
            double appear = Math.min(1.0, (now - entry.getValue()) / 900.0);
            appear = 1.0 - Math.pow(1.0 - appear, 3.0);
            double phase = (pos.getX() * 0.37 + pos.getZ() * 0.61) % (Math.PI * 2);
            double wave = this.pulse ? 0.5 + 0.5 * Math.sin(now / 1000.0 * Math.PI * 2.0 / 2.4 + phase) : 0.5;
            Color base = this.rainbow ? Color.rainbow(phase / (Math.PI * 2), 0.12, 0.75F, 1.0F, 255) : beamColor.read(color, 255);
            double cx = pos.getX() + 0.5;
            double cz = pos.getZ() + 0.5;
            double bottom = pos.getY() + 1;
            double top = bottom + this.beamHeight * appear;
            double radius = this.beamWidth / 20.0 * (0.9 + 0.1 * wave);
            renderer.beam(cx, cz, bottom, top, radius, base.scaleAlpha(appear), 0.75 + 0.25 * wave);
            if (this.outline) {
               renderer.boxSides(
                  pos.getX(),
                  pos.getY(),
                  pos.getZ(),
                  pos.getX() + 1,
                  pos.getY() + 1,
                  pos.getZ() + 1,
                  base.scaleAlpha(0.14 * appear)
               );
               renderer.setLineWidth(2.0F + (float)wave);
               renderer.boxLines(
                  pos.getX(),
                  pos.getY(),
                  pos.getZ(),
                  pos.getX() + 1,
                  pos.getY() + 1,
                  pos.getZ() + 1,
                  base.scaleAlpha(appear)
               );
            }

            if (this.tracers) {
               renderer.tracer(cx, pos.getY() + 0.5, cz, base.scaleAlpha(0.8 * appear));
            }
         }

         renderer.setLineWidth(2.0F);
         renderer.setDepthTest(false);
      }
   }
    }

    private static void tracer(VisualRenderer renderer, VisualContext context, BlockPos pos, int color, boolean throughWalls) {
        renderer.lineDepth(context.camera(), new VisualContext.Vec3(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5),
                1, color, .75f, throughWalls);
    }

    static void outline(VisualRenderer renderer, VisualContext.Vec3 low, VisualContext.Vec3 high,
                                int color, float alpha, boolean throughWalls) {
        outline(renderer, low, high, color, alpha, throughWalls, 1.5f);
    }

    static void outline(VisualRenderer renderer, VisualContext.Vec3 low, VisualContext.Vec3 high,
                                int color, float alpha, boolean throughWalls, float width) {
        var corners = new VisualContext.Vec3[8];
        for (int i = 0; i < 8; i++) corners[i] = new VisualContext.Vec3(
                (i & 1) == 0 ? low.x() : high.x(), (i & 2) == 0 ? low.y() : high.y(),
                (i & 4) == 0 ? low.z() : high.z());
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
                if ((i & bit) == 0) renderer.lineDepth(corners[i], corners[i | bit], width, color, alpha, throughWalls);
            }
        }
    }

    public static final class Survey extends BaseFinderModule {
        private final View kind;
        private final Index shared;

        Survey(String id, View kind, Index shared, int color) {
            super(id, kind, shared, color);
            this.kind = kind;
            this.shared = shared;
        }

        void draw(VisualContext context, VisualRenderer renderer) {
            if (shared.world == null) return;
            var chunks = shared.world.getChunkManager();
            var position = context.self().position();
            int drawn = 0;
            for (var entry : shared.survey.entrySet()) {
                long key = entry.getKey();
                if (!chunks.isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key))) continue;
                for (var mark : entry.getValue()) {
                    if (mark.kind != kind || mark.center.distanceSq(position) > range * range) continue;
                    var low = mark.center.add(-.49, -.49, -.49);
                    var high = mark.center.add(.49, .49, .49);
                    renderer.boxSides(low, high, 0xFF000000 | color, .32f, throughWalls);
                    if (++drawn == 128) return;
                }
            }
        }
    }

    private record Mark(View kind, VisualContext.Vec3 center) {}

    private record Observation(BlockPos pos, boolean storage, boolean spawner, String type, net.minecraft.block.BlockState state) {}

    static final class Index {
        private static final int SURVEY_MARK_LIMIT = 96;
        private final LoadedChunkScan work = new LoadedChunkScan();
        private final Map<Long, List<Observation>> chunks = new HashMap<>();
        private final Map<Long, List<Mark>> survey = new HashMap<>();
        private ClientWorld world;
        private int surveyCursor;
        private int surveyY = Integer.MIN_VALUE;
        private int surveySignature;
        private float surveyRange;
        private int centerX, centerZ;
        private boolean storage, spawners;

        void survey(MinecraftClient client, BlockDiscoveryModule settings, boolean blocks, boolean light, boolean shafts, float range, long deadline) {
            if (world == null || !(blocks || light || shafts)) {
                survey.clear();
                surveyCursor = 0;
                return;
            }
            int y = Math.floorDiv(client.player.getBlockY(), 8) * 8;
            int signature = (blocks ? settings.blockFilter.ordinal() * 8 + 4 : 0) + (light ? 2 : 0) + (shafts ? 1 : 0);
            int chunkRadius = (int) Math.ceil(range / 16.0);
            int gridWidth = 2 * chunkRadius + 1;
            if (y != surveyY || signature != surveySignature || range != surveyRange) {
                survey.clear();
                surveyCursor = 0;
                surveyY = y;
                surveySignature = signature;
                surveyRange = range;
            }
            int enabledKinds = (blocks ? 1 : 0) + (light ? 1 : 0) + (shafts ? 1 : 0);
            int marksPerKind = SURVEY_MARK_LIMIT / enabledKinds;
            var pos = new BlockPos.Mutable();
            for (int scan = 0; scan < Math.max(1, Math.min(4, settings.surveyChunksPerTick)); scan++) {
                // Each active lane advances at least one chunk. Never stop halfway through a chunk.
                if (scan > 0 && deadline != Long.MAX_VALUE && System.nanoTime() >= deadline) break;
                int offset = surveyCursor;
                surveyCursor = (surveyCursor + 1) % (gridWidth * gridWidth);
                int chunkX = centerX + offset % gridWidth - chunkRadius;
                int chunkZ = centerZ + offset / gridWidth - chunkRadius;
                long key = ChunkPos.toLong(chunkX, chunkZ);
                if (!(world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) instanceof WorldChunk chunk)) {
                    survey.remove(key);
                    continue;
                }
                List<Mark> marks = new ArrayList<>();
                int blockSlots = blocks ? marksPerKind : 0;
                int lightSlots = light ? marksPerKind : 0;
                int shaftSlots = shafts ? marksPerKind : 0;
                int minY = Math.max(world.getBottomY() + 1, y - 8);
                int maxY = Math.min(world.getTopYInclusive() - 4, y + 15);
                for (int x = chunkX * 16; x < chunkX * 16 + 16; x++) {
                    for (int z = chunkZ * 16; z < chunkZ * 16 + 16; z++) {
                        for (int height = minY; height <= maxY && marks.size() < SURVEY_MARK_LIMIT; height++) {
                            boolean lightSample = lightSlots > 0 && height < 0 && ((x | z | height) & 3) == 0;
                            if (blockSlots == 0 && shaftSlots == 0 && !lightSample) continue;
                            pos.set(x, height, z);
                            var state = chunk.getBlockState(pos);
                            if (blockSlots > 0 && matches(settings.blockFilter, state)) {
                                add(marks, View.BLOCKS, x, height, z);
                                blockSlots--;
                            }
                            if (!state.isAir()) continue;
                            if (lightSample && world.getLightLevel(net.minecraft.world.LightType.BLOCK, pos) >= 7) {
                                add(marks, View.LIGHT, x, height, z);
                                lightSlots--;
                            }
                            if (shaftSlots > 0 && (x & 15) > 0 && (x & 15) < 15 && (z & 15) > 0 && (z & 15) < 15
                                    && shaft(chunk, pos, x, height, z)) {
                                add(marks, View.SHAFTS, x, height, z);
                                shaftSlots--;
                            }
                        }
                    }
                }
                if (marks.isEmpty()) survey.remove(key);
                else survey.put(key, marks);
            }
        }

        private static void add(List<Mark> marks, View kind, int x, int y, int z) {
            if (marks.size() < SURVEY_MARK_LIMIT) marks.add(new Mark(kind, new VisualContext.Vec3(x + .5, y + .5, z + .5)));
        }

        private static boolean shaft(WorldChunk chunk, BlockPos.Mutable pos, int x, int y, int z) {
            if (chunk.getBlockState(pos.set(x, y - 1, z)).isAir()) return false;
            for (int h = y; h < y + 4; h++) {
                if (!chunk.getBlockState(pos.set(x, h, z)).isAir()
                        || !chunk.getBlockState(pos.set(x + 1, h, z)).isOpaque()
                        || !chunk.getBlockState(pos.set(x - 1, h, z)).isOpaque()
                        || !chunk.getBlockState(pos.set(x, h, z + 1)).isOpaque()
                        || !chunk.getBlockState(pos.set(x, h, z - 1)).isOpaque()) return false;
            }
            return true;
        }

        private static boolean matches(BlockFilter filter, net.minecraft.block.BlockState state) {
            if (filter == BlockFilter.HIVES)
                return (state.isOf(net.minecraft.block.Blocks.BEEHIVE) || state.isOf(net.minecraft.block.Blocks.BEE_NEST))
                        && state.get(net.minecraft.state.property.Properties.HONEY_LEVEL) == 5;
            if (filter == BlockFilter.BUILDING)
                return state.isOf(net.minecraft.block.Blocks.CRAFTING_TABLE) || state.isOf(net.minecraft.block.Blocks.BRICKS)
                        || state.isOf(net.minecraft.block.Blocks.OBSIDIAN);
            return state.isIn(net.minecraft.registry.tag.BlockTags.DIAMOND_ORES)
                    || state.isIn(net.minecraft.registry.tag.BlockTags.GOLD_ORES)
                    || state.isIn(net.minecraft.registry.tag.BlockTags.IRON_ORES)
                    || state.isOf(net.minecraft.block.Blocks.ANCIENT_DEBRIS);
        }

        boolean specialized(Observation observation) {
            return storage && observation.storage || spawners && observation.spawner;
        }

        void reset() {
            chunks.clear();
            survey.clear();
            surveyCursor = 0;
            work.clear();
            world = null;
        }

        void update(MinecraftClient client, boolean active, boolean storage, boolean spawners, int radius, boolean collectEntities, long deadline) {
            ClientWorld next = active && client.player != null ? client.world : null;
            if (next != world) {
                reset();
                world = next;
            }
            this.storage = storage;
            this.spawners = spawners;
            if (world == null) return;
            ChunkPos center = client.player.getChunkPos();
            if (center.x != centerX || center.z != centerZ) {
                centerX = center.x;
                centerZ = center.z;
                surveyCursor = 0;
                int chunkRadius = (int) Math.ceil(surveyRange / 16.0);
                survey.keySet().removeIf(key -> Math.abs(ChunkPos.getPackedX(key) - centerX) > chunkRadius
                        || Math.abs(ChunkPos.getPackedZ(key) - centerZ) > chunkRadius);
            }
            if (!collectEntities) {
                chunks.clear();
                work.clear();
                return;
            }
            for (int i = 0; i < 12; i++) {
                if (i > 0 && deadline != Long.MAX_VALUE && System.nanoTime() >= deadline) break;
                var chunk = work.next(world, center, radius);
                if (chunk == null) break;
                long key = chunk.getPos().toLong();
                List<Observation> found = new ArrayList<>();
                chunk.getBlockEntities().forEach((pos, entity) -> {
                    if (!entity.isRemoved() && found.size() < 256) {
                        found.add(new Observation(pos.toImmutable(), entity instanceof net.minecraft.inventory.Inventory
                                || entity instanceof net.minecraft.block.entity.EnderChestBlockEntity,
                                entity instanceof MobSpawnerBlockEntity,
                                net.minecraft.registry.Registries.BLOCK_ENTITY_TYPE.getId(entity.getType()).getPath(),
                                entity.getCachedState()));
                    }
                });
                if (found.isEmpty()) chunks.remove(key);
                else chunks.put(key, found);
                work.complete();
            }
            chunks.keySet().removeIf(key -> work.outside(key)
                    || !world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
        }
    }

    public static final class BlockDiscoveryModule extends VisualModule {
        public BlockFilter blockFilter = BlockFilter.ORES;
        public int surveyChunksPerTick = 1;
        public int notificationIntervalTicks = 20;
        public boolean notifyStorage = true;
        public boolean notifySpawners = true;
        private final Index index;
        private final Set<BlockPos> seen = new HashSet<>();
        private ClientWorld world;
        private int ticks;

        BlockDiscoveryModule(Index index) { this.index = index; }
        @Override public String id() { return "block_discovery"; }
        @Override public void clear() {
            seen.clear();
            world = null;
            ticks = 0;
        }

        void update(MinecraftClient client) {
            if (!enabled() || client.player == null || client.world == null) return;
            if (world != client.world) {
                clear();
                world = client.world;
            }
            if (++ticks % Math.max(1, notificationIntervalTicks) != 0 || seen.size() >= 8192) return;
            for (var entries : index.chunks.values()) {
                for (var observation : entries) {
                    if (!observation.pos.isWithinDistance(client.player.getBlockPos(), 64)) continue;
                    boolean spawner = observation.spawner && notifySpawners;
                    if ((spawner || observation.storage && notifyStorage) && seen.add(observation.pos)) {
                        var pos = observation.pos;
                        CinderNotifications.push("Block Discovery", (spawner ? "Spawner" : "Storage")
                                + " observed at " + pos.toShortString(), CinderNotifications.Type.SUCCESS);
                        return;
                    }
                }
            }
        }
    }

    public static void prioritizeChunk(VisualRegistry registry, int x, int z) {
        ((BaseFinderModule) registry.get("block_entity_finder")).index.work.prioritize(x, z);
    }

    public static void resetIndex(VisualRegistry registry) {
        ((BaseFinderModule) registry.get("block_entity_finder")).index.reset();
    }

    public static void update(MinecraftClient client, VisualRegistry registry, long deadline) {
        var entities = (BlockEntityEsp) registry.get("block_entity_finder");
        
        var storageFinder = (StorageEsp) registry.get("storage_finder");
        boolean storage = storageFinder.enabled();
        var spawnerBeam = (SpawnerBeam) registry.get("spawner_beam");
        boolean spawners = spawnerBeam.enabled();
        var notices = (BlockDiscoveryModule) registry.get("block_discovery");
        var blockSurvey = (Survey) registry.get("block_survey");
        var lightSurvey = (Survey) registry.get("light_survey");
        var shaftSurvey = (Survey) registry.get("shaft_survey");
        boolean blocks = blockSurvey.enabled();
        boolean light = lightSurvey.enabled();
        boolean shafts = shaftSurvey.enabled();
        float surveyRange = Math.clamp(Math.max(blocks ? blockSurvey.range : 0,
                Math.max(light ? lightSurvey.range : 0, shafts ? shaftSurvey.range : 0)), 16, 128);
        int radius = 8;
        if (entities.enabled()) radius = Math.max(radius, (int)Math.ceil(Math.clamp(entities.range, 16, 256) / 16) + 1);
        if (storage) radius = Math.max(radius, (int)Math.ceil(Math.clamp(storageFinder.range, 16, 256) / 16) + 1);
        radius = Math.min(radius, client.options.getClampedViewDistance() + 1);
        // Imported entity/storage/spawner modules own their own observations through LegacyBridge.
        // The native index is needed only for independent discovery and survey modules.
        ((BaseFinderModule) entities).index.update(client, notices.enabled() || blocks || light || shafts,
                storage, spawners, radius, notices.enabled(), deadline);
        ((BaseFinderModule) entities).index.survey(client, notices, blocks, light, shafts, surveyRange, deadline);
        
        
        notices.update(client);
    }
}



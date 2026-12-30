package dev.cinder.basefinding.parity.modules;

import dev.cinder.basefinding.parity.gui.Notifications;
import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.setting.BlockListSetting;
import dev.cinder.basefinding.parity.setting.BoolSetting;
import dev.cinder.basefinding.parity.setting.IntSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import dev.cinder.basefinding.parity.util.ChunkScanner;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;

public class BlockNotifier extends Module {
   private final BlockListSetting blocks = (BlockListSetting)this.add(
         new BlockListSetting(
            "Blocks",
            "Click to pick the blocks that trigger a notification.",
            Blocks.SPAWNER,
            Blocks.ANCIENT_DEBRIS,
            Blocks.DIAMOND_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE
         )
      )
      .onChanged(v -> this.targets = v);
   private final Setting<Integer> minCount = this.add(new IntSetting("Min Count", "Blocks of one type needed in a chunk before you get notified.", 1, 1, 64));
   private final Setting<Boolean> placed = this.add(new BoolSetting("Placed Blocks", "Also notify when a picked block gets placed near you.", true));
   private final Setting<Boolean> chat = this.add(new BoolSetting("Chat Message", "Also writes the find into the chat.", false));
   private final Set<BlockPos> known = ConcurrentHashMap.newKeySet();
   private final Map<Block, Long> lastNotify = new ConcurrentHashMap<>();
   private final ChunkScanner scanner = new ChunkScanner("BlockNotifier", this::scan);
   private volatile Set<Block> targets = Set.of();
   private volatile int regionRow = -1;
   private volatile int regionCol = -1;
   private int rescanIn = -1;
   private long notificationSession;

   public BlockNotifier() {
      super("Block Notifier", "Notifies you when blocks you picked show up.", Category.BASE_FINDING);
   }

   @Override
   public void onEnable() {
      this.targets = this.blocks.get();
      this.known.clear();
      this.lastNotify.clear();
      this.updateRegion();
      this.rescanIn = -1;
      this.notificationSession++;
      this.scanner.start();
   }

   @Override
   public void onTick() {
      int row = this.regionRow;
      int col = this.regionCol;
      this.updateRegion();
      if (row >= 0 && (row != this.regionRow || col != this.regionCol)) {
         this.rescanIn = 60;
      }

      if (this.rescanIn > 0 && --this.rescanIn == 0) {
         this.rescanIn = -1;
         this.scanner.submitLoaded();
      }
   }

   private void updateRegion() { this.regionRow = -1; this.regionCol = -1; } private boolean otherRegion(BlockPos pos) { return false; }

   @Override
   public void onDisable() {
      this.notificationSession++;
      this.scanner.stop();
      this.known.clear();
      this.lastNotify.clear();
   }

   @Override
   public void onGameLeft() {
      this.known.clear();
   }

   @Override
   public void onChunkLoad(WorldChunk chunk) {
      this.scanner.submit(chunk);
   }

   private void scan(WorldChunk chunk) {
      Set<Block> wanted = this.targets;
      if (!wanted.isEmpty()) {
          Map<BlockPos, Block> observations = new java.util.LinkedHashMap<>();
         ChunkSection[] sections = chunk.getSectionArray();
         int bottom = chunk.getBottomY();

         for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section != null && !section.isEmpty() && section.hasAny(state -> wanted.contains(state.getBlock()))) {
               int baseY = bottom + i * 16;

               for (int x = 0; x < 16; x++) {
                  for (int y = 0; y < 16; y++) {
                     for (int z = 0; z < 16; z++) {
                        Block block = section.getBlockState(x, y, z).getBlock();
                        if (wanted.contains(block)) {
                           BlockPos pos = new BlockPos(chunk.getPos().getStartX() + x, baseY + y, chunk.getPos().getStartZ() + z);
                            if (!this.otherRegion(pos)) observations.put(pos, block);
                        }
                     }
                  }
               }
            }
         }

          this.scanner.publish(() -> {
             if (this.known.size() > 100000) this.known.clear();
             Map<Block, Integer> counts = new HashMap<>();
             Map<Block, BlockPos> first = new HashMap<>();
             observations.forEach((pos, block) -> {
                if (this.targets.contains(block) && !this.otherRegion(pos) && this.known.add(pos)) {
                   counts.merge(block, 1, Integer::sum);
                   first.putIfAbsent(block, pos);
                }
             });
             for (Entry<Block, Integer> entry : counts.entrySet())
                if (entry.getValue() >= this.minCount.get()) this.notifyFound(entry.getKey(), entry.getValue(), first.get(entry.getKey()));
          });
      }
   }

   private void notifyFound(Block block, int count, BlockPos pos) {
      long now = System.currentTimeMillis();
      Long last = this.lastNotify.get(block);
      if (last == null || now - last >= 1500L) {
         this.lastNotify.put(block, now);
         var source = mc.world;
         long session = this.notificationSession;
         mc.execute(
            () -> {
               if (this.isActive() && mc.player != null && source != null && mc.world == source && this.notificationSession == session) {
                  if (this.targets.contains(block) && source.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
                        && !this.otherRegion(pos) && source.getBlockState(pos).isOf(block)) {
                     int distance = (int)Math.round(Math.sqrt(mc.player.getBlockPos().getSquaredDistance(pos)));
                     String name = block.getName().getString();
                     String message = (count > 1 ? count + "x " : "")
                        + name
                        + " at "
                        + pos.getX()
                        + " "
                        + pos.getY()
                        + " "
                        + pos.getZ()
                        + " ("
                        + distance
                        + "m)";
                     Notifications.push("Block Found", message, Notifications.Type.SUCCESS);
                     if (this.chat.get()) {
                        this.info(message);
                     }
                  } else {
                     this.known.remove(pos);
                  }
               }
            }
         );
      }
   }

   @Override
   public void onBlockUpdate(BlockPos pos, BlockState oldState, BlockState newState) {
      if (this.placed.get() && this.targets.contains(newState.getBlock()) && oldState.getBlock() != newState.getBlock()) {
         BlockPos immutable = pos.toImmutable();
         if (!this.otherRegion(immutable) && this.known.add(immutable)) {
            this.notifyFound(newState.getBlock(), 1, immutable);
         }
      }
   }

   @Override
   public String getInfoString() {
      return String.valueOf(this.blocks.get().size());
   }
}

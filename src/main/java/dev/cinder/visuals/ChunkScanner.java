package dev.cinder.visuals;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.chunk.WorldChunk;

final class ChunkScanner {
   private final dev.cinder.basefinding.parity.util.ChunkScanner delegate;
   public ChunkScanner(String name, Consumer<WorldChunk> task) {
      delegate = new dev.cinder.basefinding.parity.util.ChunkScanner(name, task);
   }
   public void start() { delegate.start(); }
   public void stop() { delegate.stop(); }
   public void submit(WorldChunk chunk) { delegate.submit(chunk); }
   public void submitLoaded() { delegate.submitLoaded(); }
   public void publish(Runnable result) { delegate.publish(result); }
   public static List<WorldChunk> loadedChunks() { return dev.cinder.basefinding.parity.util.ChunkScanner.loadedChunks(); }
}

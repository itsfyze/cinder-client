/* SoberClient Free/Violet, GPL-3.0-or-later: Fly.java Abilities branch. */
package dev.cinder.acoff.source;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import net.minecraft.server.network.ServerPlayerEntity;
public final class Fly extends BusModule {
   private float speed = 0.1F;
   public Fly(){super("fly","Fly","Server-owned Abilities flight in private worlds.",ModuleCategory.MOVEMENT);}
   public void configure(float value){speed = Math.clamp(value, 0F, 10F);}
   public void onPostTick(ServerPlayerEntity player) {
      if (!player.isSpectator()) {
            net.minecraft.entity.player.PlayerAbilities abilities = player.getAbilities();
            abilities.setFlySpeed(speed);
            abilities.allowFlying = true;
            if (!abilities.creativeMode) {
               abilities.flying = true;
            }
         }
   }
}

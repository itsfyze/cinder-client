package dev.cinder.expansion.source;

import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.module.Category;
import dev.cinder.basefinding.parity.setting.BoolSetting;
import dev.cinder.basefinding.parity.setting.Setting;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import java.util.*;

/** Supported portion of SoberClient Free AntiVanish (Violet, GPL-3.0-or-later).
 * Original five-tick scan cadence, 64 block sensor range, and announcement rate limiting.
 * Only explicitly listed players with a normal server-provided invisibility effect are eligible.
 * Does not infer vanish status or report hidden staff, use probes, or correlate side channels.
 */
public final class AntiVanish extends Module {
    private final Setting<Boolean> notifications=this.add(new BoolSetting("Notifications","Report explicit invisibility effects on listed players; does not detect vanished staff.",true));
    private final Map<UUID,Long> announceCooldowns=new HashMap<>();
    private final Deque<Long> announceTimes=new ArrayDeque<>();
    private int tickCounter;
    public AntiVanish(){super("Anti Vanish","Monitor explicitly supplied visibility status; hidden staff are not detected.",Category.VISUALS);}
    @Override public void onEnable(){resetRuntime();}
    @Override public void onDisable(){resetRuntime();}
    @Override public void onGameLeft(){resetRuntime();}
    private void resetRuntime(){announceCooldowns.clear();announceTimes.clear();tickCounter=0;}
    @Override public void onTick(){
        if(mc.player==null || mc.world==null || mc.getNetworkHandler()==null){resetRuntime();return;}
        if(++tickCounter%5==0 && notifications.get())scanInvisiblePlayers();
    }
    private void scanInvisiblePlayers(){
        double rangeSq=64.0*64.0;
        for(PlayerEntity player:mc.world.getPlayers()){
            if(player!=null && player!=mc.player && player.isInvisible()
                && player.squaredDistanceTo(mc.player)<=rangeSq
                && mc.getNetworkHandler().getPlayerListEntry(player.getUuid())!=null
                && mc.getNetworkHandler().getListedPlayerListEntries().stream().anyMatch(entry->entry.getProfile().id().equals(player.getUuid()))
                && player.hasStatusEffect(StatusEffects.INVISIBILITY)){
                announceTrigger(player,"Invisible Entity: metadata flag (explicit invisibility effect)");
            }
        }
    }
    private void announceTrigger(PlayerEntity player,String reason){
        long now=System.currentTimeMillis();
        announceCooldowns.entrySet().removeIf(entry->now-entry.getValue()>20_000L);
        Long last=announceCooldowns.get(player.getUuid());
        if(last!=null && now-last<5000L)return;
        while(!announceTimes.isEmpty() && now-announceTimes.peekFirst()>4000L)announceTimes.removeFirst();
        if(announceTimes.size()<6){
            announceCooldowns.put(player.getUuid(),now);announceTimes.addLast(now);
            warning(reason+" ("+player.getGameProfile().name()+")");
        }
    }
    @Override public boolean showInHud(){return false;}
}

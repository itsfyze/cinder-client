package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.Vec3;
public record VisualEvent(Type type,Vec3 position,Vec3 secondary,int entityId,long timestampMs){
 public enum Type{HIT,KILL,TOTEM_POP,BLOCK_MINE,BLOCK_BREAK,BLOCK_PLACE,EXPLOSION,
 SHIELD_BLOCK,SHIELD_BREAK,PROJECTILE_IMPACT,PEARL_IMPACT,TELEPORT_DEPARTURE,
 TELEPORT_ARRIVAL,ITEM_PICKUP,INSPECT_TRIGGER}
}

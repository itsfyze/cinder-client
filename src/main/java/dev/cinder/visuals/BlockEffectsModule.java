package dev.cinder.visuals;
import dev.cinder.visuals.VisualContext.Vec3;
public final class BlockEffectsModule extends VisualModule {
 public boolean highlight=true,mining=true,breaking=true,placement=true,explosions=true,particles=true;
 public boolean blockOutline = false;
 public int outlineColor = 0xFFFFFF;
 public boolean useThemeColor = true;
 public float outlineWidth = 2f;
 public float outlineOpacity = 0.9f;
 public boolean fillEnabled = false;
 public float fillOpacity = 0.16f;
 public boolean smoothTransition = true;
 public int amount=12;
 public float intensity=1f,duration=1f;
 @Override public String id(){return "block_effects";}
 @Override public void event(VisualEvent e,VisualContext c,VisualRenderer r){
  if(e.position()==null)return;
  boolean active=switch(e.type()){
   case BLOCK_MINE->mining;case BLOCK_BREAK->breaking;
   case BLOCK_PLACE->placement;case EXPLOSION->explosions;default->false;};
  if(!active)return;
  boolean explosion=e.type()==VisualEvent.Type.EXPLOSION;
  Vec3 base=explosion?e.position():e.position().add(.5,0,.5);
  if(highlight)r.ring(base.add(0,.04,0),.68f,.05f,EffectMath.CYAN,Math.min(1f,intensity));
  if(particles)EffectMath.burst(r,explosion?base:base.add(0,.5,0),amount,.4f,(int)(650*duration),
                              EffectMath.PURPLE,e.timestampMs(),.08*intensity);
 }
}

package dev.cinder.visuals;
/** No keybinding is registered here. Cinder's own key manager fires INSPECT_TRIGGER. */
public final class InspectModule extends VisualModule {
 public enum Hand{MAIN_HAND,OFF_HAND,BOTH}
 public enum Variation{RANDOM,FLIP,ROLL,CLEAN,TWIRL,SHOWCASE,PALM_SPIN,BUTTERFLY,ENCORE,HELIX,OCTANE}
 public Hand hand=Hand.MAIN_HAND;
 public Variation variation=Variation.RANDOM;
 public float speed=1.57f;
 public boolean toggle=true;
 public String suggestedKey="Z";
 private long since=-1;
 private net.minecraft.item.ItemStack main;
 private net.minecraft.item.ItemStack off;

 public void begin(net.minecraft.item.ItemStack main, net.minecraft.item.ItemStack off) {
  if (since < 0) return;
  this.main = main.copy();
  this.off = off.copy();
 }

 public void apply(long nowMs, boolean mainHand, net.minecraft.item.ItemStack stack, int side, float equip,
                   net.minecraft.client.util.math.MatrixStack matrices) {
  if (!enabled() || since < 0 || (mainHand ? hand == Hand.OFF_HAND : hand == Hand.MAIN_HAND)) return;
  var original = mainHand ? main : off;
  if (original == null || !net.minecraft.item.ItemStack.areItemsAndComponentsEqual(stack, original)) {
   clear();
   return;
  }
  double progress = (nowMs - since) / 1000.0 * Math.max(.05, speed);
  if (progress >= 1) {
   clear();
   return;
  }
  if (progress <= 0 || stack.isEmpty()) return;
  if (activeVariation == Variation.FLIP || activeVariation == Variation.ROLL) {
   Pose pose = pose(nowMs);
   matrices.translate(0, 0, pose.translationZ());
   matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(pose.pitch()));
   matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(side * pose.yaw()));
   matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(side * pose.roll()));
   return;
  }
  boolean sword = stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS);
  if (!sword && activeVariation != Variation.PALM_SPIN) return;
  InspectKeyframes.apply(activeVariation, progress, side, equip, sword, stack.getItem() instanceof net.minecraft.item.BlockItem, matrices);
 }
 private Variation activeVariation=Variation.FLIP;
 public record Pose(float pitch,float yaw,float roll,float translationZ){}
 @Override public String id(){return "inspect";}
 @Override public void clear(){
  since=-1;
  main=off=null;
 }
 @Override public void event(VisualEvent e,VisualContext c,VisualRenderer r){
  if(e.type()!=VisualEvent.Type.INSPECT_TRIGGER)return;
  if (toggle && since >= 0 && (c.nowMs() - since) / 1000.0 * Math.max(.05, speed) < 1) {
   clear();
   return;
  }
  since=c.nowMs();
  activeVariation=variation==Variation.RANDOM
    ? (java.util.concurrent.ThreadLocalRandom.current().nextBoolean()?Variation.FLIP:Variation.ROLL)
    : variation;
 }
 public Pose pose(long nowMs){
  if(!enabled()||since<0)return new Pose(0,0,0,0);
  double time=(nowMs-since)/1000.0*Math.max(.05,speed);
  if(time>=1){since=-1;return new Pose(0,0,0,0);}
  double phase=Math.sin(Math.PI*time);
  return switch(activeVariation){
   case FLIP->new Pose((float)(-65*phase),(float)(12*phase),0,(float)(.09*phase));
   case ROLL->new Pose((float)(-8*phase),(float)(20*phase),(float)(90*phase),(float)(.09*phase));
   default->new Pose(0,0,0,0);
  };
 }
}

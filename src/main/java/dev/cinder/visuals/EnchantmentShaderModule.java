package dev.cinder.visuals;
public final class EnchantmentShaderModule extends VisualModule {
 public enum Mode{PLASMA,NORMAL}
 public Mode mode=Mode.PLASMA;
 public float intensity=.92f,speed=.55f,scale=.69f;
 public int customColor=0xffffffff;
 @Override public String id(){return "enchantment_shader";}
}

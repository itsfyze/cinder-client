package dev.cinder.basefinding.parity.gui;
import dev.cinder.fabric.ui.CinderTheme;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Identifier;
public final class Theme {
   private Theme() {}
   public static boolean liquidGlass(){return ParityNotificationHud.liquidGlass();}
   public static boolean shimmer(){return liquidGlass() && ParityNotificationHud.shimmer();}
   public static int accent(){return CinderTheme.rgb();}
   public static int glassTint(){
      float amount=ParityNotificationHud.glassTint()/100.0F*0.6F;
      return mix(724241,accent(),amount);
   }
   public static int glassRim(){
      float amount=Math.min(1.0F,ParityNotificationHud.glassTint()/100.0F+0.15F)*0.5F;
      return mix(16777215,accent(),amount);
   }
   private static int mix(int from,int to,float amount){
      int r=Math.round((from>>16&255)+((to>>16&255)-(from>>16&255))*amount);
      int g=Math.round((from>>8&255)+((to>>8&255)-(from>>8&255))*amount);
      int b=Math.round((from&255)+((to&255)-(from&255))*amount);
      return r<<16|g<<8|b;
   }
   public static int opacity(int base){
      int start=base>>>24;
      int opacity=ParityNotificationHud.panelOpacity();
      int alpha=opacity<=88?Math.round(start*opacity/88.0F):Math.round(start+(255-start)*(opacity-88)/12.0F);
      return Math.clamp(alpha,0,255)<<24|base&16777215;
   }
   public static Text text(String value){return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("cinder","parity_ubuntu_medium"))));}
}
package dev.cinder.basefinding.parity.gui;
import dev.cinder.basefinding.parity.compat.LegacyBridge;
import dev.cinder.basefinding.parity.module.Module;
import java.util.*;
import net.minecraft.client.MinecraftClient;
public final class BaseFindingCounters {
    private static final Map<Module,Float> PROGRESS=new IdentityHashMap<>();
    private static final Map<Module,String> labels=new IdentityHashMap<>();
    private static final Map<Module,Integer> widths=new IdentityHashMap<>();
    private static long lastFrame;
    private static final List<Module> ordered = new ArrayList<>();
    private BaseFindingCounters(){}
    public record Counter(String label,float progress) {}
    private static int textWidth(String label) {
       return MinecraftClient.getInstance().textRenderer.getWidth(label);
    }
    public static List<Counter> collect(){
       var mc=MinecraftClient.getInstance();
       if(mc.world==null||mc.options.hudHidden||mc.currentScreen!=null||!ParityNotificationHud.moduleCounters()){clear();return List.of();}
       long now=System.nanoTime(); float delta=lastFrame==0?0.05F:Math.min(0.05F,(now-lastFrame)/1.0E9F);lastFrame=now;
       boolean orderingDirty=false;
       float interpolation=1.0F-(float)Math.exp(-delta*13.0F);
       for(Module module:LegacyBridge.allModules()){
          if(!module.showInHud())continue;
          String info=module.isActive()?module.getInfoString():null;
          float target=info!=null&&!info.isBlank()?1.0F:0.0F;
          if(target>0){
             String next=module.name+"  "+info;
             if(!next.equals(labels.get(module))){
                labels.put(module,next); widths.put(module,textWidth(next)); orderingDirty=true;
             }
          }
          float progress=PROGRESS.getOrDefault(module,0.0F);
          progress=progress+(target-progress)*interpolation;
          if(Math.abs(progress-target)<0.002F)progress=target;
          if(progress>0.01F&&labels.containsKey(module)){
             PROGRESS.put(module,progress);
             if(!ordered.contains(module)){ordered.add(module); orderingDirty=true;}
          } else if(target==0){
             ordered.remove(module);labels.remove(module);widths.remove(module);PROGRESS.remove(module);
          } else PROGRESS.put(module,progress);
       }
       if(orderingDirty) ordered.sort(Comparator.<Module>comparingInt(m->widths.getOrDefault(m,0)).reversed().thenComparing(m->m.name));
       List<Counter> result=new ArrayList<>(ordered.size());
       for(Module module:ordered)result.add(new Counter(labels.get(module),PROGRESS.getOrDefault(module,1.0F)));
       return result;
    }
    public static void clear(){PROGRESS.clear();labels.clear();widths.clear();ordered.clear();lastFrame=0;}
}

package dev.cinder.expansion;
import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.expansion.source.*;
import dev.cinder.visuals.*;
import java.util.*;
public final class ExpansionBridge {
    public static final org.slf4j.Logger LOG=dev.cinder.fabric.CinderLog.logger();
    private static final Map<Class<?>,Module> modules=new HashMap<>();
    private static VisualRegistry registry;
    private ExpansionBridge(){}
    public static void attach(VisualRegistry value){registry=value;modules.clear();}
    public static <T extends Module> T add(T module){modules.put(module.getClass(),module);return module;}
    public static <T extends Module> T get(Class<T> type){return type.cast(modules.get(type));}
    public static boolean glintActive(){var g=get(CustomGlint.class);return g!=null&&g.isActive();}
    public static int skyAccent(){
        if(registry!=null && registry.get("ambience") instanceof AmbienceModule a && a.enabled() && a.sky && a.skyMode==AmbienceModule.SkyMode.AURORA)
            return dev.cinder.fabric.ui.CinderTheme.rgb();
        return -1;
    }
    public static int hsvToRgb(float hue,float saturation,float value){
        float r=channel(5,hue,saturation,value),g=channel(3,hue,saturation,value),b=channel(1,hue,saturation,value);return Math.round(r*255.0F)<<16|Math.round(g*255.0F)<<8|Math.round(b*255.0F);
    }
    private static float channel(int n,float h,float s,float v){float k=(n+h*6.0F)%6.0F;return v-v*s*Math.max(0.0F,Math.min(Math.min(k,4.0F-k),1.0F));}
    public static void onResourceReload(){
        reloadStep("Glint validation", GlintCover::invalidateValidation);
        reloadStep("Item aura", ItemAuraRenderer::invalidate);
        reloadStep("Glint atlas", GlintManager::invalidateAtlas);
        reloadStep("Overlay", dev.cinder.basefinding.parity.util.ShaderOverlay::close);
        reloadStep("Counters", dev.cinder.basefinding.parity.gui.BaseFindingCounters::clear);
    }
    private static void reloadStep(String name, Runnable action) {
        try { action.run(); }
        catch (RuntimeException failure) { LOG.warn("Resource reload cleanup failed: {}", name, failure); }
    }
    public static void optionWritten(net.minecraft.client.option.SimpleOption<?> option) {
        var g=get(CustomGlint.class); if(g!=null)g.optionWritten(option);
    }
    public static void retryGlintRestore() {
        var g=get(CustomGlint.class); if(g!=null)g.retryOptionRestore();
    }
    public static void ensure(){
        retryGlintRestore();
        if(glintActive())try{GlintManager.ensure();}catch(RuntimeException e){LOG.warn("Glint restore failed",e);}
    }
}

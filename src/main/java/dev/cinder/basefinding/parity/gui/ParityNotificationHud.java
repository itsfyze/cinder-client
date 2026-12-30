package dev.cinder.basefinding.parity.gui;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
public final class ParityNotificationHud {
    private static JsonObject layout;
    private static int topPixels=6;
    private static final Identifier LOGO=Identifier.of("cinder","branding/window/icon_256.png");
    private ParityNotificationHud() {}
    private static final JsonObject DEFAULTS = createDefaults();
    public static JsonObject defaults() { return DEFAULTS.deepCopy(); }
    private static JsonObject createDefaults() {
        JsonObject d=new JsonObject();
        d.addProperty("displayTime",45); d.addProperty("sound",true); d.addProperty("volume",60);
        d.addProperty("bottomRight",false); d.addProperty("liquidGlass",false); d.addProperty("glassTint",45); d.addProperty("panelOpacity",88); d.addProperty("shimmer",true); d.addProperty("moduleCounters",true); return d;
    }
    public static void attach(JsonObject value) { layout=value; ensureDefaults(); }
    public static void ensureDefaults() {
        if(layout==null)return;
        if(!layout.has("baseFindingNotifications") || !layout.get("baseFindingNotifications").isJsonObject()) layout.add("baseFindingNotifications", defaults());
        JsonObject d=layout.getAsJsonObject("baseFindingNotifications");
        for(var entry:DEFAULTS.entrySet()) if(!d.has(entry.getKey()))d.add(entry.getKey(),entry.getValue());
    }
    private static JsonObject config() {
        if (layout == null) return defaults();
        var current = layout.get("baseFindingNotifications");
        if (current != null && current.isJsonObject()) return current.getAsJsonObject();
        ensureDefaults();
        return layout.getAsJsonObject("baseFindingNotifications");
    }
    private static int integer(String key,int fallback,int min,int max){
        try{return Math.clamp(config().get(key).getAsInt(),min,max);}catch(RuntimeException e){return fallback;}
    }
    private static boolean flag(String key,boolean fallback){
        try{return config().get(key).getAsBoolean();}catch(RuntimeException e){return fallback;}
    }
    static float duration(){return integer("displayTime",45,15,150)/10f;}
    public static boolean sound(){return flag("sound",true);}
    public static int volume(){return integer("volume",60,5,100);}
    public static int displayTime(){return integer("displayTime",45,15,150);}
    public static boolean liquidGlass(){return flag("liquidGlass",false);}
    public static boolean shimmer(){return flag("shimmer",true);}
    public static int glassTint(){return integer("glassTint",45,0,100);}
    public static int panelOpacity(){return integer("panelOpacity",88,10,100);}
    public static boolean moduleCounters(){return flag("moduleCounters",true);}
    public static void setNumber(String key,int value){
       switch(key){case "displayTime" -> config().addProperty(key,Math.clamp(value,15,150));case "volume" -> config().addProperty(key,Math.clamp(value,5,100));case "glassTint" -> config().addProperty(key,Math.clamp(value,0,100));case "panelOpacity" -> config().addProperty(key,Math.clamp(value,10,100));default -> {}}
    }
    public static void setFlag(String key,boolean value){if(java.util.Set.of("sound","bottomRight","liquidGlass","shimmer","moduleCounters").contains(key))config().addProperty(key,value);}
    public static void reset(){if(layout!=null)layout.add("baseFindingNotifications",defaults());}
    static void glass(DrawContext context,int x,int y,int w,int h,int r,float opacity){
       Smooth.liquid(context,x,y,w,h,r,opacity,false,false);
       Smooth.rect(context,x,y,w,h,Math.max(0,Math.min(r,Math.min(w,h)/2)),withAlpha(-2146430958,opacity));
    }
    static int withAlpha(int color,float opacity){return Math.round((color>>>24)*Math.clamp(opacity,0f,1f))<<24|color&16777215;}
    public static boolean bottomRight(){return flag("bottomRight",false);}
    public static void setTopClearance(int value){topPixels=Math.max(6,value);}
    static int topClearance(int left,int right){return topPixels;}
    public static float uiScale(DrawContext var0) {return Math.max(0.3F, var0.getScaledWindowHeight() / 540.0F);}
    static float labelWidth(String var0){return CrispText.width(var0,"geist-semibold.ttf",7.2F,0.18F);}
    static void label(DrawContext var0,String var1,float var2,float var3,int var4){CrispText.draw(var0,var1,"geist-semibold.ttf",var2,var3+7.6F,7.2F,0.18F,var4);}
    static float logoWidth(float height){return height;}
    static float logo(DrawContext context,float x,float y,float height,int color){
        var m=context.getMatrices();m.pushMatrix();m.translate(x,y);m.scale(height/256f,height/256f);
        try{context.drawTexture(RenderPipelines.GUI_TEXTURED,LOGO,0,0,0f,0f,256,256,256,256,256,256,color);}
        finally{m.popMatrix();}
        return height;
    }
}
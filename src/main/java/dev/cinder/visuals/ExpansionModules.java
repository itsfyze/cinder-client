package dev.cinder.visuals;

import dev.cinder.expansion.source.CreamyKeys;
import dev.cinder.expansion.source.StepTiles;
import dev.cinder.expansion.source.CustomGlint;
public final class ExpansionModules {
    private ExpansionModules(){}
    public static final class Keys extends VisualModule {
        public CreamyKeys.Sound keySound=CreamyKeys.Sound.AulaF75;
        public boolean inGame=true,movementKeys=true,releaseSound=false,stereo=true,mouse=true;
        public int cooldown=70,volume=100;
        public String id(){return "creamy_keys";}
    }
    public static final class Tiles extends VisualModule {
        public int duration=1400,color=0xE87AFF,colorAlpha=255;
        public StepTiles.ColorMode colorMode=StepTiles.ColorMode.Custom;
        public boolean fill=true,others=false;
        public String id(){return "step_tiles";}
    }
    public static final class View extends VisualModule {
        public boolean noRain=true,clearWater=true,clearLava=false;
        public String id(){return "clear_view";}
    }
    public static final class Vanish extends VisualModule {
        public boolean notifications=true;
        public String id(){return "anti_vanish";}
    }
    public static final class Typing extends VisualModule {
        public int speed=180,slide=4;
        public boolean pop=true,wave=true,smoothCursor=true,allTextFields=false;
        public String id(){return "animated_typing";}
    }
    public static final class Glint extends VisualModule {
        public CustomGlint.Glint glint=CustomGlint.Glint.Palm;
        public int glintSpeed=50,glintStrength=75,itemColor=0x9D6BFF,itemColorAlpha=255,itemWidth=3,itemGlow=5;
        public boolean fullArmorCover=true,fullItemCover=true,itemAura=true,matchSky=true,itemRainbow=false;
        public String id(){return "custom_glint_v2";}
    }
    public static boolean owns(String id){return java.util.Set.of("creamy_keys","step_tiles","clear_view","anti_vanish","animated_typing","custom_glint_v2").contains(id);}
}

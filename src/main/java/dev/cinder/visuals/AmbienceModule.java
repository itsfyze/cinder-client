package dev.cinder.visuals;
public final class AmbienceModule extends VisualModule {
 public enum SkyMode{AURORA,NORMAL}
 public enum ColorMode{THEME,CUSTOM}
 public SkyMode skyMode=SkyMode.AURORA;
 public ColorMode auroraColors=ColorMode.THEME;
 public boolean sky=true,water=true,fog=true,customTime=true;
 public float skyIntensity=.83f,skySpeed=6.25f,skySoftness=.64f,stars=1f;
 public String skyQuality="High";
 public float waterWaves=3f,waterSpeed=.52f,waterReflection=1f,waterOpacity=.55f,waterClarity=0f,
              waterRefraction=1f,waterFoam=.5f;
 public int waterColor=-1;
 public String waterQuality="Balanced";
 public float fogStart=0f,fogEnd=110f;
 public boolean coverHorizonBand=true;
 public int timeTicks=16000;
 @Override public String id(){return "ambience";}
}

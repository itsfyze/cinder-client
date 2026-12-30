package dev.cinder.visuals;
/**
 * Render suppression switches only. Codex implements relevant cancels at Cinder's
 * existing Fabric rendering callbacks. Does not suppress client/server packets.
 */
public final class RenderOptimizerModule extends VisualModule {
 public boolean hurtCam=true,fire=true,particles=true,backgroundTint=true,fullBright=true,
 removeWeather=true,shortenLoadingScreen=true,noScoreboard=true,noTitle=true,noHotbarText=false;
 @Override public String id(){return "render_optimizer";}
 public boolean hide(String effectName){
  if(!enabled())return false;
  return switch(effectName){
   case "hurt_camera"->hurtCam;case "fire_overlay"->fire;case "particles"->particles;
   case "background_tint"->backgroundTint;case "weather"->removeWeather;
   case "scoreboard"->noScoreboard;case "title"->noTitle;case "hotbar_text"->noHotbarText;
   case "loading_fade"->shortenLoadingScreen;
   default->false;};
 }
 public boolean fullBright(){return enabled()&&fullBright;}
}

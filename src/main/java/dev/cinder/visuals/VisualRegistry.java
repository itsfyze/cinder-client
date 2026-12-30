package dev.cinder.visuals;
import java.util.*;
/** Registry and dispatch for native modules and imported runtime adapters. */
public final class VisualRegistry {
 private final Map<String,VisualModule> modules=new LinkedHashMap<>();
 public void register(VisualModule m){if(modules.putIfAbsent(m.id(),m)!=null)throw new IllegalArgumentException("Duplicate module: "+m.id());}
 public VisualModule get(String id){return modules.get(id);}
 public Collection<VisualModule> all(){return modules.values();}
 private void callbackFailed(VisualModule m,String stage,RuntimeException failure){
  org.slf4j.LoggerFactory.getLogger("Cinder").error("Module {} failed during {}",m.id(),stage,failure);
  try{m.setEnabled(false);}catch(RuntimeException cleanup){failure.addSuppressed(cleanup);org.slf4j.LoggerFactory.getLogger("Cinder").warn("Module cleanup failed: {}",m.id(),cleanup);}
 }
 public void tick(VisualContext c,VisualRenderer r){if(c==null||c.self()==null)return;
  for(VisualModule m:modules.values())if(m.enabled()&&!dev.cinder.basefinding.parity.compat.LegacyBridge.owns(m.id())){r.beginModule(m.id());try{m.tick(c,r);}catch(RuntimeException failure){callbackFailed(m,"tick",failure);}}}
 public void frame(VisualContext c,VisualRenderer r){if(c==null||c.self()==null)return;
  for(VisualModule m:modules.values())if(m.enabled()&&(!dev.cinder.basefinding.parity.compat.LegacyBridge.owns(m.id()) || (m instanceof PlayerEspModule esp && esp.mode==PlayerEspModule.Mode.WIREFRAME))){r.beginModule(m.id());try{m.frame(c,r);}catch(RuntimeException failure){callbackFailed(m,"frame",failure);}}}
 public void event(VisualEvent e,VisualContext c,VisualRenderer r){if(e==null||c==null)return;
  for(VisualModule m:modules.values())if(m.enabled()&&!dev.cinder.basefinding.parity.compat.LegacyBridge.owns(m.id())){r.beginModule(m.id());try{m.event(e,c,r);}catch(RuntimeException failure){callbackFailed(m,"event",failure);}}}
 public void reset(){for(VisualModule m:modules.values())try{m.clear();}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger("Cinder").warn("Module cleanup failed: {}",m.getClass().getSimpleName(),failure);}}
 public static VisualRegistry create(){VisualRegistry reg=new VisualRegistry();
  reg.register(new AmbienceModule());reg.register(new AnimationsModule());reg.register(new BackAccessoriesModule());
  reg.register(new BlockEffectsModule());reg.register(new EnchantmentShaderModule());reg.register(new FireModule());
  reg.register(new HandShaderModule());reg.register(new HitEffectModule());reg.register(new InspectModule());
  reg.register(new ItemEspModule());reg.register(new ItemPhysicsModule());reg.register(new JumpCirclesModule());
  reg.register(new KillEffectModule());reg.register(new NameTagsModule());reg.register(new NoBounceModule());
  reg.register(new ProjectileEffectsModule());reg.register(new RenderOptimizerModule());reg.register(new ShieldEffectsModule());
  reg.register(new TargetRendererModule());reg.register(new TeleportEffectsModule());reg.register(new TotemAnimationModule());
  reg.register(new TrailsModule());reg.register(new WeatherModule());reg.register(new ParticleMultiplierModule());reg.register(new NoHurtCamModule());reg.register(new LowFireModule());reg.register(new FullbrightModule());reg.register(new AspectModule());
  reg.register(new SprintModule());reg.register(new AutoJumpModule());reg.register(new StopMotionModule());
  reg.register(new FakeChatModule());reg.register(new TimeChangerModule());reg.register(new InvMoveModule());reg.register(new TracersModule());reg.register(new AutoToolModule());reg.register(new BreadcrumbsModule());reg.register(new ChatLoggerModule());reg.register(new AutoWeaponModule());reg.register(new STapModule());reg.register(new WTapModule());reg.register(new SpectatorDetectorModule());
  reg.register(new FastPlaceModule());reg.register(new NoSlowModule());reg.register(new SafeWalkModule());reg.register(new KeepSprintModule());
  reg.register(new PlayerEspModule());reg.register(new FreelookModule());reg.register(new XrayModule());reg.register(new FreecamModule());reg.register(new FallSpeedModule());reg.register(new BridgerModule());reg.register(new AutoPlaceModule());
  reg.register(new AimAssistModule());reg.register(new LeftClickerModule());reg.register(new RightClickerModule());
  reg.register(new SkinChangerModule());reg.register(new OtherPlayerSkinChangerModule());
  reg.register(new NameChangerModule());reg.register(new OtherPlayerNameChangerModule());
  reg.register(new TargetHudModule());reg.register(new TntTimerModule());reg.register(new ArmorStatusModule());
  reg.register(new ItemAlertModule());reg.register(new BlockCounterModule());reg.register(new BedwarsTeamHudModule());
  reg.register(new FlyModule());
  reg.register(new ReachModule());
  reg.register(new TridentBoostModule());
  reg.register(new LocalAttributeModules.Speed());
  reg.register(new LocalAttributeModules.HighJump());
  reg.register(new LocalAttributeModules.Step());
  reg.register(new LocalAttributeModules.FastBreak());
  reg.register(new LocalAttributeModules.NoFall());
  reg.register(new FastUseModule());
  reg.register(new SpiderModule());
  reg.register(new JesusModule());
  reg.register(new BoatNoClipModule());
  reg.register(new VehicleFlyModule());
  reg.register(new ElytraFlyModule());
  reg.register(new DonorMovementModules.FlySpeed());
  reg.register(new DonorMovementModules.EntitySpeed());
  reg.register(new DonorMovementModules.NoJumpDelay());
  reg.register(new MaceHudModule());
  reg.register(new TrajectoryPreviewModule());
  BaseFinderModule.register(reg);
  reg.register(new ExplorationEvidence.ChunkScanner());
  reg.register(new ExplorationEvidence.ActivityChunks());
  reg.register(new SusChunksModule());
  reg.register(new ExplorationEvidence.ActivityInspector());
  reg.register(new ActivityDetectors.MotionScanner());
  reg.register(new PassiveChunkDetector.SuspiciousEsp());
  reg.register(new SeedChunkFinder());
  reg.register(new TunnelHoleESP());
  reg.register(new PassiveChunkDetector.BlockNotifier());
  reg.register(new PassiveChunkDetector.BlockEsp());
  reg.register(new PassiveChunkDetector.LightEsp());
  reg.register(new LoadedChunkDetectors.ChunkFinder());
  reg.register(new BedrockVoidEsp());
  reg.register(new RenderDistanceToggle());
  reg.register(new LoadedChunkDetectors.LightFinder());
  reg.register(new CoordSnapperModule());
  reg.register(new FpsOptimizer());
  reg.register(new WeatherNotifierModule());
  reg.register(new ExpansionModules.Keys());
  reg.register(new ExpansionModules.Tiles());
  reg.register(new ExpansionModules.View());
  reg.register(new ExpansionModules.Vanish());
  reg.register(new ExpansionModules.Typing());
  reg.register(new ExpansionModules.Glint());
  reg.register(new dev.cinder.basefinding.cave.CaveAnalyzerModule());
  reg.register(new dev.cinder.basefinding.cave.CaveSus());
  return reg;}
}








package dev.cinder.basefinding.parity.compat;

import dev.cinder.basefinding.parity.module.Module;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.Presets;
import dev.cinder.basefinding.parity.event.EventBus;
import dev.cinder.basefinding.parity.event.impl.*;
import dev.cinder.basefinding.parity.modules.*;
import dev.cinder.basefinding.parity.render.Color;
import dev.cinder.basefinding.parity.render.Render3D;
import dev.cinder.basefinding.parity.setting.*;
import dev.cinder.visuals.VisualModule;
import dev.cinder.visuals.VisualRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import java.util.*;

public final class LegacyBridge {
    private static final Set<String> IDS = Set.of(
        "block_entity_finder", "storage_finder", "spawner_beam", "bedrock_void_esp",
        "chunk_finder", "light_finder", "tunnel_hole_esp", "seed_chunk_finder",
        "suspicious_esp", "block_notifier", "block_esp", "light_debug", "render_distance_toggle", "chunk_scanner", "activity_chunks", "sus_chunks", "tracers", "motion_scanner", "activity_inspector", "player_esp", "creamy_keys", "step_tiles", "clear_view", "anti_vanish", "animated_typing", "custom_glint_v2");
    private final Map<String, Binding> modules = new LinkedHashMap<>();
    private List<Module> donorModules = List.of();
    private ClientWorld world;
    private Render3D renderer;
    private static LegacyBridge current; private static boolean scannerInitialized;

    public LegacyBridge(VisualRegistry registry) {
        add(registry, "block_entity_finder", new BlockEntityESP());
        add(registry, "storage_finder", new StorageESP());
        add(registry, "spawner_beam", new SpawnerBeam());
        add(registry, "bedrock_void_esp", new BedrockVoidESP());
        add(registry, "chunk_finder", new ChunkFinder());
        add(registry, "light_finder", new LightFinder());
        add(registry, "tunnel_hole_esp", new TunnelHoleESP());
        add(registry, "seed_chunk_finder", new SeedChunkFinder());
        add(registry, "suspicious_esp", new SuspiciousESP());
        add(registry, "block_notifier", new BlockNotifier());
                add(registry, "block_esp", new BlockESP());
        add(registry, "light_debug", new LightEsp());
        add(registry, "render_distance_toggle", new RenderDistanceToggle());
        add(registry, "chunk_scanner", new ChunkScannerModule());
        add(registry, "activity_chunks", new ActivityChunk());
        add(registry, "sus_chunks", new SusChunks());
        add(registry, "tracers", new Tracers());
        add(registry, "motion_scanner", new MotionScanner());
        add(registry, "activity_inspector", new ActivityInspector());
        add(registry, "player_esp", new PlayerESP());
        dev.cinder.expansion.ExpansionBridge.attach(registry);
        add(registry,"creamy_keys",dev.cinder.expansion.ExpansionBridge.add(new dev.cinder.expansion.source.CreamyKeys()));
        add(registry,"step_tiles",dev.cinder.expansion.ExpansionBridge.add(new dev.cinder.expansion.source.StepTiles()));
        add(registry,"clear_view",dev.cinder.expansion.ExpansionBridge.add(new dev.cinder.expansion.source.ClearView()));
        add(registry,"anti_vanish",dev.cinder.expansion.ExpansionBridge.add(new dev.cinder.expansion.source.AntiVanish()));
        add(registry,"animated_typing",dev.cinder.expansion.ExpansionBridge.add(new dev.cinder.expansion.source.AnimatedTyping()));
        add(registry,"custom_glint_v2",dev.cinder.expansion.ExpansionBridge.add(new dev.cinder.expansion.source.CustomGlint()));
        donorModules = modules.values().stream().map(b -> b.donor).toList();
        ParityHost.attach(registry);
        current = this;
        if (!scannerInitialized) {
            scannerInitialized = true;
            dev.cinder.basefinding.parity.esp.ChunkScanner.init();
        }
    }

    private void add(VisualRegistry registry, String id, Module donor) {
        modules.put(id, new Binding(id, Objects.requireNonNull(registry.get(id)), donor));
    }

    public static boolean owns(String id) { return IDS.contains(id); }
    public static void settingsChanged(String id) {
        if(current==null) return;
        Binding binding=current.modules.get(id);
        if(binding!=null) binding.sync();
    }
    /** Read-only donor metadata used by the shared Cinder settings editor. */
    public static String settingDescription(String id, String key) {
        String movement = switch(id+"."+key) {
            case "player_esp.color" -> "Base player color. Box, Wireframe and 2D use alpha; Glow and Shader use RGB masks. Shader interior opacity is controlled by Fill Opacity.";
            case "player_esp.friendColor" -> "Opaque RGB override for friends.";
            case "player_esp.fillOpacity" -> "Interior opacity for modes with filled geometry. Box, Wireframe and 2D also use the selected color alpha.";
            case "creamy_keys.stereo" -> "Compatibility setting; recorded presets retain their original stereo mix.";
            case "anti_vanish.notifications" -> "Reports ordinary invisibility effects on already listed players only; does not detect hidden staff.";
            case "auto_jump.jumpIf" -> "Always, Walking, Sprinting, or Edge (old Cinder behavior). Uses normal jump input.";
            case "auto_jump.cooldownMode" -> "Ticks uses the configurable delay; Forge Milliseconds retains the original 10 ms delay.";
            case "auto_jump.cancelWhenShifting" -> "Do not auto-jump while crouching. Your own jump key is unaffected.";
            case "bridger.mode" -> "Predictive uses a stable Safe Walk-style foot probe. Original Predictive retains velocity lead. Legacy uses timed sneak.";
            case "bridger.requireShiftHold" -> "Require holding your sneak key to activate. Predictive never overrides physical sneak.";
            case "bridger.lookDown" -> "Activate only within the configured pitch range.";
            case "bridger.backwardOnly" -> "Require backward movement. Turn off for side or forward bridging.";
            case "bridger.blocksOnly" -> "Require a block in the main hand after optional hotbar selection.";
            case "bridger.shiftOnJump" -> "Allow sneak assistance while airborne.";



            case "auto_place.delayTicks" -> "Delay between placement attempts; ordinary vanilla use takes priority.";
            case "aim_assist.mobSelection" -> "All Mobs includes living mobs; Selected Types uses only IDs chosen in Entities.";
            case "aim_assist.entities" -> "Select entity types. Applying a selection switches mob scope to Selected Types. Player targeting also requires Player selected.";
            case "aim_assist.targetMobs" -> "Allow non-player living targets according to the mob scope and entity selection.";
            case "aim_assist.requireLeftClick" -> "Require your configured attack key, including remapped controls.";
            default -> dev.cinder.visuals.DonorMovementModules.description(id,key);
        };
        if (movement != null) return movement;
        if (current == null) return null;
        Binding b = current.modules.get(id);
        if (b == null) return null;
        String actual = key;
        if (key.endsWith("Alpha")) {
            actual = key.equals("chunkAlpha") ? "chunkColor" : key.equals("busyAlpha") ? "busyColor"
                : key.substring(0, key.length() - 5);
        }
        if (id.equals("block_esp") && (key.equals("blockColors") || key.equals("tracerColors"))) actual = "blocks";
        for (Setting<?> setting : b.donor.getSettings())
            if (b.key(setting.name).equals(actual)) return setting.description;
        return null;
    }

    public static Boolean settingVisible(String id, String key) {
        if(id.equals("creamy_keys") && key.equals("stereo")) return false;
        if(current==null) return null;
        Binding b=current.modules.get(id);
        if(b==null) return null;
        if(id.equals("chunk_scanner") && (key.equals("advancedScanner") || key.equals("seed"))) return false;
        if(id.equals("block_esp") && key.equals("boxSize")) return Boolean.TRUE.equals(b.field("individualBoxes"));
        String actual=key;
        if(key.endsWith("Alpha") && !key.equals("fillAlpha") && !key.equals("highlightAlpha")) {
            actual=key.equals("chunkAlpha")?"chunkColor":key.equals("busyAlpha")?"busyColor":key.substring(0,key.length()-5);
        }
        if(id.equals("bedrock_void_esp") && key.equals("opacity")) actual="color";
        if(id.equals("light_debug") && key.equals("fillOpacity")) actual="color";
        if(id.equals("block_esp") && (key.equals("blockColors") || key.equals("tracerColors"))) actual="blocks";
        for(Setting<?> setting:b.donor.getSettings()) if(b.key(setting.name).equals(actual)) return setting.isVisible();
        return null;
    }

    private boolean deactivate(Binding b, boolean leavingWorld) {
        boolean ok = true;
        if (leavingWorld) {
            try { b.donor.onGameLeft(); }
            catch (RuntimeException failure) { ParityHost.LOG.error("Cinder world cleanup failed: {}", b.id, failure); ok = false; }
        }
        try { b.donor.setEnabled(false); }
        catch (RuntimeException failure) { ParityHost.LOG.error("Cinder module disable failed: {}", b.id, failure); ok = false; }
        return ok;
    }

    private void disableHost(Binding b) {
        try { b.host.setEnabled(false); }
        catch (RuntimeException failure) { ParityHost.LOG.error("Host cleanup failed: {}", b.id, failure); }
    }

    private void callbackFailed(Binding b, String stage, RuntimeException failure) {
        ParityHost.LOG.error("Imported module {} failed during {}", b.id, stage, failure);
        deactivate(b, false);
        disableHost(b);
    }

    private void synchronize(MinecraftClient client) {
        Module.bindClient();
        if (world != client.world) {
            for (Binding b : modules.values()) {
                if (b.donor.isActive()) {
                    if (!deactivate(b, true)) disableHost(b);
                }
            }
            world = client.world; dev.cinder.basefinding.parity.gui.Notifications.updateWorld(world);
        }
        for (Binding b : modules.values()) {
            if (!b.host.enabled()) {
                if (b.donor.isActive()) deactivate(b, false);
                continue;
            }
            if ((world==null || client.player==null) && !dev.cinder.visuals.ExpansionModules.owns(b.id)) continue;
            try {
                b.sync();
                if (!b.donor.isActive()) b.donor.setEnabled(true);
                if (!b.donor.isActive()) disableHost(b);
                
            } catch (RuntimeException e) {
                ParityHost.LOG.error("Base Finding tick failed: {}", b.id, e);
                deactivate(b, false);
                disableHost(b);
            }
        }
    }

    public static void beginTick(MinecraftClient client) {
        if (current == null) return;
        current.synchronize(client);
        dev.cinder.expansion.ExpansionBridge.ensure();
        EventBus.INSTANCE.drainAsync();
        dev.cinder.basefinding.parity.util.PerformanceBudget.beginTick();
        TickEvent.dispatch();
        dev.cinder.basefinding.parity.util.ChunkScanner.tick(client);
    }

    public static void endTick() {
        if (current != null) TickEvent.dispatchPost();
    }

    public void tick(MinecraftClient client) {
        if (world == null || client.world != world || client.player == null) return;
        for (Binding b : modules.values()) if (b.host.enabled() && b.donor.isActive()) {
            try { b.donor.onTick(); } catch (RuntimeException e) {
                ParityHost.LOG.error("Base Finding legacy tick failed: {}", b.id, e);
                deactivate(b, false);
                disableHost(b);
            }
        }
    }

    public static void worldFrame(org.joml.Matrix4f view, org.joml.Matrix4f projection,
                                  net.minecraft.client.render.Frustum frustum) {
        var mc = MinecraftClient.getInstance();
        if (current == null || current.world == null || current.world != mc.world || mc.player == null) return;
        dev.cinder.basefinding.parity.util.TracerEngine.beginFrame(view, projection);
        Render3DEvent.dispatch(mc.getRenderTickCounter().getTickProgress(false), frustum);
    }

    public static void appliedPacket(net.minecraft.network.packet.Packet<?> packet) {
        if (current == null || !MinecraftClient.getInstance().isOnThread()) return;
        PacketAppliedEvent.dispatch(packet);
        if (packet instanceof net.minecraft.network.packet.s2c.play.GameJoinS2CPacket ||
            packet instanceof net.minecraft.network.packet.s2c.play.BlockEventS2CPacket ||
            packet instanceof net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket ||
            packet instanceof net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket) {
            // Dispatch read-only observations after vanilla applies them. Never cancel a packet.
            PacketReceiveNettyEvent.dispatchSync(packet);
        }
        if (packet instanceof net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket light) {
            Binding b=current.modules.get("activity_inspector");
            if (b != null && b.host.enabled() && b.donor.isActive() && MinecraftClient.getInstance().world != null && MinecraftClient.getInstance().world.isChunkLoaded(light.getChunkX(), light.getChunkZ())) {
                try { ((ActivityInspector)b.donor).onLightUpdate(light.getChunkX(), light.getChunkZ(), light.getData()); }
                catch (RuntimeException failure) { current.callbackFailed(b, "light update", failure); }
            }
        }
    }

    public static java.util.Collection<Module> allModules() { return current==null?List.of():current.donorModules; }
    public static java.util.Collection<Module> activeModules() {
        return current == null ? List.of() : current.modules.values().stream()
            .filter(b -> b.host.enabled() && b.donor.isActive()).map(b -> b.donor).toList();
    }

    public static Presets activityPresets() {
        if (current != null) return (ActivityInspector)current.modules.get("activity_inspector").donor;
        return new Presets() {
            public int presetCount() { return 0; }
            public String presetName(int index) { return ""; }
            public int presetColor(int index) { return -1; }
            public boolean presetActive(int index) { return false; }
            public void selectPreset(int index) {}
            public String presetDescription() { return ""; }
        };
    }

    public void onChunkLoad(WorldChunk chunk) {
        if (world == null || MinecraftClient.getInstance().world != world) return;
        for (Binding b : modules.values()) if (b.donor.isActive() && b.host.enabled()) {
            try { b.donor.onChunkLoad(chunk); }
            catch (RuntimeException failure) { callbackFailed(b, "chunk load", failure); }
        }
    }

    public void onBlockUpdate(BlockPos pos, BlockState before, BlockState after) {
        if (world == null || MinecraftClient.getInstance().world != world) return;
        BlockUpdateEvent.dispatch(pos, before, after);
        for (Binding b : modules.values()) if (b.donor.isActive() && b.host.enabled()) {
            try { b.donor.onBlockUpdate(pos, before, after); }
            catch (RuntimeException failure) { callbackFailed(b, "block update", failure); }
        }
    }

    public void render(MinecraftClient client) {
        if (world == null || client.world != world || client.player == null) return;
        if (modules.values().stream().noneMatch(b -> b.host.enabled() && b.donor.isActive())) return;
        if (renderer == null) renderer = new Render3D();
        var cam = client.gameRenderer.getCamera();
        renderer.begin(cam.getCameraPos(), cam.getPitch(), cam.getYaw());
        try {
            for (Binding b : modules.values()) {
                if (!b.host.enabled() || !b.donor.isActive()) continue;
                try { if (b.host instanceof dev.cinder.visuals.PlayerEspModule player && player.mode != dev.cinder.visuals.PlayerEspModule.Mode.BOX) continue; b.donor.onRender(renderer); }
                catch (RuntimeException failure) { callbackFailed(b, "render", failure); }
                finally { renderer.setDepthTest(false); renderer.setAlpha(1.0F); renderer.setLineWidth(2.0F); }
            }
        } finally { renderer.end(); }
    }

    public void close() {
        try {
            for (Binding b : modules.values()) if (b.donor.isActive()) deactivate(b, false);
        } finally {
            try { if (renderer != null) renderer.close(); }
            catch (RuntimeException failure) { ParityHost.LOG.warn("Imported renderer cleanup failed", failure); }
            finally {
                renderer = null;
                world = null;
                if (current == this) current = null;
            }
        }
    }

    public static String info(String id) {
        if (current == null) return null;
        Binding b = current.modules.get(id);
        return b == null || !b.host.enabled() || !b.donor.isActive() ? null : b.donor.getInfoString();
    }

    private static final class Binding {
        final String id;
        final VisualModule host;
        final Module donor;
        final Map<String, java.lang.reflect.Field> fields = new HashMap<>();
        final Map<String, String> settingKeys = new HashMap<>();
        final Map<BlockListSetting, String> blockInputs = new IdentityHashMap<>();
        final Map<BlockListSetting, Set<Block>> blockSets = new IdentityHashMap<>();
        private String paletteBlocks, paletteColors, paletteTracers;
        private int paletteFallback;
        private BlockListSetting lastPalette;
        Binding(String id, VisualModule host, Module donor) {
            this.id = id; this.host = host; this.donor = donor;
            for (var f : host.getClass().getFields()) if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) fields.put(f.getName(), f);
        }
        Object field(String name) {
            var f = fields.get(name);
            if (f == null) return null;
            try { return f.get(host); }
            catch (IllegalAccessException e) { throw new IllegalStateException(e); }
        }
        String key(String label) {
            String key = settingKeys.get(label);
            if (key == null) {
                key = resolveKey(label);
                settingKeys.put(label, key);
            }
            return key;
        }

        private String resolveKey(String label) {
            if (id.equals("block_notifier") && label.equals("Placed Blocks")) return "placed";
            if (id.equals("motion_scanner") && label.equals("Items & Carts")) return "entities";
            if (id.equals("motion_scanner") && label.equals("Chat Message")) return "chat";
            if (id.equals("block_notifier") && label.equals("Chat Message")) return "chat";
            if (id.equals("activity_inspector") && label.equals("Chunk Squares")) return "squares";
            if (id.equals("player_esp") && label.equals("Invisible Players")) return "invisible";
            if (id.equals("tracers")) {
                if (label.equals("Max Distance")) return "distance";
                if (label.equals("Show Friend Colors")) return "friendOverride";
                if (label.equals("Players Color")) return "color";
            }
            if (id.equals("block_esp")) {
                if (label.equals("Block Colors")) return "blocks";
                if (label.equals("Reveal Animation")) return "revealAnimation";
                if (label.equals("Distance Fade")) return "distanceFade";
            }
            if (id.equals("activity_chunks")) {
                if (label.equals("Custom Flags")) return "customEvidence";
                if (label.equals("Grass & Dirt")) return "countSoil";
                if (label.equals("Mangrove Propagules")) return "countPropagules";
                String evidence = switch (label) {
                    case "Kelp","Cave Vines","Weeping Vines","Bamboo","Sugar Cane","Cactus","Cocoa","Sweet Berries",
                         "Nether Wart","Crops","Stems","Amethyst","Vines","Leaves","Eyeblossoms","Snow","Ice" -> "count";
                    default -> "";
                };
                if (!evidence.isEmpty()) {
                    String result = Arrays.stream(label.split(" ")).map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).reduce("", String::concat);
                    return "count" + result;
                }
            }
            if (id.equals("block_entity_finder")) {
                if (label.startsWith("Hoppers & Droppers")) return label.endsWith("Color") ? "utilityColor" : "utility";
            }
            if (id.equals("spawner_beam") && label.equals("Beam Color")) return "color";
            if (id.equals("chunk_finder") && label.equals("Notifications")) return "notifications";
            if (id.equals("seed_chunk_finder") && label.equals("Server Seed")) return "seed";
            if (id.equals("suspicious_esp") && label.equals("Amethyst Clusters")) return "amethyst";
            if (id.equals("suspicious_esp") && label.equals("Kelp Chunks")) return "kelp";
            if (id.equals("tunnel_hole_esp")) {
                if (label.equals("1x1 Holes")) return "holes1x1";
                if (label.equals("3x1 Holes")) return "holes3x1";
                if (label.equals("1x1 Color")) return "color1x1";
                if (label.equals("3x1 Color")) return "color3x1";
            }
            String[] words = label.split("[^A-Za-z0-9]+");
            StringBuilder key = new StringBuilder();
            for (String word : words) if (!word.isEmpty()) {
                String lower = word.toLowerCase(Locale.ROOT);
                key.append(key.isEmpty() ? lower : Character.toUpperCase(lower.charAt(0)) + lower.substring(1));
            }
            return key.toString();
        }
        private void syncBlocks(BlockListSetting list, String csv) {
            if (csv.equals(blockInputs.get(list)) && list.get() == blockSets.get(list)) return;
            Set<Block> blocks = new LinkedHashSet<>();
            for (String part : csv.split("[,;\\s]+")) {
                Identifier identifier = Identifier.tryParse(part);
                if (identifier != null && Registries.BLOCK.containsId(identifier)) blocks.add(Registries.BLOCK.get(identifier));
            }
            if (!list.get().equals(blocks)) list.set(Collections.unmodifiableSet(blocks));
            blockInputs.put(list, csv);
            blockSets.put(list, list.get());
        }
        @SuppressWarnings({"unchecked", "rawtypes"})
        void sync() {
                        if (donor instanceof BusModule bus) {
                for (var setting : bus.settings()) {
                    String key = key(setting.name());
                    Object value = field(key);
                    if (id.equals("chunk_scanner") && setting.name().equals("Advanced Scanner")) {
                        ((dev.cinder.basefinding.parity.setting.lite.BooleanSetting)setting).set(false); continue;
                    }
                    if (id.equals("block_esp") && setting.name().equals("Shape")) {
                        ((dev.cinder.basefinding.parity.setting.lite.ModeSetting)setting).set(Boolean.TRUE.equals(field("individualBoxes")) ? "Boxes" : "Outline"); continue;
                    }
                    if (setting instanceof dev.cinder.basefinding.parity.setting.lite.NumberSetting n && value instanceof Number v) n.set(v.floatValue());
                    else if (setting instanceof dev.cinder.basefinding.parity.setting.lite.BooleanSetting b && value instanceof Boolean v) b.set(v);
                    else if (setting instanceof dev.cinder.basefinding.parity.setting.lite.StringSetting str && value instanceof String v) str.set(v);
                    else if (setting instanceof dev.cinder.basefinding.parity.setting.lite.ModeSetting m && value instanceof Enum<?> v) {
                        for (String mode : m.modes()) if (mode.equalsIgnoreCase(v.name())) { m.set(mode); break; }
                    } else if (setting instanceof dev.cinder.basefinding.parity.setting.lite.ColorSetting c && value instanceof Number v) {
                        int alpha = c.argb() >>> 24;
                        Object a = field(key + "Alpha"); if (id.equals("chunk_scanner") && key.equals("chunkColor")) a = field("chunkAlpha");
                        if (id.equals("light_debug") && field("fillOpacity") instanceof Number n) alpha = Math.round(n.floatValue() * 2.55f);
                        else if (a instanceof Number n) alpha = Math.clamp(n.intValue(), 0, 255);
                        else if (id.equals("tracers")) alpha = v.intValue() >>> 24;
                        c.setArgb(alpha << 24 | (v.intValue() & 0xFFFFFF));
                    } else if (setting instanceof dev.cinder.basefinding.parity.setting.lite.BlockColorListSetting palette
                            && setting.build() instanceof BlockListSetting list && value instanceof String csv) {
                        int fallback = field("color") instanceof Number n ? n.intValue() : 0xFFFFFF;
                        String colorsText = (String) field("blockColors");
                        String tracerText = (String) field("tracerColors");
                        if (list == lastPalette && list.get() == blockSets.get(list) && csv.equals(paletteBlocks)
                                && fallback == paletteFallback && Objects.equals(colorsText, paletteColors)
                                && Objects.equals(tracerText, paletteTracers)) continue;
                        syncBlocks(list, csv);
                        Map<String,Integer> colors = new HashMap<>();
                        if (field("blockColors") instanceof String entries) {
                            for (String entry : entries.split("[,;\\n]+")) {
                                int i = entry.lastIndexOf('=');
                                if (i <= 0) continue;
                                try { Identifier identifier=Identifier.tryParse(entry.substring(0,i).strip()); if(identifier!=null) colors.put(identifier.toString(), Integer.parseInt(entry.substring(i+1).strip().replace("#","").replace("0x",""),16)); }
                                catch (NumberFormatException ignored) {}
                            }
                        }
                        for (Block block : list.get()) { int chosen=colors.getOrDefault(Registries.BLOCK.getId(block).toString(), fallback); if (!Objects.equals(list.color(block), chosen & 0xFFFFFF)) list.setColor(block, chosen); }
                        Map<Block,Integer> tracer = new HashMap<>();
                        if (field("tracerColors") instanceof String entries) {
                            for (String entry : entries.split(",")) {
                                int i=entry.indexOf('=');
                                if(i<=0) continue;
                                Identifier identifier=Identifier.tryParse(entry.substring(0,i).strip());
                                if(identifier==null || !Registries.BLOCK.containsId(identifier)) continue;
                                try { tracer.put(Registries.BLOCK.get(identifier), 0xFF000000 | Integer.parseInt(entry.substring(i+1).strip().replace("#","").replace("0x",""),16)); }
                                catch(NumberFormatException ignored) {}
                            }
                        }
                        palette.setTracerOverrides(tracer);
                        lastPalette = list;
                        paletteBlocks = csv;
                        paletteColors = colorsText;
                        paletteTracers = tracerText;
                        paletteFallback = fallback;
                    }
                }
                return;
            }
            for (Setting setting : donor.getSettings()) {
                String key = key(setting.name);
                Object value = field(key);
                if (value == null) continue;
                Object old = setting.get();
                if (old instanceof Color color && value instanceof Number number) {
                    int rgb = number.intValue() & 0xFFFFFF;
                    int alpha = color.a();
                    Object a = field(key + "Alpha"); if (id.equals("chunk_scanner") && key.equals("chunkColor")) a = field("chunkAlpha");
                    if (id.equals("bedrock_void_esp")) a = field("opacity"); if (id.equals("motion_scanner") && key.equals("busyColor")) a = field("busyAlpha"); if (id.equals("player_esp")) alpha = number.intValue() >>> 24;
                    if (a instanceof Number n) alpha = Math.clamp(n.intValue(), 0, 255);
                    setting.set(Color.fromPacked(alpha << 24 | rgb));
                } else if (old instanceof Integer && value instanceof Number number) {
                    setting.set(number.intValue());
                } else if (old instanceof Boolean && value instanceof Boolean) {
                    setting.set(value);
                } else if (old instanceof String && value instanceof String) {
                    setting.set(value);
                } else if (old instanceof Enum<?> e && value instanceof Enum<?> source) {
                    for (Object candidate : e.getDeclaringClass().getEnumConstants()) {
                        if (((Enum<?>)candidate).name().equalsIgnoreCase(source.name())) {
                            setting.set(candidate); break;
                        }
                    }
                } else if (setting instanceof BlockListSetting list && value instanceof String csv) {
                    syncBlocks(list, csv);
                }
            }
        }
    }
}
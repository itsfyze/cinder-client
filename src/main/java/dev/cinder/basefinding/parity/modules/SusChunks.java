package dev.cinder.basefinding.parity.modules;

import dev.cinder.basefinding.parity.event.EventHandler;
import dev.cinder.basefinding.parity.event.impl.BlockUpdateEvent;
import dev.cinder.basefinding.parity.event.impl.PacketAppliedEvent;
import dev.cinder.basefinding.parity.event.impl.TickEvent;
import dev.cinder.basefinding.parity.gui.Notifications;
import dev.cinder.basefinding.parity.gui.OverlayCanvas;
import dev.cinder.basefinding.parity.gui.WorldLabel;
import dev.cinder.basefinding.parity.module.BusModule;
import dev.cinder.basefinding.parity.module.HudOverlayProvider;
import dev.cinder.basefinding.parity.module.ModuleCategory;
import dev.cinder.basefinding.parity.render.Color;
import dev.cinder.basefinding.parity.render.Render3D;
import dev.cinder.basefinding.parity.setting.lite.BooleanSetting;
import dev.cinder.basefinding.parity.setting.lite.ColorSetting;
import dev.cinder.basefinding.parity.setting.lite.ModeSetting;
import dev.cinder.basefinding.parity.setting.lite.NumberSetting;
import dev.cinder.basefinding.parity.util.Chat;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.state.property.Properties;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.util.Identifier;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.util.math.Direction;

/**
 * Sus Chunks: marks chunks that look lived-in.
 *
 * <ul>
 *   <li>Local scan (any server): rotated deepslate and player-placed blocks below a height.</li>
 *   <li>Server data (when the server sends it): bases, bedrock holes, protect bases, live underground activity.</li>
 * </ul>
 *
 * Drawn with {@link Render3D} in world space; labels go through the HUD overlay.
 */
public final class SusChunks extends BusModule implements HudOverlayProvider {
    public static final String ID = "sus_chunks";
    private static final String TITLE = "Sus Chunks";

    private static final int CHUNKS_PER_TICK = 6;
    private static final int MAX_SERVER_ENTRIES = 10000;
    private static final int MAX_LOCAL_ENTRIES = 32768;
    private static final int ROTATED_CAP = 40;
    private static final long ALERT_GAP_MS = 1500L;
    private static final long LIVE_TIMEOUT_MS = 5000L;
    private static final int ADDON_POLL_TICKS = 10;
    private static final int ACCENT = 0xFFFFB224;

    private static final int MARKER_BASE = 0;
    private static final int MARKER_HOLE = 1;
    private static final int MARKER_PROTECT = 2;
    private static final String[] MARKER_NAMES = {"Base", "Bedrock Hole", "Protect Base"};

    private static final Map<Block, Integer> WEIGHTS = new HashMap<>();
    private static SusChunks instance;
    private static boolean networkingReady;
    private static boolean ownChunkfinder;

    // ---- scan ----
    private final BooleanSetting scanChunks = this.addSetting(new BooleanSetting("Scan Chunks", true));
    private final NumberSetting belowY = this.addSetting(new NumberSetting("Below Y", 16.0f, -48.0f, 128.0f).step(4.0f));
    private final NumberSetting threshold = this.addSetting(new NumberSetting("Threshold", 8.0f, 2.0f, 40.0f).step(1.0f));

    // ---- server data ----
    private final BooleanSetting serverData = this.addSetting(new BooleanSetting("Server Data", true));
    private final BooleanSetting bases = this.addSetting(new BooleanSetting("Bases", true));
    private final BooleanSetting bedrockHoles = this.addSetting(new BooleanSetting("Bedrock Holes", true));
    private final BooleanSetting protectBases = this.addSetting(new BooleanSetting("Protect Bases", true));
    private final BooleanSetting liveActivity = this.addSetting(new BooleanSetting("Live Activity", true));
    private final NumberSetting serverArea = this.addSetting(new NumberSetting("Server Area", 2.0f, 0.0f, 4.0f).step(1.0f));
    private final NumberSetting fuzz = this.addSetting(new NumberSetting("Fuzz", 1.0f, 0.0f, 4.0f).step(1.0f));

    // ---- marker look ----
    private final ModeSetting markerStyle = this.addSetting(new ModeSetting("Marker Style", "Chunkfinder", "Chunkfinder", "Theme"));
    private final NumberSetting markerY = this.addSetting(new NumberSetting("Marker Y", 64.0f, -64.0f, 320.0f).step(1.0f));
    private final ColorSetting baseColor = this.addSetting(new ColorSetting("Base Color", 0xFF4EE6FF));
    private final ColorSetting holeColor = this.addSetting(new ColorSetting("Hole Color", 0xFFFFAA00));
    private final ColorSetting protectColor = this.addSetting(new ColorSetting("Protect Color", 0xFFFF3C3C));
    private final BooleanSetting tracers = this.addSetting(new BooleanSetting("Tracers", false));
    private final NumberSetting areaSize = this.addSetting(new NumberSetting("Area Size", 0.0f, 0.0f, 4.0f).step(1.0f));
    private final NumberSetting maxDistance = this.addSetting(new NumberSetting("Max Distance", 32.0f, 4.0f, 128.0f).step(1.0f));

    // ---- theme ----
    private final ModeSetting theme = this.addSetting(
        new ModeSetting("Theme", "Gold", "Accent", "Gold", "Toxic", "Blood", "Ocean", "Amethyst", "Sunset", "Ice", "Rainbow", "Custom"));
    private final ColorSetting mainColor = this.addSetting(new ColorSetting("Main Color", 0xFFFF5CF4));
    private final ColorSetting secondColor = this.addSetting(new ColorSetting("Second Color", 0xFF5C7CFF));
    private final ModeSetting shape = this.addSetting(
        new ModeSetting("Shape", "Hologram", "Flat", "Box", "Corners", "Grid", "Pulse", "Hologram", "Target"));
    private final ModeSetting beam = this.addSetting(new ModeSetting("Beam", "Rings", "Off", "Laser", "Rings", "Spiral"));
    private final NumberSetting beamHeight = this.addSetting(new NumberSetting("Beam Height", 96.0f, 8.0f, 320.0f).step(8.0f));
    private final NumberSetting boxHeight = this.addSetting(new NumberSetting("Box Height", 12.0f, 1.0f, 64.0f).step(1.0f));
    private final BooleanSetting followMyY = this.addSetting(new BooleanSetting("Follow My Y", true));
    private final NumberSetting yLevel = this.addSetting(new NumberSetting("Y Level", 0.0f, -64.0f, 320.0f).step(1.0f));
    private final NumberSetting opacity = this.addSetting(new NumberSetting("Opacity", 85.0f, 10.0f, 100.0f).step(5.0f));
    private final NumberSetting lineWidth = this.addSetting(new NumberSetting("Line Width", 2.0f, 0.5f, 6.0f).step(0.5f));
    private final BooleanSetting animate = this.addSetting(new BooleanSetting("Animate", true));
    private final BooleanSetting labels = this.addSetting(new BooleanSetting("Labels", true));

    // ---- alerts ----
    private final BooleanSetting chat = this.addSetting(new BooleanSetting("Chat", true));
    private final BooleanSetting sound = this.addSetting(new BooleanSetting("Sound", true));
    private final BooleanSetting notifications = this.usesNotifications();

    // ---- state ----
    private final LinkedHashMap<Long, Found> found = new LinkedHashMap<>();
    private final LinkedHashMap<Integer, Base> baseList = new LinkedHashMap<>();
    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    private final Set<Long> queued = new HashSet<>();
    private final java.util.LinkedHashSet<String> seenMarkers = new java.util.LinkedHashSet<>();
    private boolean helloSent;
    private boolean serverDataActive;
    private List<Activity> live = List.of();
    private List<Marker> markers = List.of();
    private volatile List<Label> shownLabels = List.of();
    private long liveAt;
    private int addonTimer;
    private ClientWorld seenLevel;
    private boolean searchAll;
    private int lastBelowY = Integer.MIN_VALUE;
    private int lastThreshold = -1;
    private String pendingAlert;
    private int pendingMore;
    private long lastAlert;

    public SusChunks() {
        super(ID, TITLE, "Marks chunks that look like someone lives under them.", ModuleCategory.BASE_RAID);
        instance = this;
        this.belowY.visibleWhen(this.scanChunks::get);
        this.threshold.visibleWhen(this.scanChunks::get);
        this.areaSize.visibleWhen(this.scanChunks::get);
        for (BooleanSetting dependent : new BooleanSetting[] {this.bases, this.bedrockHoles, this.protectBases, this.liveActivity}) {
            dependent.visibleWhen(this.serverData::get);
        }
        this.serverArea.visibleWhen(this.serverData::get);
        this.fuzz.visibleWhen(this.serverData::get);
        this.markerY.visibleWhen(() -> this.markerStyle.is("Chunkfinder"));
        this.mainColor.visibleWhen(() -> this.theme.is("Custom"));
        this.secondColor.visibleWhen(() -> this.theme.is("Custom"));
        this.boxHeight.visibleWhen(() -> this.shape.is("Box"));
        this.beamHeight.visibleWhen(() -> !this.beam.is("Off"));
        this.yLevel.visibleWhen(() -> !this.followMyY.get());
        initNetworking();
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onEnable() {
        this.restart();
        sendHello();
    }

    @Override
    public void onDisable() {
        resetServerState();
    }

    @Override
    public void onGameLeft() {
        resetServerState();
    }

    @Override
    public String getInfoString() {
        int count = this.found.size() + this.baseList.size() + this.markers.size();
        return count == 0 ? null : String.valueOf(count);
    }

    private void restart() {
        this.found.clear();
        this.queue.clear();
        this.queued.clear();
        this.pendingAlert = null;
        this.pendingMore = 0;
        this.searchAll = true;
    }

    private void clearRemoteData() {
        baseList.clear();
        live = List.of();
        markers = List.of();
        seenMarkers.clear();
        liveAt = 0;
        helloSent = false;
        serverDataActive = false;
        addonTimer = 0;
        shownLabels = List.of();
    }

    private void resetServerState() {
        clearRemoteData();
        restart();
        seenLevel = null;
        lastAlert = 0;
    }

    // ------------------------------------------------------------------ events

    @EventHandler
    public void onPacketApplied(PacketAppliedEvent event) {
        if (this.scanChunks.get() && event.packet instanceof ChunkDataS2CPacket chunkPacket) {
            if (this.seenLevel != null && mc.world == this.seenLevel) {
                this.enqueue(ChunkPos.toLong(chunkPacket.getChunkX(), chunkPacket.getChunkZ()));
            }
        } else if (event.packet instanceof GameJoinS2CPacket) {
            this.resetServerState();
            this.seenLevel = null;
        }
    }

    @EventHandler
    public void onBlockUpdate(BlockUpdateEvent event) {
        if (!this.scanChunks.get() || event.pos.getY() >= this.belowY.getInt()) {
            return;
        }
        if (counts(event.oldState) || counts(event.newState)) {
            this.enqueue(ChunkPos.toLong(event.pos.getX() >> 4, event.pos.getZ() >> 4));
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        ClientWorld level = mc.world;
        if (level == null || mc.player == null) {
            return;
        }
        if (level != this.seenLevel) {
            this.seenLevel = level;
            this.restart();
        }

        int below = this.belowY.getInt();
        int need = this.threshold.getInt();
        if (below != this.lastBelowY || need != this.lastThreshold) {
            this.lastBelowY = below;
            this.lastThreshold = need;
            this.restart();
        }

        if (!this.scanChunks.get()) {
            if (!this.found.isEmpty() || !this.queue.isEmpty()) {
                this.found.clear();
                this.queue.clear();
                this.queued.clear();
            }
            this.searchAll = true;
        } else {
            if (this.searchAll) {
                this.searchAll = false;
                int radius = mc.options.getClampedViewDistance() + 2;
                ChunkPos center = mc.player.getChunkPos();
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        this.enqueue(ChunkPos.toLong(center.x + dx, center.z + dz));
                    }
                }
            }
            for (int i = 0; i < CHUNKS_PER_TICK && !this.queue.isEmpty(); i++) {
                long key = this.queue.poll();
                this.queued.remove(key);
                WorldChunk chunk = level.getChunkManager().getChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key), ChunkStatus.FULL, false);
                if (chunk != null) {
                    this.scan(chunk);
                }
            }
        }

        if (serverData.get()) {
            serverDataActive = true;
            if (addonTimer-- <= 0) {
                addonTimer = ADDON_POLL_TICKS;
                sendHello();
                readAddons();
            }
        } else if (serverDataActive || helloSent) {
            clearRemoteData();
            pendingAlert = null;
            pendingMore = 0;
        }

        long now = System.currentTimeMillis();
        if (this.pendingAlert != null && now - this.lastAlert >= ALERT_GAP_MS) {
            this.alert(this.pendingAlert, this.pendingMore);
            this.pendingAlert = null;
            this.pendingMore = 0;
            this.lastAlert = now;
        }
    }

    // ------------------------------------------------------------------ scan

    private void enqueue(long key) {
        if (this.queued.add(key)) {
            if (queue.size() >= MAX_LOCAL_ENTRIES) queued.remove(queue.removeFirst());
            this.queue.add(key);
        }
    }

    private static boolean rotated(BlockState s) {
        return s.isOf(Blocks.DEEPSLATE) && s.get(Properties.AXIS) != Direction.Axis.Y;
    }

    private static int weight(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof ShulkerBoxBlock) {
            return 6;
        }
        if (b instanceof BedBlock) {
            return 2;
        }
        Integer w = WEIGHTS.get(b);
        return w == null ? 0 : w;
    }

    private static boolean counts(BlockState s) {
        return rotated(s) || weight(s) > 0;
    }

    private void scan(WorldChunk chunk) {
        int limit = this.belowY.getInt();
        int rotated = 0;
        int built = 0;
        ChunkSection[] sections = chunk.getSectionArray();

        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            int minY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(i));
            if (minY >= limit || section == null || section.isEmpty() || !section.hasAny(SusChunks::counts)) {
                continue;
            }
            int top = Math.min(16, limit - minY);
            for (int y = 0; y < top; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState s = section.getBlockState(x, y, z);
                        if (rotated(s)) {
                            rotated++;
                        } else {
                            built += weight(s);
                        }
                    }
                }
            }
        }

        ChunkPos pos = chunk.getPos();
        long key = pos.toLong();
        int score = Math.min(rotated, ROTATED_CAP) + built;
        if (score < this.threshold.get()) {
            this.found.remove(key);
            return;
        }
        Found was = this.found.put(key, new Found(pos.x, pos.z, score, rotated, built));
        if (found.size() > MAX_LOCAL_ENTRIES) found.pollFirstEntry();
        if (was == null) {
            String why = (rotated > 0 ? rotated + " rotated deepslate" : "")
                + (rotated > 0 && built > 0 ? ", " : "")
                + (built > 0 ? built + " from placed blocks" : "");
            this.queueAlert("Sus chunk at " + (pos.getStartX() + 8) + ", " + (pos.getStartZ() + 8) + " (score " + score + ": " + why + ")");
        }
    }

    // ------------------------------------------------------------------ alerts

    private void queueAlert(String text) {
        if (this.pendingAlert != null) {
            this.pendingMore++;
        }
        this.pendingAlert = text;
    }

    private void alert(String text, int more) {
        if (mc.player == null) {
            return;
        }
        String message = text + (more > 0 ? " (+" + more + " more)" : "");
        if (this.chat.get()) {
            Chat.info(TITLE, message);
        }
        if (this.notifications.get()) {
            Notifications.push(TITLE, message, Notifications.Type.INFO);
        }
        if (this.sound.get()) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_PLING, 1.6F));
        }
    }

    // ------------------------------------------------------------------ server data

    /** Registers the server data channels. Safe to call more than once; call it early in client init. */
    public static synchronized void initNetworking() {
        if (networkingReady) {
            return;
        }
        networkingReady = true;
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (instance != null) {
                instance.resetServerState();
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sendHello());
        registerServerData();
    }

    private static boolean acceptsServerData() {
        return instance != null && instance.isEnabled() && instance.serverData.get()
            && mc.world != null && mc.getNetworkHandler() != null;
    }

    private static void sendHello() {
        if (!ownChunkfinder || !acceptsServerData() || instance.helloSent) return;
        if (ClientPlayNetworking.canSend(Hello.TYPE)) {
            ClientPlayNetworking.send(Hello.INSTANCE);
            instance.helloSent = true;
        }
    }

    private static <T extends CustomPayload> PacketCodec<RegistryByteBuf, T> raw(Function<byte[], T> make, Function<T, byte[]> bytes) {
        return custom((buf, payload) -> buf.writeBytes(bytes.apply((T) payload)), buf -> {
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return make.apply(data);
        });
    }

@SuppressWarnings({"unchecked", "rawtypes"})
    private static <B extends PacketByteBuf, T> PacketCodec<B, T> custom(BiConsumer<B, T> encoder, Function<B, T> decoder) {
        return PacketCodec.ofStatic(encoder::accept, decoder::apply);
    }

    private static void registerServerData() {
        if (!FabricLoader.getInstance().isModLoaded("donutlarp")) {
            try {
                PayloadTypeRegistry.playS2C().register(BasesData.TYPE, raw(BasesData::new, BasesData::data));
                PayloadTypeRegistry.playS2C().register(ActivityData.TYPE, raw(ActivityData::new, ActivityData::data));
                ClientPlayNetworking.registerGlobalReceiver(BasesData.TYPE, (payload, context) -> {
                    if (acceptsServerData()) instance.onBases(payload.data());
                });
                ClientPlayNetworking.registerGlobalReceiver(ActivityData.TYPE, (payload, context) -> {
                    if (acceptsServerData()) instance.onActivity(payload.data());
                });
            } catch (RuntimeException ignored) {
                // channel already registered by another mod
            }
        }
        if (!FabricLoader.getInstance().isModLoaded("donutlarp-chunkfinder")) {
            try {
                PayloadTypeRegistry.playS2C().register(ChunkfinderData.TYPE, raw(ChunkfinderData::new, ChunkfinderData::data));
                PayloadTypeRegistry.playC2S().register(Hello.TYPE, PacketCodec.unit(Hello.INSTANCE));
                ClientPlayNetworking.registerGlobalReceiver(ChunkfinderData.TYPE, (payload, context) -> {
                    if (acceptsServerData()) instance.onChunkfinder(payload.data());
                });
                ownChunkfinder = true;
            } catch (RuntimeException ignored) {
                // channel already registered by another mod
            }
        }
    }

    private void onChunkfinder(byte[] data) {
        List<Marker> list = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int n = in.readInt();
            if (n < 0 || n > MAX_SERVER_ENTRIES) return;
            for (int i = 0; i < n; i++) {
                int kind = MathHelper.clamp(in.readByte(), 0, MARKER_NAMES.length - 1);
                int minX = in.readInt();
                in.readInt(); // min Y, unused
                int minZ = in.readInt();
                int maxX = in.readInt();
                in.readInt(); // max Y, unused
                int maxZ = in.readInt();
                int length = in.readInt();
                if (length < 0 || length > 512) return;
                byte[] name = new byte[length];
                in.readFully(name);
                list.add(new Marker(kind, minX, minZ, maxX, maxZ, new String(name, StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            return;
        }
        this.setMarkers(list);
    }

    private void setMarkers(List<Marker> list) {
        this.markers = List.copyOf(list);
        for (Marker m : this.markers) {
            boolean first = this.seenMarkers.add(m.key());
            if (seenMarkers.size() > MAX_SERVER_ENTRIES * 2) seenMarkers.removeFirst();
            if (first && this.isEnabled() && this.serverData.get() && this.shows(m.kind)) {
                int x = (m.minX + m.maxX) / 2;
                int z = (m.minZ + m.maxZ) / 2;
                this.queueAlert("Found " + MARKER_NAMES[m.kind].toLowerCase(Locale.ROOT) + " at " + x + ", " + z
                    + " (chunk " + (m.minX >> 4) + ", " + (m.minZ >> 4) + ")");
            }
        }
    }

    private boolean shows(int kind) {
        return kind == MARKER_BASE ? this.bases.get() : kind == MARKER_HOLE ? this.bedrockHoles.get() : this.protectBases.get();
    }

    private int markerColor(int kind) {
        int argb = kind == MARKER_BASE ? this.baseColor.argb() : kind == MARKER_HOLE ? this.holeColor.argb() : this.protectColor.argb();
        return argb | 0xFF000000;
    }

    /** Reads data from standalone DonutLarp mods when they are installed instead of using our own channels. */
    private void readAddons() {
        if (!ownChunkfinder && FabricLoader.getInstance().isModLoaded("donutlarp-chunkfinder")) {
            try {
                Field field = Class.forName("de.donutlarp.chunkfinder.modules.DonutLarpChunkfinder").getDeclaredField("markers");
                field.setAccessible(true);
                List<Marker> list = new ArrayList<>();
                for (Object m : (List<?>) field.get(null)) {
                    list.add(new Marker(
                        ((Enum<?>) call(m, "kind")).ordinal(),
                        (Integer) call(m, "minX"),
                        (Integer) call(m, "minZ"),
                        (Integer) call(m, "maxX"),
                        (Integer) call(m, "maxZ"),
                        String.valueOf(call(m, "name"))));
                }
                this.setMarkers(list);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // addon layout changed; keep whatever we had
            }
        }
        if (FabricLoader.getInstance().isModLoaded("donutlarp")) {
            try {
                for (Object b : (Collection<?>) Class.forName("de.donutlarp.BaseStore").getMethod("all").invoke(null)) {
                    this.addBase((Integer) call(b, "id"), (Integer) call(b, "chunkX"), (Integer) call(b, "chunkZ"));
                }
                List<Activity> list = new ArrayList<>();
                for (Object a : (List<?>) Class.forName("de.donutlarp.ActivityStore").getMethod("all").invoke(null)) {
                    list.add(new Activity((Integer) call(a, "chunkX"), (Integer) call(a, "chunkZ"), (Integer) call(a, "players")));
                }
                if (!list.isEmpty()) {
                    this.live = List.copyOf(list);
                    this.liveAt = System.currentTimeMillis();
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // addon layout changed; keep whatever we had
            }
        }
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private void addBase(int id, int cx, int cz) {
        if (this.baseList.containsKey(id)) {
            return;
        }
        Base base = new Base(id, cx, cz);
        this.baseList.put(id, base);
        if (baseList.size() > MAX_SERVER_ENTRIES) baseList.pollFirstEntry();
        if (this.isEnabled() && this.serverData.get()) {
            int[] c = this.areaCenter(base);
            this.queueAlert("Sus area around " + (c[0] * 16 + 8) + ", " + (c[1] * 16 + 8));
        }
    }

    private void onBases(byte[] data) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int type = in.readByte();
            if (type == 0) {
                this.baseList.clear();
            } else if (type != 2 && type != 3) {
                int n = in.readInt();
                if (n < 0 || n > MAX_SERVER_ENTRIES || n > in.available() / 28) return;
                for (int i = 0; i < n; i++) {
                    int id = in.readInt();
                    int x = in.readInt();
                    in.readInt(); // y, unused
                    int z = in.readInt();
                    int sx = in.readInt();
                    in.readInt(); // size y, unused
                    int sz = in.readInt();
                    this.addBase(id, x + sx / 2 >> 4, z + sz / 2 >> 4);
                }
            }
        } catch (IOException ignored) {
            // truncated packet
        }
    }

    private void onActivity(byte[] data) {
        List<Activity> list = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int n = in.readInt();
            if (n < 0 || n > MAX_SERVER_ENTRIES || n > in.available() / 12) return;
            for (int i = 0; i < n; i++) {
                list.add(new Activity(in.readInt(), in.readInt(), in.readInt()));
            }
        } catch (IOException e) {
            return;
        }
        this.live = List.copyOf(list);
        this.liveAt = System.currentTimeMillis();
    }

    /** The server area middle is deliberately moved off the real base by up to {@code Fuzz} chunks, stable per base id. */
    private int[] areaCenter(Base base) {
        int f = this.fuzz.getInt();
        if (f <= 0) {
            return new int[] {base.cx, base.cz};
        }
        long h = base.id * -7046029254386353131L;
        h ^= h >>> 29;
        h *= -4658895280553007687L;
        h ^= h >>> 32;
        int span = f * 2 + 1;
        return new int[] {base.cx + Math.floorMod(h, span) - f, base.cz + Math.floorMod(h >>> 20, span) - f};
    }

    // ------------------------------------------------------------------ colors

    private int mainArgb(float phase) {
        return switch (this.theme.get()) {
            case "Gold" -> 0xFFFFD54A;
            case "Toxic" -> 0xFF8CFF4A;
            case "Blood" -> 0xFFFF3B3B;
            case "Ocean" -> 0xFF3FD0FF;
            case "Amethyst" -> 0xFFC77DFF;
            case "Sunset" -> 0xFFFF8A4C;
            case "Ice" -> 0xFFD8F7FF;
            case "Rainbow" -> rainbow(phase);
            case "Custom" -> this.mainColor.argb() | 0xFF000000;
            default -> ACCENT;
        };
    }

    private int secondArgb(float phase) {
        return switch (this.theme.get()) {
            case "Gold" -> 0xFFFF8A00;
            case "Toxic" -> 0xFF00C46B;
            case "Blood" -> 0xFFB0102A;
            case "Ocean" -> 0xFF2A5BFF;
            case "Amethyst" -> 0xFF6A2CFF;
            case "Sunset" -> 0xFFFF2D95;
            case "Ice" -> 0xFF6FB7FF;
            case "Rainbow" -> rainbow(phase + 0.25F);
            case "Custom" -> this.secondColor.argb() | 0xFF000000;
            default -> Color.fromPacked(ACCENT).lerp(Color.WHITE, 0.45).packed();
        };
    }

    private static int rainbow(float phase) {
        float t = (System.currentTimeMillis() % 20000L) / 20000.0F;
        return Color.fromHsv(frac(phase + t), 0.65F, 1.0F, 255).packed();
    }

    private static float phaseOf(int cx, int cz) {
        int h = cx * 73856093 ^ cz * 19349663;
        return (h & 65535) / 65535.0F;
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    /** {@code argb} with its alpha scaled by {@code alpha} (0..1). */
    private static Color tint(int argb, float alpha) {
        return Color.fromPacked(argb).scaleAlpha(Math.max(0.0F, Math.min(1.0F, alpha)));
    }

    private static Color mix(int from, int to, float t) {
        return Color.fromPacked(from).lerp(Color.fromPacked(to), t);
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void onRender(Render3D renderer) {
        if (mc.player == null || mc.world == null || mc.world != this.seenLevel) {
            this.shownLabels = List.of();
            return;
        }
        List<Label> out = new ArrayList<>();
        double y = this.followMyY.get() ? mc.player.getY() + 0.02 : this.yLevel.get();

        if (this.scanChunks.get()) {
            int r = this.areaSize.getInt();
            for (Found f : this.found.values()) {
                this.drawMark(renderer, out, f.cx, f.cz, r, "Sus Chunk", "score " + f.score, y);
            }
        }

        if (this.serverData.get()) {
            int r = this.serverArea.getInt();
            for (Base base : this.baseList.values()) {
                int[] c = this.areaCenter(base);
                this.drawMark(renderer, out, c[0], c[1], r, "Sus Area", "", y);
            }
            if (this.liveActivity.get() && System.currentTimeMillis() - this.liveAt < LIVE_TIMEOUT_MS) {
                for (Activity a : this.live) {
                    this.drawMark(renderer, out, a.cx, a.cz, 0, "Active", a.players + (a.players == 1 ? " player" : " players"), y);
                }
            }
            if (!this.markers.isEmpty()) {
                this.drawMarkers(renderer, out, y);
            }
        }

        renderer.setLineWidth(2.0f);
        this.shownLabels = out;
    }

    @Override
    public boolean isHudOverlayEnabled() {
        return this.isEnabled() && this.labels.get();
    }

    @Override
    public void renderHudOverlay(OverlayCanvas canvas, float screenW, float screenH) {
        for (Label label : this.shownLabels) {
            float[] screen = WorldLabel.project(mc, new Vec3d(label.x, label.y, label.z), screenW, screenH);
            if (screen != null) {
                WorldLabel.drawText(canvas, screen[0], screen[1], label.primary, label.secondary.isEmpty() ? null : label.secondary, 1.0f);
            }
        }
    }

    private void drawMarkers(Render3D r, List<Label> out, double y) {
        boolean chunkfinderLook = this.markerStyle.is("Chunkfinder");
        double h = this.markerY.get();
        ChunkPos me = mc.player.getChunkPos();
        int range = this.maxDistance.getInt();
        Set<Long> drawn = new HashSet<>();

        for (Marker m : this.markers) {
            if (!this.shows(m.kind)) {
                continue;
            }
            int c = this.markerColor(m.kind);
            int cx0 = m.minX >> 4;
            int cz0 = m.minZ >> 4;
            int cx1 = Math.min(m.maxX >> 4, cx0 + 16);
            int cz1 = Math.min(m.maxZ >> 4, cz0 + 16);
            double tx = (m.minX + m.maxX) / 2.0 + 0.5;
            double tz = (m.minZ + m.maxZ) / 2.0 + 0.5;
            boolean near = false;

            for (int cx = cx0; cx <= cx1; cx++) {
                for (int cz = cz0; cz <= cz1; cz++) {
                    if (Math.max(Math.abs(cx - me.x), Math.abs(cz - me.z)) > range || !drawn.add(ChunkPos.toLong(cx, cz))) {
                        continue;
                    }
                    near = true;
                    if (chunkfinderLook) {
                        double x0 = cx * 16.0;
                        double z0 = cz * 16.0;
                        flat(r, x0, z0, x0 + 16.0, z0 + 16.0, h, tint(c, 0.157F));
                        square(r, x0, z0, x0 + 16.0, z0 + 16.0, h, 1.5F, tint(c, 1.0F));
                    } else {
                        this.drawMark(r, out, cx, cz, 0, null, "", y);
                    }
                }
            }

            if (!near) {
                continue;
            }
            double markY = chunkfinderLook ? h : y;
            if (this.tracers.get()) {
                r.tracer(tx, markY, tz, tint(c, 1.0F));
            }
            if (this.labels.get()) {
                double distance = Math.sqrt(mc.player.squaredDistanceTo(tx, mc.player.getY(), tz));
                String detail = Math.round(distance) + "m" + (m.name.isEmpty() ? "" : " \u00b7 " + m.name);
                out.add(new Label(tx, markY + (chunkfinderLook ? 1.0 : 2.5), tz, MARKER_NAMES[m.kind], detail));
            }
        }
    }

    private void drawMark(Render3D r, List<Label> out, int cx, int cz, int radius, String name, String detail, double y) {
        ChunkPos me = mc.player.getChunkPos();
        if (Math.max(Math.abs(cx - me.x), Math.abs(cz - me.z)) > this.maxDistance.get()) {
            return;
        }
        double x0 = (cx - radius) * 16.0;
        double z0 = (cz - radius) * 16.0;
        double x1 = (cx + radius + 1) * 16.0;
        double z1 = (cz + radius + 1) * 16.0;
        double mx = (x0 + x1) / 2.0;
        double mz = (z0 + z1) / 2.0;
        double half = (x1 - x0) / 2.0;
        double reach = Math.max(this.beam.is("Off") ? 0.0 : this.beamHeight.get(), this.shape.is("Box") ? this.boxHeight.get() : 12.0);
        if (!r.inView(x0, y - 1.0, z0, x1, y + reach, z1)) {
            return;
        }

        float phase = phaseOf(cx, cz);
        boolean anim = this.animate.get();
        float t = anim ? (float) (System.currentTimeMillis() % 3600000L) / 1000.0F : 0.0F;
        float op = this.opacity.get() / 100.0F * (anim ? 0.82F + 0.18F * (float) Math.sin(t * 2.4F + phase * 6.283F) : 1.0F);
        float w = this.lineWidth.get();
        int c1 = this.mainArgb(phase);
        int c2 = this.secondArgb(phase);
        double labelY = y + 2.0;

        switch (this.shape.get()) {
            case "Flat" -> {
                flat(r, x0, z0, x1, z1, y, tint(c1, op * 0.28F));
                square(r, x0, z0, x1, z1, y, w, tint(c1, op));
            }
            case "Box" -> {
                double h = this.boxHeight.get();
                r.boxSides(x0, y, z0, x1, y + h, z1, mix(c1, c2, 0.5F).scaleAlpha(op * 0.5F));
                r.setLineWidth(w);
                r.boxLines(x0, y, z0, x1, y + h, z1, tint(c1, op));
                square(r, x0, z0, x1, z1, y + h, w * 1.3F, tint(c2, op));
                labelY = y + h + 1.0;
            }
            case "Corners" -> {
                flat(r, x0, z0, x1, z1, y, tint(c1, op * 0.1F));
                double len = half * 0.4;
                double post = Math.min(8.0, half);
                double[][] corners = {{x0, z0, 1.0, 1.0}, {x1, z0, -1.0, 1.0}, {x0, z1, 1.0, -1.0}, {x1, z1, -1.0, -1.0}};
                for (double[] c : corners) {
                    line(r, c[0], y, c[1], c[0] + c[2] * len, y, c[1], w * 1.5F, tint(c1, op));
                    line(r, c[0], y, c[1], c[0], y, c[1] + c[3] * len, w * 1.5F, tint(c1, op));
                    line(r, c[0], y, c[1], c[0], y + post, c[1], w, tint(c2, op * 0.85F));
                    dot(r, c[0], y + post, c[1], tint(c2, op));
                }
            }
            case "Grid" -> {
                flat(r, x0, z0, x1, z1, y, tint(c1, op * 0.14F));
                double step = radius == 0 ? 4.0 : 16.0;
                Color grid = tint(c2, op * 0.45F);
                for (double x = x0 + step; x < x1 - 0.01; x += step) {
                    line(r, x, y, z0, x, y, z1, w * 0.6F, grid);
                }
                for (double z = z0 + step; z < z1 - 0.01; z += step) {
                    line(r, x0, y, z, x1, y, z, w * 0.6F, grid);
                }
                square(r, x0, z0, x1, z1, y, w * 1.2F, tint(c1, op));
            }
            case "Pulse" -> {
                flat(r, x0, z0, x1, z1, y, tint(c1, op * 0.1F));
                square(r, x0, z0, x1, z1, y, w * 1.2F, tint(c1, op));
                for (int k = 0; k < 3; k++) {
                    float p = frac(t * 0.45F + k / 3.0F + phase);
                    double hh = half * p;
                    square(r, mx - hh, mz - hh, mx + hh, mz + hh, y, w, mix(c2, c1, p).scaleAlpha(op * (1.0F - p)));
                }
            }
            case "Hologram" -> {
                flat(r, x0, z0, x1, z1, y, tint(c1, op * 0.18F));
                square(r, x0, z0, x1, z1, y, w * 1.3F, tint(c1, op));
                int layers = 6;
                double spacing = 1.4;
                float scroll = frac(t * 0.6F);
                for (int k = 0; k < layers; k++) {
                    float p = (k + scroll) / layers;
                    square(r, x0, z0, x1, z1, y + p * layers * spacing, w * 0.8F, mix(c1, c2, p).scaleAlpha(op * (1.0F - p) * 0.9F));
                }
                double top = y + layers * spacing;
                Color post = tint(c2, op * 0.35F);
                line(r, x0, y, z0, x0, top, z0, w * 0.7F, post);
                line(r, x1, y, z0, x1, top, z0, w * 0.7F, post);
                line(r, x0, y, z1, x0, top, z1, w * 0.7F, post);
                line(r, x1, y, z1, x1, top, z1, w * 0.7F, post);
                labelY = top + 0.6;
            }
            case "Target" -> {
                int segments = 56;
                ring(r, mx, y, mz, half, segments, w * 1.3F, tint(c1, op));
                ring(r, mx, y, mz, half * 0.66, segments, w, tint(c2, op * 0.8F));
                ring(r, mx, y, mz, half * 0.33, segments, w, tint(c1, op * 0.7F));
                double spin = t * 0.6;
                for (int k = 0; k < 4; k++) {
                    double a = spin + k * Math.PI / 2.0;
                    double cos = Math.cos(a);
                    double sin = Math.sin(a);
                    line(r, mx + cos * half * 0.78, y, mz + sin * half * 0.78, mx + cos * half * 1.12, y, mz + sin * half * 1.12, w * 1.5F, tint(c2, op));
                }
                dot(r, mx, y, mz, tint(c1, op));
            }
            default -> square(r, x0, z0, x1, z1, y, w, tint(c1, op));
        }

        this.drawBeam(r, mx, mz, y, t, phase, op, w, c1, c2);

        if (name != null && this.labels.get()) {
            double distance = Math.sqrt(mc.player.squaredDistanceTo(mx, mc.player.getY(), mz));
            String secondary = Math.round(distance) + "m" + (detail.isEmpty() ? "" : " \u00b7 " + detail);
            out.add(new Label(mx, labelY, mz, name, secondary));
        }
    }

    private void drawBeam(Render3D r, double mx, double mz, double y, float t, float phase, float op, float w, int c1, int c2) {
        double height = this.beamHeight.get();
        switch (this.beam.get()) {
            case "Laser" -> laser(r, mx, mz, y, y + height, c1, op, 0.35);
            case "Rings" -> {
                laser(r, mx, mz, y, y + height, c1, op, 0.25);
                for (int k = 0; k < 5; k++) {
                    float p = frac(t * 0.25F + k / 5.0F + phase);
                    ring(r, mx, y + p * height, mz, 1.8 - p * 0.8, 24, w, mix(c2, c1, p).scaleAlpha(op * (1.0F - p)));
                }
            }
            case "Spiral" -> {
                laser(r, mx, mz, y, y + height, c1, op, 0.16);
                int n = (int) MathHelper.clamp(height / 2.0, 24.0, 96.0);
                for (int strand = 0; strand < 2; strand++) {
                    double off = strand * Math.PI;
                    double px = 0.0;
                    double py = 0.0;
                    double pz = 0.0;
                    for (int i = 0; i <= n; i++) {
                        float p = (float) i / n;
                        double hh = p * height;
                        double a = hh * 0.3 + t * 2.0F + off;
                        double x = mx + Math.cos(a) * 1.4;
                        double z = mz + Math.sin(a) * 1.4;
                        double yy = y + hh;
                        if (i > 0) {
                            line(r, px, py, pz, x, yy, z, w, mix(c1, c2, p).scaleAlpha(op * (1.0F - p * 0.75F)));
                        }
                        px = x;
                        py = yy;
                        pz = z;
                    }
                }
            }
            default -> {
            }
        }
    }

    // ---- Render3D helpers ----

    private static void line(Render3D r, double x1, double y1, double z1, double x2, double y2, double z2, float width, Color color) {
        r.setLineWidth(width);
        r.line(x1, y1, z1, x2, y2, z2, color);
    }

    private static void square(Render3D r, double x0, double z0, double x1, double z1, double y, float width, Color color) {
        r.setLineWidth(width);
        r.line(x0, y, z0, x1, y, z0, color);
        r.line(x1, y, z0, x1, y, z1, color);
        r.line(x1, y, z1, x0, y, z1, color);
        r.line(x0, y, z1, x0, y, z0, color);
    }

    private static void flat(Render3D r, double x0, double z0, double x1, double z1, double y, Color color) {
        r.quad(x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0, color);
    }

    private static void ring(Render3D r, double cx, double y, double cz, double radius, int segments, float width, Color color) {
        r.setLineWidth(width);
        r.ring(cx, y, cz, radius, color, segments);
    }

    private static void dot(Render3D r, double x, double y, double z, Color color) {
        r.billboardGlow(x, y, z, 0.3, color, color.withAlpha(0), 10);
    }

    private static void laser(Render3D r, double x, double z, double bottom, double top, int argb, float op, double radius) {
        r.beam(x, z, bottom, top, radius, tint(argb, op * 0.7F), 1.0);
    }

    // ------------------------------------------------------------------ weights

    private static void weigh(int weight, Block... blocks) {
        for (Block b : blocks) {
            WEIGHTS.put(b, weight);
        }
    }

    static {
        weigh(5, Blocks.ENDER_CHEST, Blocks.BEACON, Blocks.NETHERITE_BLOCK, Blocks.RESPAWN_ANCHOR);
        weigh(4, Blocks.ENCHANTING_TABLE, Blocks.DIAMOND_BLOCK);
        weigh(3, Blocks.HOPPER, Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL, Blocks.CRAFTER);
        weigh(2,
            Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER, Blocks.CRAFTING_TABLE, Blocks.BARREL,
            Blocks.BREWING_STAND, Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.OBSERVER, Blocks.REPEATER,
            Blocks.COMPARATOR, Blocks.DROPPER, Blocks.SMITHING_TABLE, Blocks.GRINDSTONE, Blocks.STONECUTTER,
            Blocks.CARTOGRAPHY_TABLE, Blocks.LOOM);
        weigh(1,
            Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.TORCH, Blocks.WALL_TORCH, Blocks.SOUL_TORCH,
            Blocks.SOUL_WALL_TORCH, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH, Blocks.LANTERN, Blocks.GLOWSTONE,
            Blocks.SEA_LANTERN, Blocks.REDSTONE_LAMP, Blocks.DISPENSER);
    }

    // ------------------------------------------------------------------ data

    private record Activity(int cx, int cz, int players) {
    }

    private record Base(int id, int cx, int cz) {
    }

    private record Found(int cx, int cz, int score, int rotated, int built) {
    }

    private record Label(double x, double y, double z, String primary, String secondary) {
    }

    private record Marker(int kind, int minX, int minZ, int maxX, int maxZ, String name) {
        String key() {
            return this.kind + ":" + this.minX + "," + this.minZ + ":" + this.maxX + "," + this.maxZ;
        }
    }

    // Wire payloads. The channel ids are defined by the server, so they stay as they are.

    private record ActivityData(byte[] data) implements CustomPayload {
        static final CustomPayload.Id<ActivityData> TYPE = new CustomPayload.Id<>(Identifier.of("donutlarp", "activity"));

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return TYPE;
        }
    }

    private record BasesData(byte[] data) implements CustomPayload {
        static final CustomPayload.Id<BasesData> TYPE = new CustomPayload.Id<>(Identifier.of("donutlarp", "bases"));

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return TYPE;
        }
    }

    private record ChunkfinderData(byte[] data) implements CustomPayload {
        static final CustomPayload.Id<ChunkfinderData> TYPE = new CustomPayload.Id<>(Identifier.of("donutlarp", "chunkfinder"));

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return TYPE;
        }
    }

    private record Hello() implements CustomPayload {
        static final Hello INSTANCE = new Hello();
        static final CustomPayload.Id<Hello> TYPE = new CustomPayload.Id<>(Identifier.of("donutlarp", "chunkfinder_hello"));

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return TYPE;
        }
    }
}

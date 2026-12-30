package dev.cinder.visuals;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Forge ChatLogger port. Logs locally only when explicitly enabled. */
public final class ChatLoggerModule extends VisualModule {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    private Path logFile;
    private boolean errorReported;

    private boolean listening;

    public void register() {
        if (listening) return;
        listening = true;
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> record(message));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) record(message);
        });
    }

    @Override public String id() { return "chat_logger"; }

    private void record(Text message) {
        if (!enabled() || message == null) return;
        try {
            if (logFile == null) {
                Path folder = FabricLoader.getInstance().getConfigDir().resolve("cinder").resolve("chat-logs");
                if (Files.isSymbolicLink(folder) || Files.isSymbolicLink(folder.getParent()))
                    throw new java.io.IOException("Chat log directory must not be a symbolic link");
                Files.createDirectories(folder);
                logFile = Files.createTempFile(folder, NAME.format(LocalDateTime.now()) + "-", ".txt");
            }
            Files.writeString(logFile, message.getString() + System.lineSeparator(),
                    StandardOpenOption.APPEND, java.nio.file.LinkOption.NOFOLLOW_LINKS);
        } catch (Exception failure) {
            if (!errorReported) LoggerFactory.getLogger("Cinder").warn("Could not write local chat log", failure);
            errorReported = true;
        }
    }

    @Override public void clear() {
        logFile = null;
        errorReported = false;
    }
}

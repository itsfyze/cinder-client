package dev.cinder.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/** Local-only demonstration chat entry; never sends a packet or impersonates a player. */
public final class FakeChatModule extends VisualModule {
    @Override public String id() { return "fake_chat"; }
    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        client.inGameHud.getChatHud().addMessage(Text.literal("§6[Cinder] §eThis is a local fake chat message."));
        setEnabled(false);
    }
}

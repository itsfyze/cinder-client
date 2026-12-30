package dev.cinder.basefinding.parity.compat;

import dev.cinder.basefinding.parity.modules.SusChunks;
import dev.cinder.visuals.VisualRegistry;

/** Entry point for donor registry setup when it has to happen before the first server join. */
public final class ParitySupport {
    private ParitySupport() {
    }

    public static void initialize(VisualRegistry registry) {
        SusChunks.initNetworking();
        new LegacyBridge(registry);
    }
}

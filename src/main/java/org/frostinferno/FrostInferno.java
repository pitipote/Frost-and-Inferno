package org.frostinferno;
import net.fabricmc.api.ModInitializer;
public final class FrostInferno implements ModInitializer {
    @Override public void onInitialize() {
        org.slf4j.LoggerFactory.getLogger("frostinferno").info("Frost & Inferno smoke test initialized");
    }
}

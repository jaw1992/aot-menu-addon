package dev.aotmenu;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AotMenu implements ModInitializer {
    public static final String MOD_ID = "aotmenu";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Сколько убитых титанов даёт один кейс. */
    public static final int KILLS_PER_CASE = 20;

    /** Данные игрока: убийства, кейсы, скины. Сохраняются в мире и переживают смерть. */
    public static final AttachmentType<PlayerData> DATA = AttachmentRegistry.<PlayerData>create(
            id("player_data"),
            builder -> builder
                    .initializer(PlayerData::empty)
                    .persistent(PlayerData.CODEC)
                    .copyOnDeath());

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Payloads.register();
        ServerLogic.register();
        AotCommand.register();
        LOGGER.info("AoT Menu addon loaded");
    }
}

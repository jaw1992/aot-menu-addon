package dev.aotmenu;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Сетевые пакеты между клиентом (меню) и сервером (данные). */
public final class Payloads {
    private Payloads() {}

    // ---- сервер -> клиент ----

    /** Все данные игрока одной JSON-строкой. */
    public record Sync(String json) implements CustomPayload {
        public static final Id<Sync> ID = new Id<>(AotMenu.id("sync"));
        public static final PacketCodec<RegistryByteBuf, Sync> CODEC =
                PacketCodecs.STRING.xmap(Sync::new, Sync::json).cast();

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Что выпало из кейса. */
    public record CaseResult(String skinId, boolean duplicate) implements CustomPayload {
        public static final Id<CaseResult> ID = new Id<>(AotMenu.id("case_result"));
        public static final PacketCodec<RegistryByteBuf, CaseResult> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, CaseResult::skinId,
                PacketCodecs.BOOL, CaseResult::duplicate,
                CaseResult::new).cast();

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    // ---- клиент -> сервер ----

    public record RequestSync() implements CustomPayload {
        public static final Id<RequestSync> ID = new Id<>(AotMenu.id("request_sync"));
        public static final PacketCodec<RegistryByteBuf, RequestSync> CODEC =
                PacketCodec.<RegistryByteBuf, RequestSync>unit(new RequestSync());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record OpenCase() implements CustomPayload {
        public static final Id<OpenCase> ID = new Id<>(AotMenu.id("open_case"));
        public static final PacketCodec<RegistryByteBuf, OpenCase> CODEC =
                PacketCodec.<RegistryByteBuf, OpenCase>unit(new OpenCase());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Equip(String skinId) implements CustomPayload {
        public static final Id<Equip> ID = new Id<>(AotMenu.id("equip"));
        public static final PacketCodec<RegistryByteBuf, Equip> CODEC =
                PacketCodecs.STRING.xmap(Equip::new, Equip::skinId).cast();

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(Sync.ID, Sync.CODEC);
        PayloadTypeRegistry.playS2C().register(CaseResult.ID, CaseResult.CODEC);
        PayloadTypeRegistry.playC2S().register(RequestSync.ID, RequestSync.CODEC);
        PayloadTypeRegistry.playC2S().register(OpenCase.ID, OpenCase.CODEC);
        PayloadTypeRegistry.playC2S().register(Equip.ID, Equip.CODEC);
    }
}

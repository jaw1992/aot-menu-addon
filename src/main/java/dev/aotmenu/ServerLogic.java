package dev.aotmenu;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Вся серверная логика: подсчёт убийств, выдача и открытие кейсов, экипировка. */
public final class ServerLogic {
    private ServerLogic() {}

    public static void register() {
        // убийства титанов
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity.getWorld().isClient) return;
            if (!TitanUtil.isCountedTitan(entity)) return;

            ServerPlayerEntity killer = null;
            if (source.getAttacker() instanceof ServerPlayerEntity sp) {
                killer = sp;
            } else {
                LivingEntity adv = entity.getPrimeAdversary();
                if (adv instanceof ServerPlayerEntity sp2) killer = sp2;
            }
            if (killer == null) {
                AotMenu.LOGGER.info("Титан {} умер без убийцы-игрока (атакующий: {}) - не засчитан",
                        entity.getType().getTranslationKey(), source.getAttacker());
                return;
            }
            addKill(killer, TitanUtil.typeKey(entity), true);
        });

        // пакеты от клиента (меню)
        ServerPlayNetworking.registerGlobalReceiver(Payloads.RequestSync.ID,
                (payload, ctx) -> sync(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.OpenCase.ID,
                (payload, ctx) -> openCase(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Equip.ID,
                (payload, ctx) -> equip(ctx.player(), payload.skinId()));

        // синхронизация при входе
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
    }

    public static void sync(ServerPlayerEntity player) {
        PlayerData d = player.getAttachedOrCreate(AotMenu.DATA);
        ServerPlayNetworking.send(player, new Payloads.Sync(d.toJson()));
    }

    /** +1 убийство. Если набралось 20 (40, 60...) - сообщаем о новом кейсе. */
    public static void addKill(ServerPlayerEntity player, String typeKey, boolean notify) {
        PlayerData d = player.getAttachedOrCreate(AotMenu.DATA).withKill(typeKey);
        player.setAttached(AotMenu.DATA, d);
        if (notify && d.titanKills() % AotMenu.KILLS_PER_CASE == 0) {
            notifyCase(player, d);
        }
        sync(player);
    }

    public static void notifyCase(ServerPlayerEntity player, PlayerData d) {
        player.sendMessage(Text.literal("Вы получили кейс со скином! Доступно кейсов: " + d.casesAvailable()
                + ". Открыть: меню (K) -> Скины").formatted(Formatting.GOLD), false);
        player.getWorld().playSound(null, player.getBlockPos(),
                SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    private static void openCase(ServerPlayerEntity player) {
        PlayerData d = player.getAttachedOrCreate(AotMenu.DATA);
        if (d.casesAvailable() <= 0) {
            sync(player);
            return;
        }
        Skins.Skin skin = Skins.roll(d.ownedSkins(), player.getRandom());
        boolean duplicate = d.owns(skin.id());
        player.setAttached(AotMenu.DATA, d.withCaseOpened(skin.id()));
        ServerPlayNetworking.send(player, new Payloads.CaseResult(skin.id(), duplicate));
        sync(player);
    }

    private static void equip(ServerPlayerEntity player, String skinId) {
        PlayerData d = player.getAttachedOrCreate(AotMenu.DATA);
        if (d.owns(skinId)) {
            player.setAttached(AotMenu.DATA, d.withEquipped(skinId));
        }
        sync(player);
    }
}

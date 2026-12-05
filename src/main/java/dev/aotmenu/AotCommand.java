package dev.aotmenu;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** Команды для тестов (только операторам): чтобы не убивать 20 титанов ради проверки кейса. */
public final class AotCommand {
    private AotCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("aotmenu")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("addkills")
                                .then(CommandManager.argument("n", IntegerArgumentType.integer(1, 100000))
                                        .executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            int n = IntegerArgumentType.getInteger(ctx, "n");
                                            for (int i = 0; i < n; i++) {
                                                ServerLogic.addKill(p, "aotmenu:debug", false);
                                            }
                                            PlayerData d = p.getAttachedOrCreate(AotMenu.DATA);
                                            ServerLogic.notifyCase(p, d);
                                            ctx.getSource().sendFeedback(() -> Text.literal(
                                                    "Добавлено убийств: " + n + ". Всего: " + d.titanKills()
                                                            + ", кейсов доступно: " + d.casesAvailable()), false);
                                            return 1;
                                        })))
                        .then(CommandManager.literal("reset")
                                .executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                    p.setAttached(AotMenu.DATA, PlayerData.empty());
                                    ServerLogic.sync(p);
                                    ctx.getSource().sendFeedback(() -> Text.literal("Данные AoT Menu сброшены"), false);
                                    return 1;
                                }))));
    }
}

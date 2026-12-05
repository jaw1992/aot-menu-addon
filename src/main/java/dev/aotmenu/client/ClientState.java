package dev.aotmenu.client;

import dev.aotmenu.PlayerData;
import dev.aotmenu.Payloads;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Последние данные, пришедшие с сервера. Меню только читает отсюда. */
@Environment(EnvType.CLIENT)
public final class ClientState {
    private ClientState() {}

    public static PlayerData data = PlayerData.empty();
    public static Payloads.CaseResult lastResult;
    /** Растёт на 1 при каждом результате кейса - так меню понимает, что пришёл новый. */
    public static int resultSerial;

    public static void reset() {
        data = PlayerData.empty();
        lastResult = null;
    }
}

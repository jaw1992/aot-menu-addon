package dev.aotmenu.client;

import dev.aotmenu.Payloads;
import dev.aotmenu.PlayerData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

@Environment(EnvType.CLIENT)
public class AotMenuClient implements ClientModInitializer {
    private static KeyBinding openKey;

    @Override
    public void onInitializeClient() {
        // клавиша K (можно поменять в настройках управления)
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aotmenu.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.aotmenu"));

        ClientPlayNetworking.registerGlobalReceiver(Payloads.Sync.ID,
                (payload, ctx) -> ClientState.data = PlayerData.fromJson(payload.json()));

        ClientPlayNetworking.registerGlobalReceiver(Payloads.CaseResult.ID, (payload, ctx) -> {
            ClientState.lastResult = payload;
            ClientState.resultSerial++;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    ClientPlayNetworking.send(new Payloads.RequestSync());
                    client.setScreen(new MenuScreen());
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
    }
}

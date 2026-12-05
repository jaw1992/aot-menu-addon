package dev.aotmenu.client;

import dev.aotmenu.AotMenu;
import dev.aotmenu.Payloads;
import dev.aotmenu.PlayerData;
import dev.aotmenu.Skins;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Главное меню: Статы / Скины (кейсы) / Миссии / Сюжет. */
@Environment(EnvType.CLIENT)
public class MenuScreen extends Screen {

    private enum Tab {
        STATS("Статы"), SKINS("Скины"), MISSIONS("Миссии"), STORY("Сюжет");

        final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    private static final int LIST_W = 150;
    private static final int ROW_H = 24;
    private static final long MIN_SPIN_MS = 1800;

    private Tab tab = Tab.STATS;
    private int selected = 1;                 // индекс скина в Skins.ALL
    private int px, py, pw, ph;               // панель
    private PlayerData seen;                  // чтобы заметить новые данные с сервера

    // состояние анимации кейса
    private boolean spinning;
    private long spinStart;
    private int pendingSerial;
    private int spinSeed;
    private Payloads.CaseResult shownResult;
    private long revealTime;

    public MenuScreen() {
        super(Text.literal("AoT Меню"));
    }

    @Override
    public boolean shouldPause() {
        return false; // иначе в одиночке сервер "на паузе" и кейс не откроется
    }

    // ------------------------------------------------------------------ init

    @Override
    protected void init() {
        pw = Math.min(400, width - 16);
        ph = Math.min(250, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        seen = ClientState.data;

        int gap = 4;
        int tw = (pw - 20 - gap * 3) / 4;
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            final Tab t = tabs[i];
            ButtonWidget b = ButtonWidget.builder(Text.literal(t.title), btn -> {
                tab = t;
                clearAndInit();
            }).dimensions(px + 10 + i * (tw + gap), py + 8, tw, 20).build();
            b.active = (tab != t);
            addDrawableChild(b);
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                .dimensions(px + pw - 10 - 70, py + ph - 26, 70, 18).build());

        if (tab == Tab.SKINS) initSkins();
    }

    private int contentY() {
        return py + 36;
    }

    private int rightX() {
        return px + 10 + LIST_W + 10;
    }

    private int rightW() {
        return pw - 20 - LIST_W - 10;
    }

    private void initSkins() {
        PlayerData d = ClientState.data;
        int avail = d.casesAvailable();
        int rx = rightX(), rw = rightW(), y0 = contentY();

        ButtonWidget open = ButtonWidget.builder(
                Text.literal(avail > 0 ? "Открыть кейс (" + avail + ")" : "Нет кейсов"),
                b -> onOpenCase()).dimensions(rx, y0 + 72, rw, 18).build();
        open.active = avail > 0 && !spinning;
        addDrawableChild(open);

        Skins.Skin s = Skins.ALL.get(selected);
        boolean owned = d.owns(s.id());
        boolean equipped = d.equippedSkin().equals(s.id());
        ButtonWidget equip = ButtonWidget.builder(
                Text.literal(equipped ? "Экипировано" : (owned ? "Экипировать" : "Закрыто")),
                b -> ClientPlayNetworking.send(new Payloads.Equip(s.id())))
                .dimensions(rx, py + ph - 26, Math.max(60, rw - 80), 18).build();
        equip.active = owned && !equipped;
        addDrawableChild(equip);
    }

    private void onOpenCase() {
        if (spinning || ClientState.data.casesAvailable() <= 0) return;
        spinning = true;
        shownResult = null;
        spinStart = System.currentTimeMillis();
        pendingSerial = ClientState.resultSerial;
        spinSeed = (int) (spinStart % 1000);
        ClientPlayNetworking.send(new Payloads.OpenCase());
        clearAndInit();
    }

    // ---------------------------------------------------------------- render

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xB0000000);
        ctx.fill(px, py, px + pw, py + ph, 0xF0141820);
        ctx.drawBorder(px, py, pw, ph, 0xFF3A4254);
        ctx.fill(px + 1, py + 32, px + pw - 1, py + 33, 0xFF3A4254);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (seen != ClientState.data) clearAndInit();
        tickSpin();
        super.render(ctx, mouseX, mouseY, delta);
        switch (tab) {
            case STATS -> drawStats(ctx);
            case SKINS -> drawSkins(ctx, mouseX, mouseY);
            case MISSIONS -> drawPlaceholder(ctx, "Миссии");
            case STORY -> drawPlaceholder(ctx, "Сюжет");
        }
    }

    private void tickSpin() {
        if (!spinning) return;
        long el = System.currentTimeMillis() - spinStart;
        if (ClientState.resultSerial != pendingSerial && el >= MIN_SPIN_MS) {
            spinning = false;
            shownResult = ClientState.lastResult;
            revealTime = System.currentTimeMillis();
            if (shownResult != null) {
                int idx = Skins.indexOf(shownResult.skinId());
                if (idx >= 0) selected = idx;
                MinecraftClient.getInstance().getSoundManager()
                        .play(PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0f));
            }
            clearAndInit();
        } else if (el > 7000) { // сервер не ответил
            spinning = false;
            clearAndInit();
        }
    }

    // ----------------------------------------------------------------- stats

    private void drawStats(DrawContext ctx) {
        PlayerData d = ClientState.data;
        int x = px + 14, y = py + 40, barW = pw - 28;

        ctx.drawText(textRenderer, "Титанов убито: " + d.titanKills(), x, y, 0xFFFFFFFF, true);

        int by = y + 16;
        ctx.fill(x, by, x + barW, by + 11, 0xFF0B0D12);
        ctx.drawBorder(x, by, barW, 11, 0xFF3A4254);
        int filled = (int) ((barW - 2) * (d.progressToNext() / (float) AotMenu.KILLS_PER_CASE));
        ctx.fill(x + 1, by + 1, x + 1 + filled, by + 10, 0xFFE0A030);
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal(d.progressToNext() + " / " + AotMenu.KILLS_PER_CASE + " до следующего кейса"),
                x + barW / 2, by + 2, 0xFFFFFFFF);

        int ly = by + 20;
        ctx.drawText(textRenderer, "Кейсов получено: " + d.casesEarned()
                + "   открыто: " + d.casesOpened() + "   доступно: " + d.casesAvailable(), x, ly, 0xFFD0D6E0, true);

        int unlocked = 0;
        for (Skins.Skin s : Skins.ALL) if (s.weight() > 0 && d.owns(s.id())) unlocked++;
        ctx.drawText(textRenderer, "Скинов открыто: " + unlocked + " / " + Skins.casePool().size(),
                x, ly + 12, 0xFFD0D6E0, true);
        Skins.Skin eq = Skins.byId(d.equippedSkin());
        ctx.drawText(textRenderer, "Экипирован: " + eq.name(), x, ly + 24, eq.rarity().color, true);

        int ty = ly + 44;
        ctx.drawText(textRenderer, "Убийства по типам титанов", x, ty, 0xFF8A94A8, false);
        ctx.fill(x, ty + 10, x + barW, ty + 11, 0xFF2A3040);
        if (d.killsByType().isEmpty()) {
            ctx.drawText(textRenderer, "Пока никого не убито", x, ty + 16, 0xFF606878, false);
            return;
        }
        List<Map.Entry<String, Integer>> top = d.killsByType().entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue()).limit(5).toList();
        int ry = ty + 16;
        for (Map.Entry<String, Integer> e : top) {
            ctx.drawText(textRenderer, typeName(e.getKey()), x, ry, 0xFFE8ECF4, false);
            String n = String.valueOf(e.getValue());
            ctx.drawText(textRenderer, n, x + barW - textRenderer.getWidth(n), ry, 0xFFE0A030, false);
            ry += 11;
        }
    }

    private static String typeName(String key) {
        Identifier id = Identifier.tryParse(key);
        if (id != null) {
            Optional<EntityType<?>> t = Registries.ENTITY_TYPE.getOrEmpty(id);
            if (t.isPresent() && I18n.hasTranslation(t.get().getTranslationKey())) {
                return t.get().getName().getString();
            }
        }
        String path = key.contains(":") ? key.substring(key.indexOf(':') + 1) : key;
        StringBuilder sb = new StringBuilder();
        for (String part : path.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    // ----------------------------------------------------------------- skins

    private void drawSkins(DrawContext ctx, int mouseX, int mouseY) {
        PlayerData d = ClientState.data;
        int cx = px + 10, y0 = contentY();

        // список скинов
        for (int i = 0; i < Skins.ALL.size(); i++) {
            Skins.Skin s = Skins.ALL.get(i);
            boolean owned = d.owns(s.id());
            int ry = y0 + i * ROW_H;
            boolean hover = mouseX >= cx && mouseX < cx + LIST_W && mouseY >= ry && mouseY < ry + 22;
            int bg = i == selected ? 0xFF2A3347 : (hover ? 0xFF222A3A : 0xFF1A2030);
            ctx.fill(cx, ry, cx + LIST_W, ry + 22, bg);
            ctx.fill(cx, ry, cx + 3, ry + 22, owned ? s.rarity().color : 0xFF4A4A4A);
            ctx.drawText(textRenderer, s.name(), cx + 8, ry + 3, owned ? 0xFFFFFFFF : 0xFF808080, false);
            ctx.drawText(textRenderer, owned ? s.rarity().label : "Закрыто", cx + 8, ry + 13,
                    owned ? s.rarity().color : 0xFF606060, false);
            if (d.equippedSkin().equals(s.id())) {
                String t = "надето";
                ctx.drawText(textRenderer, t, cx + LIST_W - 4 - textRenderer.getWidth(t), ry + 8, 0xFF5CD66C, false);
            }
        }

        // правая часть: кейсы
        int rx = rightX(), rw = rightW();
        ctx.drawText(textRenderer, "Кейсов доступно: " + d.casesAvailable(), rx, y0, 0xFFFFFFFF, true);
        ctx.drawText(textRenderer, "До следующего: " + (AotMenu.KILLS_PER_CASE - d.progressToNext()) + " убийств",
                rx, y0 + 12, 0xFF8A94A8, false);
        drawReel(ctx, rx, y0 + 26, rw, 40);

        // выбранный скин
        Skins.Skin s = Skins.ALL.get(selected);
        boolean owned = d.owns(s.id());
        ctx.drawText(textRenderer, s.name(), rx, y0 + 98, s.rarity().color, true);
        ctx.drawText(textRenderer, s.rarity().label + (owned ? "  -  открыт" : "  -  выпадает из кейса"),
                rx, y0 + 110, 0xFF8A94A8, false);
        ctx.drawTextWrapped(textRenderer, Text.literal(s.desc()), rx, y0 + 124, rw, 0xFFB0B8C8);
    }

    private void drawReel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, 0xFF0B0D12);
        ctx.drawBorder(x, y, w, h, 0xFF3A4254);
        int cx = x + w / 2;

        if (spinning) {
            long el = System.currentTimeMillis() - spinStart;
            List<Skins.Skin> pool = Skins.casePool();
            int idx = (int) (el / (70.0 + el / 12.0));
            Skins.Skin s = pool.get(Math.floorMod(spinSeed + idx, pool.size()));
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(s.name()), cx, y + 16, s.rarity().color);
            ctx.fill(x + 2, y + 2, x + 4, y + h - 2, 0xFFE0A030);
            ctx.fill(x + w - 4, y + 2, x + w - 2, y + h - 2, 0xFFE0A030);
        } else if (shownResult != null) {
            Skins.Skin s = Skins.byId(shownResult.skinId());
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Выпало!"), cx, y + 6, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(s.name()), cx, y + 18, s.rarity().color);
            String sub = s.rarity().label + (shownResult.duplicate() ? " (дубликат)" : "");
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(sub), cx, y + 29, 0xFF8A94A8);
            long since = System.currentTimeMillis() - revealTime;
            if (since < 400) {
                int a = (int) (200 * (1 - since / 400.0));
                ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, (a << 24) | 0xFFFFFF);
            }
        } else {
            ctx.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("Убей " + AotMenu.KILLS_PER_CASE + " титанов - получи кейс"),
                    cx, y + 16, 0xFF606878);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (tab == Tab.SKINS && button == 0) {
            int cx = px + 10, y0 = contentY();
            if (mouseX >= cx && mouseX < cx + LIST_W && mouseY >= y0) {
                int i = (int) ((mouseY - y0) / ROW_H);
                if (i >= 0 && i < Skins.ALL.size() && (mouseY - y0) % ROW_H < 22) {
                    selected = i;
                    clearAndInit();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ----------------------------------------------------------- placeholders

    private void drawPlaceholder(DrawContext ctx, String name) {
        int cx = px + pw / 2, cy = py + ph / 2 - 10;
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(name), cx, cy - 8, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Вкладка пока пустая - скоро наполним"),
                cx, cy + 6, 0xFF606878);
    }
}

package dev.aotmenu;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Всё, что мы храним про игрока. Кейсы не хранятся отдельным числом:
 * доступные = (убийства / KILLS_PER_CASE) - открытые. Так нельзя "потерять" кейс.
 */
public record PlayerData(
        int titanKills,
        int casesOpened,
        List<String> ownedSkins,
        String equippedSkin,
        Map<String, Integer> killsByType) {

    public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.optionalFieldOf("titanKills", 0).forGetter(PlayerData::titanKills),
            Codec.INT.optionalFieldOf("casesOpened", 0).forGetter(PlayerData::casesOpened),
            Codec.STRING.listOf().optionalFieldOf("ownedSkins", List.of(Skins.DEFAULT)).forGetter(PlayerData::ownedSkins),
            Codec.STRING.optionalFieldOf("equippedSkin", Skins.DEFAULT).forGetter(PlayerData::equippedSkin),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("killsByType", Map.of()).forGetter(PlayerData::killsByType)
    ).apply(inst, PlayerData::new));

    public static PlayerData empty() {
        return new PlayerData(0, 0, List.of(Skins.DEFAULT), Skins.DEFAULT, Map.of());
    }

    public int casesEarned() {
        return titanKills / AotMenu.KILLS_PER_CASE;
    }

    public int casesAvailable() {
        return Math.max(0, casesEarned() - casesOpened);
    }

    /** Сколько убийств набрано в текущем "круге" до следующего кейса (0..19). */
    public int progressToNext() {
        return titanKills % AotMenu.KILLS_PER_CASE;
    }

    public boolean owns(String skinId) {
        return ownedSkins.contains(skinId);
    }

    public PlayerData withKill(String typeKey) {
        Map<String, Integer> m = new HashMap<>(killsByType);
        m.merge(typeKey, 1, Integer::sum);
        return new PlayerData(titanKills + 1, casesOpened, ownedSkins, equippedSkin, m);
    }

    public PlayerData withCaseOpened(String skinId) {
        List<String> owned = new ArrayList<>(ownedSkins);
        if (!owned.contains(skinId)) owned.add(skinId);
        return new PlayerData(titanKills, casesOpened + 1, owned, equippedSkin, killsByType);
    }

    public PlayerData withEquipped(String skinId) {
        return new PlayerData(titanKills, casesOpened, ownedSkins, skinId, killsByType);
    }

    public String toJson() {
        return CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow().toString();
    }

    public static PlayerData fromJson(String json) {
        try {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseGet(PlayerData::empty);
        } catch (Exception e) {
            return empty();
        }
    }
}

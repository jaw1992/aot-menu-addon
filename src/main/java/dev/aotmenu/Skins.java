package dev.aotmenu;

import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Каталог скинов УПМ. Сюда же потом добавляются новые. */
public final class Skins {
    private Skins() {}

    public static final String DEFAULT = "standard";

    public enum Rarity {
        COMMON("Обычный", 0xFFB0B0B0),
        RARE("Редкий", 0xFF4B9BFF),
        EPIC("Эпический", 0xFFB45BFF),
        LEGENDARY("Легендарный", 0xFFFFB03A);

        public final String label;
        public final int color;

        Rarity(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    /** weight = шанс выпадения в кейсе (0 = в кейсе не выпадает). */
    public record Skin(String id, String name, String desc, Rarity rarity, int weight) {}

    public static final List<Skin> ALL = List.of(
            new Skin(DEFAULT, "Стандартный", "Обычный гир из мода. Есть у всех.", Rarity.COMMON, 0),
            new Skin("heavy", "Тяжёлый", "Огромный короб, два баллона, наплечники и пушки на бёдрах.", Rarity.RARE, 30),
            new Skin("jet", "Реактивный", "Два реактивных сопла, крылышки и красный киль.", Rarity.RARE, 30),
            new Skin("wings", "Крылья", "Веер перьев-лезвий за спиной с синим ядром.", Rarity.EPIC, 22),
            new Skin("spider", "Паук", "Механические лапы над плечами и вдоль боков.", Rarity.LEGENDARY, 10),
            new Skin("halo", "Нимб", "Светящееся кольцо на мачте и дроны по бокам.", Rarity.LEGENDARY, 8)
    );

    public static Skin byId(String id) {
        for (Skin s : ALL) if (s.id().equals(id)) return s;
        return ALL.get(0);
    }

    public static int indexOf(String id) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(id)) return i;
        return -1;
    }

    /** Скины, которые вообще могут выпасть из кейса. */
    public static List<Skin> casePool() {
        List<Skin> pool = new ArrayList<>();
        for (Skin s : ALL) if (s.weight() > 0) pool.add(s);
        return pool;
    }

    /**
     * Крутит кейс. Пока есть неоткрытые скины - выпадают только они (дубликатов нет).
     * Когда коллекция собрана - выпадает любой, это уже дубликат.
     */
    public static Skin roll(Collection<String> owned, Random rnd) {
        List<Skin> pool = new ArrayList<>();
        for (Skin s : casePool()) if (!owned.contains(s.id())) pool.add(s);
        if (pool.isEmpty()) pool = casePool();
        int total = 0;
        for (Skin s : pool) total += s.weight();
        int r = rnd.nextInt(total);
        for (Skin s : pool) {
            r -= s.weight();
            if (r < 0) return s;
        }
        return pool.get(0);
    }
}

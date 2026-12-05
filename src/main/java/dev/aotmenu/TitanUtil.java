package dev.aotmenu;

import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;

import java.util.Set;

/**
 * Определяет, считается ли убитая сущность титаном из Danny's AoT.
 * Классы мода берём через рефлексию, чтобы не тянуть его jar в зависимости сборки.
 */
public final class TitanUtil {
    private TitanUtil() {}

    /** Эти классы не считаем (тестовые заготовки). */
    private static final Set<String> EXCLUDED = Set.of("TestShifterTitanEntity");

    private static boolean resolved;
    private static Class<?> titanBase;      // daot.TitanEntity (чистые титаны, большинство мобов)
    private static Class<?> shifterIface;   // daot.ShifterTitan (титаны-шифтеры: Атакующий, Огр...)

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        titanBase = load("daot.TitanEntity");
        shifterIface = load("daot.ShifterTitan");
        if (titanBase == null) {
            AotMenu.LOGGER.warn("daot.TitanEntity не найден - убийства титанов считаться не будут. Мод Danny's AoT установлен?");
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean isCountedTitan(Entity e) {
        resolve();
        boolean titan = (titanBase != null && titanBase.isInstance(e))
                || (shifterIface != null && shifterIface.isInstance(e));
        return titan && !EXCLUDED.contains(e.getClass().getSimpleName());
    }

    /** Ключ типа для статистики, например "dannys-aot:pure_titan". */
    public static String typeKey(Entity e) {
        return Registries.ENTITY_TYPE.getId(e.getType()).toString();
    }
}

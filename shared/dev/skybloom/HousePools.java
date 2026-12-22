package dev.skybloom;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Adds a building to one of the game's template pools once it is loaded. The entries that vanilla,
 * data packs and other mods put there stay, which a replaced pool file could not promise. The game
 * offers no way in, so the pool's two lists are found by their types, which are the same on both loaders.
 */
public final class HousePools {
    private HousePools() {}

    /**
     * @param pool    a structure template pool
     * @param element an element of such a pool
     * @throws ReflectiveOperationException if the pool does not look as expected; it is unchanged then
     */
    @SuppressWarnings("unchecked")
    public static void add(Object pool, Object element, int weight) throws ReflectiveOperationException {
        Field weighted = field(pool, List.class), drawn = field(pool, ObjectArrayList.class);
        List<Object> all = new ArrayList<>((List<Object>) weighted.get(pool));
        all.add(Pair.of(element, weight));
        List<Object> picks = (List<Object>) drawn.get(pool);
        weighted.set(pool, all);
        // The game draws from a list that holds every element as many times as it weighs.
        for (int i = 0; i < weight; i++) picks.add(element);
    }

    private static Field field(Object pool, Class<?> type) throws ReflectiveOperationException {
        for (Field field : pool.getClass().getDeclaredFields()) {
            if (field.getType() == type && !Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                return field;
            }
        }
        throw new NoSuchFieldException("no " + type.getSimpleName() + " in " + pool.getClass());
    }
}

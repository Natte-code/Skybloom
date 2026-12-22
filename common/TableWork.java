package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Moves items for the Pyrotechnic Table. Everything that takes or gives more than one stack happens
 * here, on copies of the slots, and either succeeds completely or changes nothing, so no sequence of
 * clicks can create or lose an item. The loaders write the lists back to the real slots.
 *
 * <p>Stacks in the lists are never modified, only replaced.
 *
 * @param <T> the loader's item stack
 */
public final class TableWork<T> {
    /** What this class needs to know about a loader's item stacks. */
    public interface Stacks<T> {
        /** Must return {@link Table.Item#EMPTY} for an empty stack. */
        Table.Item look(T stack);

        int max(T stack);

        /** Same item with the same data, whatever the counts. */
        boolean same(T a, T b);

        /** A new stack; the empty stack for a count of 0. */
        T copy(T stack, int count);

        T empty();
    }

    private final Stacks<T> stacks;
    /** Turns a {@link Star} or {@link Rocket} into the finished stack, three for rockets. */
    private final Function<Object, T> maker;
    /** Turns a design into its blueprint. */
    private final Function<Object, T> drawer;

    public TableWork(Stacks<T> stacks, Function<Object, T> maker, Function<Object, T> drawer) {
        this.stacks = stacks;
        this.maker = maker;
        this.drawer = drawer;
    }

    public List<Table.Item> look(List<T> slots) {
        List<Table.Item> items = new ArrayList<>(slots.size());
        for (T stack : slots) items.add(stacks.look(stack));
        return items;
    }

    /** The stack in the result slot, or empty. */
    public T result(List<T> table, Table.Settings settings) {
        Table.Outcome outcome = Table.outcome(look(table), settings);
        return outcome.ready() ? maker.apply(outcome.design()) : stacks.empty();
    }

    /** The blueprint in the copy slot, or empty. */
    public T blueprint(List<T> table, Table.Settings settings) {
        Table.Outcome outcome = Table.copy(look(table), settings);
        return outcome.ready() ? drawer.apply(outcome.design()) : stacks.empty();
    }

    /** Shift-click on the copy slot: one blueprint, not all the player's paper. */
    public boolean copyOne(List<T> table, List<T> inventory, Table.Settings settings) {
        T made = blueprint(table, settings);
        return !stacks.look(made).isEmpty() && insert(inventory, made) && pay(table, settings, true);
    }

    /**
     * Takes the cost of one craft from the table. False, and nothing is taken, if it cannot be paid.
     *
     * @param copy whether a blueprint was taken rather than the star or rockets
     */
    public boolean pay(List<T> table, Table.Settings settings, boolean copy) {
        List<Table.Item> items = look(table);
        Table.Outcome outcome = copy ? Table.copy(items, settings) : Table.outcome(items, settings);
        if (!outcome.ready()) return false;
        for (int slot = 0; slot < Table.INPUTS; slot++) {
            if (items.get(slot).count() < outcome.cost().get(slot)) return false;
        }
        for (int slot = 0; slot < Table.INPUTS; slot++) {
            int cost = outcome.cost().get(slot);
            if (cost > 0) table.set(slot, stacks.copy(table.get(slot), items.get(slot).count() - cost));
        }
        return true;
    }

    /**
     * Shift-click on the result: crafts the same design until something runs out or the next batch
     * would not fit as a whole.
     *
     * @return how many times it crafted
     */
    public int craftAll(List<T> table, List<T> inventory, Table.Settings settings) {
        Object design = Table.outcome(look(table), settings).design();
        int crafts = 0;
        while (true) {
            Table.Outcome next = Table.outcome(look(table), settings);
            // A dye that ran out would otherwise quietly turn the rest into another star.
            if (!next.ready() || !next.design().equals(design)) return crafts;
            if (!insert(inventory, maker.apply(design))) return crafts;
            pay(table, settings, false);
            crafts++;
        }
    }

    /**
     * Shift-click on one of the player's stacks: into the slot of the open tab that already holds the
     * same item, or else the first empty one that takes it. Never puts the same modifier in twice.
     */
    public boolean moveIn(List<T> table, List<T> inventory, int from, Table.Settings settings) {
        T stack = inventory.get(from);
        Table.Item item = stacks.look(stack);
        int target = -1;
        for (int slot = 0; slot < Table.INPUTS; slot++) {
            if (!Table.shown(slot, settings.tab()) || !Table.accepts(slot, item)) continue;
            int there = stacks.look(table.get(slot)).count();
            if (there > 0 && stacks.same(table.get(slot), stack)) {
                if (there < stacks.max(stack)) {
                    target = slot;
                    break;
                }
                if (slot >= Table.MODIFIERS && slot < Table.PAPER) return false;
            } else if (slot >= Table.MODIFIERS && slot < Table.PAPER && stacks.look(table.get(slot)).id().equals(item.id())) {
                return false; // the same modifier under another name
            } else if (there == 0 && target < 0) {
                target = slot;
            }
        }
        if (target < 0) return false;
        int there = stacks.look(table.get(target)).count();
        int moved = Math.min(item.count(), stacks.max(stack) - there);
        table.set(target, stacks.copy(stack, there + moved));
        inventory.set(from, stacks.copy(stack, item.count() - moved));
        return true;
    }

    /** Adds the whole stack, or nothing. */
    public boolean insert(List<T> inventory, T stack) {
        List<T> slots = new ArrayList<>(inventory);
        int left = stacks.look(stack).count();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < slots.size() && left > 0; i++) {
                T there = slots.get(i);
                int count = stacks.look(there).count();
                if (pass == 0 ? count == 0 || !stacks.same(there, stack) : count > 0) continue;
                int move = Math.min(left, stacks.max(stack) - count);
                if (move <= 0) continue;
                slots.set(i, stacks.copy(stack, count + move));
                left -= move;
            }
        }
        if (left > 0) return false;
        replace(inventory, slots);
        return true;
    }

    /**
     * Lays out what the blueprint asks for from the player's items: one set, or one more set if the
     * table already holds the design. Other things in the way go back to the player first.
     *
     * @return the settings the blueprint uses, or null, with nothing moved, if something is missing
     *     or does not fit
     */
    public Table.Settings fill(List<T> table, List<T> inventory, Table.Settings settings) {
        List<T> slots = new ArrayList<>(table), items = new ArrayList<>(inventory);
        Object design = stacks.look(table.get(Table.BLUEPRINT)).blueprint();
        Table.Settings next;
        if (design instanceof Star star) {
            next = new Table.Settings(Table.Tab.STARS, star.distribution(), settings.flight());
        } else if (design instanceof Rocket rocket) {
            next = new Table.Settings(Table.Tab.ROCKETS, settings.distribution(), rocket.flight());
        } else {
            return null;
        }

        boolean again = design.equals(Table.outcome(look(slots), next).design());
        if (again) {
            for (int slot = 0; slot < Table.INPUTS; slot++) {
                T there = slots.get(slot);
                if (!used(slot, design, next.tab()) || slot == Table.PATTERN || stacks.look(there).isEmpty()) continue;
                if (!move(items, slots, slot, 1, stack -> stacks.same(stack, there))) return null;
            }
        } else {
            for (int slot = 0; slot < Table.INPUTS; slot++) {
                if (!own(slot, next.tab()) || stacks.look(slots.get(slot)).isEmpty()) continue;
                if (!insert(items, slots.get(slot))) return null;
                slots.set(slot, stacks.empty());
            }
            if (!layOut(design, items, slots)) return null;
        }

        // Gunpowder and paper are shared by both tabs, so top them up to what the sets need.
        int sets = Integer.MAX_VALUE;
        for (int slot = 0; slot < Table.INPUTS; slot++) {
            int count = stacks.look(slots.get(slot)).count();
            if (used(slot, design, next.tab()) && slot != Table.PATTERN && count > 0) sets = Math.min(sets, count);
        }
        // A plain drawing needs nothing but gunpowder; an empty rocket is nothing at all.
        if (sets == Integer.MAX_VALUE && !(design instanceof Star)) return null;
        if (sets == Integer.MAX_VALUE) sets = again ? stacks.look(slots.get(Table.GUNPOWDER)).count() + 1 : 1;
        boolean rocket = next.tab() == Table.Tab.ROCKETS;
        if (!topUp(items, slots, Table.GUNPOWDER, Crafting.GUNPOWDER, sets * (rocket ? next.flight() : 1))) return null;
        if (rocket && !topUp(items, slots, Table.PAPER, Crafting.PAPER, sets)) return null;

        replace(table, slots);
        replace(inventory, items);
        return next;
    }

    private boolean layOut(Object design, List<T> items, List<T> slots) {
        if (design instanceof Star star) {
            if (!move(items, slots, Table.PATTERN, 1, stack -> Table.isPattern(stacks.look(stack), star))) return false;
            for (int i = 0; i < Table.dyesFor(star).size(); i++) {
                if (!move(items, slots, Table.COLORS + i, 1, is(Crafting.dyeItem(star.colors().get(i)), null))) return false;
            }
            for (int i = 0; i < star.fades().size(); i++) {
                if (!move(items, slots, Table.FADES + i, 1, is(Crafting.dyeItem(star.fades().get(i)), null))) return false;
            }
            int slot = Table.MODIFIERS;
            for (Modifier modifier : star.modifiers()) {
                if (!move(items, slots, slot++, 1, is(Table.modifierItem(modifier), null))) return false;
            }
            return true;
        }
        List<List<Star>> stages = ((Rocket) design).stages();
        for (int row = 0; row < stages.size(); row++) {
            for (int i = 0; i < stages.get(row).size(); i++) {
                int slot = Table.STARS + row * Rocket.MAX_STARS_PER_STAGE + i;
                if (!move(items, slots, slot, 1, is(Crafting.STAR_ITEM, stages.get(row).get(i)))) return false;
            }
        }
        return true;
    }

    private Predicate<T> is(String id, Star star) {
        return stack -> Table.is(stacks.look(stack), id, star);
    }

    /** Slots only this tab uses and the design takes something from; a drawing ignores dyes for the color. */
    private static boolean used(int slot, Object design, Table.Tab tab) {
        boolean ignored = slot >= Table.COLORS && slot < Table.COLORS + Star.MAX_COLORS
            && design instanceof Star star && Table.dyesFor(star).isEmpty();
        return own(slot, tab) && !ignored;
    }

    /** Slots only this tab uses. */
    private static boolean own(int slot, Table.Tab tab) {
        return Table.shown(slot, tab) && !(Table.shown(slot, Table.Tab.STARS) && Table.shown(slot, Table.Tab.ROCKETS));
    }

    private boolean topUp(List<T> items, List<T> slots, int slot, String id, int wanted) {
        // One slot cannot always hold gunpowder for every set; the rest is topped up later.
        int more = Math.min(wanted, 64) - stacks.look(slots.get(slot)).count();
        return more <= 0 || move(items, slots, slot, more, is(id, null));
    }

    /** Moves this many matching items into one table slot, or returns false. */
    private boolean move(List<T> items, List<T> slots, int slot, int count, Predicate<T> wanted) {
        for (int i = 0; i < items.size() && count > 0; i++) {
            T from = items.get(i), to = slots.get(slot);
            int have = stacks.look(from).count(), there = stacks.look(to).count();
            if (have == 0 || !wanted.test(from) || there > 0 && !stacks.same(from, to)) continue;
            int moved = Math.min(Math.min(have, count), stacks.max(from) - there);
            if (moved <= 0) return false;
            slots.set(slot, stacks.copy(from, there + moved));
            items.set(i, stacks.copy(from, have - moved));
            count -= moved;
        }
        return count == 0;
    }

    private static <T> void replace(List<T> target, List<T> source) {
        for (int i = 0; i < target.size(); i++) {
            if (target.get(i) != source.get(i)) target.set(i, source.get(i));
        }
    }
}

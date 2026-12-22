package dev.skybloom.fabric;

import com.google.common.collect.ImmutableSet;
import dev.skybloom.Cake;
import dev.skybloom.HousePools;
import dev.skybloom.Pyrotechnician;
import dev.skybloom.Rocket;
import dev.skybloom.Showcase;
import dev.skybloom.Star;
import dev.skybloom.Workshop;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.fabricmc.fabric.api.registry.VillagerInteractionRegistries;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.poi.PointOfInterestType;

/** The pyrotechnician: job site, profession, trades, gift and workshop. {@link Pyrotechnician} and {@link Workshop} hold the content. */
final class SkybloomVillagers {
    private static final RegistryKey<PointOfInterestType> JOB_SITE =
        RegistryKey.of(RegistryKeys.POINT_OF_INTEREST_TYPE, SkybloomItems.id(Pyrotechnician.ID));
    static final VillagerProfession PYROTECHNICIAN = Registry.register(Registries.VILLAGER_PROFESSION, JOB_SITE.getValue(),
        new VillagerProfession(Pyrotechnician.ID, site -> site.matchesKey(JOB_SITE), site -> site.matchesKey(JOB_SITE),
            ImmutableSet.of(), ImmutableSet.of(), SoundEvents.ENTITY_VILLAGER_WORK_CARTOGRAPHER));

    private SkybloomVillagers() {}

    static void register() {
        PointOfInterestHelper.register(JOB_SITE.getValue(), 1, 1, SkybloomItems.TABLE);
        for (int level = 1; level <= Pyrotechnician.LEVELS; level++) {
            var offers = Pyrotechnician.offers(level);
            TradeOfferHelper.registerVillagerOffers(PYROTECHNICIAN, level, factories ->
                offers.forEach(offer -> factories.add((villager, random) -> trade(offer, offer.pick(random::nextInt)))));
        }
        VillagerInteractionRegistries.registerGiftLootTable(PYROTECHNICIAN,
            RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.of(Pyrotechnician.GIFT)));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> build(server.getRegistryManager()));
    }

    static TradeOffer trade(Pyrotechnician.Offer offer, Pyrotechnician.Trade trade) {
        return new TradeOffer(new TradedItem(item(trade.pays()), trade.pays().count()), stack(trade.gets()),
            offer.uses(), offer.xp(), Pyrotechnician.PRICE_MULTIPLIER);
    }

    private static Item item(Pyrotechnician.Goods goods) {
        return Registries.ITEM.get(Identifier.of(goods.item()));
    }

    static ItemStack stack(Pyrotechnician.Goods goods) {
        Item item = item(goods);
        ItemStack stack = goods.design() instanceof Rocket rocket && item == SkybloomItems.ROCKET
            ? SkybloomItems.rocket(rocket, goods.count()) : new ItemStack(item, goods.count());
        if (goods.design() instanceof Star star) stack.set(SkybloomItems.STAR_DESIGN, star);
        if (goods.design() instanceof Rocket rocket) stack.set(SkybloomItems.ROCKET_DESIGN, rocket);
        if (goods.design() instanceof Cake cake) stack.set(SkybloomCakes.CAKE, cake);
        if (goods.design() == Showcase.FINALE) stack.set(DataComponentTypes.ITEM_NAME, Text.translatable("item.skybloom.rocket.finale"));
        return stack;
    }

    /** Adds the workshops to the villages of the world that is about to start. */
    static void build(DynamicRegistryManager registries) {
        var pools = registries.get(RegistryKeys.TEMPLATE_POOL);
        var processors = registries.get(RegistryKeys.PROCESSOR_LIST);
        for (Workshop.Place place : Workshop.PLACES) {
            var pool = pools.getOrEmpty(Identifier.of(place.pool()));
            var processor = processors.getEntry(Identifier.of(place.processors()));
            // A data pack may have removed either.
            if (pool.isEmpty() || processor.isEmpty()) continue;
            try {
                HousePools.add(pool.get(), StructurePoolElement.ofProcessedLegacySingle(place.template(), processor.get())
                    .apply(StructurePool.Projection.RIGID), Workshop.WEIGHT);
            } catch (ReflectiveOperationException | RuntimeException e) {
                System.getLogger("Skybloom").log(System.Logger.Level.WARNING, "Skybloom: no workshops in " + place.pool(), e);
            }
        }
    }
}

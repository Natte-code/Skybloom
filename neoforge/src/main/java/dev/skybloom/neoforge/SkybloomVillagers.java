package dev.skybloom.neoforge;

import com.google.common.collect.ImmutableSet;
import com.mojang.logging.LogUtils;
import dev.skybloom.Cake;
import dev.skybloom.HousePools;
import dev.skybloom.Pyrotechnician;
import dev.skybloom.Rocket;
import dev.skybloom.Showcase;
import dev.skybloom.Star;
import dev.skybloom.Workshop;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.util.Set;

/**
 * The pyrotechnician: job site, profession, trades and workshop. {@link Pyrotechnician} and {@link Workshop}
 * hold the content. The gift is in the data map {@code neoforge:raid_hero_gifts}.
 */
final class SkybloomVillagers {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DeferredRegister<PoiType> JOB_SITES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, "skybloom");
    private static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, "skybloom");

    private static final DeferredHolder<PoiType, PoiType> JOB_SITE = JOB_SITES.register(Pyrotechnician.ID,
            () -> new PoiType(Set.copyOf(SkybloomItems.TABLE.get().getStateDefinition().getPossibleStates()), 1, 1));
    static final DeferredHolder<VillagerProfession, VillagerProfession> PYROTECHNICIAN = PROFESSIONS.register(Pyrotechnician.ID,
            () -> new VillagerProfession(Pyrotechnician.ID, site -> site.is(JOB_SITE.getKey()), site -> site.is(JOB_SITE.getKey()),
                    ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER));

    private SkybloomVillagers() {}

    static void register(IEventBus modEventBus) {
        JOB_SITES.register(modEventBus);
        PROFESSIONS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(VillagerTradesEvent.class, event -> {
            if (event.getType() != PYROTECHNICIAN.get()) return;
            for (Pyrotechnician.Offer offer : Pyrotechnician.OFFERS)
                event.getTrades().get(offer.level()).add((villager, random) -> trade(offer, offer.pick(random::nextInt)));
        });
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, event -> build(event.getServer().registryAccess()));
    }

    static MerchantOffer trade(Pyrotechnician.Offer offer, Pyrotechnician.Trade trade) {
        return new MerchantOffer(new ItemCost(item(trade.pays()), trade.pays().count()), stack(trade.gets()),
                offer.uses(), offer.xp(), Pyrotechnician.PRICE_MULTIPLIER);
    }

    private static Item item(Pyrotechnician.Goods goods) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(goods.item()));
    }

    static ItemStack stack(Pyrotechnician.Goods goods) {
        Item item = item(goods);
        ItemStack stack = goods.design() instanceof Rocket rocket && item == SkybloomItems.ROCKET.get()
                ? SkybloomItems.rocket(rocket, goods.count()) : new ItemStack(item, goods.count());
        if (goods.design() instanceof Star star) stack.set(SkybloomItems.STAR_DESIGN.get(), star);
        if (goods.design() instanceof Rocket rocket) stack.set(SkybloomItems.ROCKET_DESIGN.get(), rocket);
        if (goods.design() instanceof Cake cake) stack.set(SkybloomCakes.CAKE_DESIGN.get(), cake);
        if (goods.design() == Showcase.FINALE) stack.set(DataComponents.ITEM_NAME, Component.translatable("item.skybloom.rocket.finale"));
        return stack;
    }

    /** Adds the workshops to the villages of the world that is about to start. */
    static void build(RegistryAccess registries) {
        var pools = registries.registryOrThrow(Registries.TEMPLATE_POOL);
        var processors = registries.registryOrThrow(Registries.PROCESSOR_LIST);
        for (Workshop.Place place : Workshop.PLACES) {
            var pool = pools.getOptional(ResourceLocation.parse(place.pool()));
            var processor = processors.getHolder(ResourceKey.create(Registries.PROCESSOR_LIST, ResourceLocation.parse(place.processors())));
            // A data pack may have removed either.
            if (pool.isEmpty() || processor.isEmpty()) continue;
            try {
                HousePools.add(pool.get(), StructurePoolElement.legacy(place.template(), processor.get())
                        .apply(StructureTemplatePool.Projection.RIGID), Workshop.WEIGHT);
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.warn("Skybloom: no workshops in {}", place.pool(), e);
            }
        }
    }
}

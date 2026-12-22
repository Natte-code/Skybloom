package dev.skybloom.fabric;

import dev.skybloom.PatternJournal;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;

final class PatternSources {
    static void register() {
        LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
            int id = PatternJournal.treasure(key.getValue().toString());
            if (id >= 0 && source.isBuiltin()) {
                builder.pool(LootPool.builder().conditionally(RandomChanceLootCondition.builder(PatternJournal.CHANCE))
                    .with(ItemEntry.builder(SkybloomItems.PATTERNS.get(id))));
            }
        });
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.CARTOGRAPHER, 2, offers ->
            offers.add((seller, random) -> {
                var ids = PatternJournal.TRADES;
                int id = ids.get(random.nextInt(ids.size()));
                return new TradeOffer(new TradedItem(Items.EMERALD, PatternJournal.TRADE_COST),
                    new ItemStack(SkybloomItems.PATTERNS.get(id)), 3, 10, 0.05f);
            }));
    }
}

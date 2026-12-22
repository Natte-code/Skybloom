package dev.skybloom.neoforge;

import dev.skybloom.PatternJournal;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

final class PatternSources {
    static void register() {
        NeoForge.EVENT_BUS.addListener(LootTableLoadEvent.class, event -> {
            int id = PatternJournal.treasure(event.getName().toString());
            if (id >= 0) {
                event.getTable().addPool(LootPool.lootPool().name("skybloom_pattern")
                    .when(LootItemRandomChanceCondition.randomChance(PatternJournal.CHANCE))
                    .add(LootItem.lootTableItem(SkybloomItems.PATTERNS.get(id).get())).build());
            }
        });
        NeoForge.EVENT_BUS.addListener(VillagerTradesEvent.class, event -> {
            if (event.getType() != VillagerProfession.CARTOGRAPHER) return;
            event.getTrades().get(2).add((seller, random) -> {
                var ids = PatternJournal.TRADES;
                int id = ids.get(random.nextInt(ids.size()));
                return new MerchantOffer(new ItemCost(Items.EMERALD, PatternJournal.TRADE_COST),
                    new ItemStack(SkybloomItems.PATTERNS.get(id).get()), 3, 10, 0.05f);
            });
        });
    }
}

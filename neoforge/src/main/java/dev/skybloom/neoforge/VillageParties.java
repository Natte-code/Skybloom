package dev.skybloom.neoforge;

import dev.skybloom.Rocket;
import dev.skybloom.VillageParty;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** The villagers' side of {@link VillageParty}: who is there, where they go and that nothing happens to them. */
public final class VillageParties {
    private static final int EVERY = 10, NEAR = 6;
    private static Shows shows;

    private VillageParties() {}

    static void register(Shows library) {
        shows = library;
    }

    private static List<Villager> villagers(ServerLevel level, BlockPos bell) {
        return level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(VillageParty.RANGE), LivingEntity::isAlive);
    }

    /** Of the best pyrotechnician around, or 0. */
    private static int skill(ServerLevel level, BlockPos around) {
        return villagers(level, around).stream().filter(v -> !v.isBaby() && v.getVillagerData().getProfession() == SkybloomVillagers.PYROTECHNICIAN.get())
                .mapToInt(v -> v.getVillagerData().getLevel()).max().orElse(0);
    }

    /** A player rang this bell. */
    public static void ring(ServerLevel level, BlockPos bell, Player player) {
        if (level.isRaided(bell)) return;
        int skill = skill(level, bell);
        if (skill == 0) return;
        int roof = bell.getY() + 1;
        for (int x = -VillageParty.STAGE; x <= VillageParty.STAGE; x += 2) {
            for (int z = -VillageParty.STAGE; z <= VillageParty.STAGE; z += 2) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bell.getX() + x, bell.getZ() + z);
                if (x == 0 && z == 0 && top > bell.getY() + VillageParty.HIGHEST_ROOF) return;
                roof = Math.max(roof, Math.min(top + 1, bell.getY() + VillageParty.HIGHEST_ROOF));
            }
        }
        VillageParty.Reply reply = shows.library().ringBell(level.dimension().location().toString(), bell.getX(), bell.getY(), bell.getZ(),
                level.getDayTime(), skill, roof, player.getYRot());
        if (reply.answer() == VillageParty.Answer.SILENT) return;
        player.displayClientMessage(Component.translatable(reply.answer().key(), reply.days()), true);
        if (reply.answer() != VillageParty.Answer.STARTED) return;
        for (ServerPlayer guest : level.getPlayers(p -> p.distanceToSqr(bell.getCenter()) <= VillageParty.RANGE * VillageParty.RANGE)) {
            Skybloom.grant(level.getServer(), guest, "village_party");
        }
    }

    static void tick(MinecraftServer server) {
        boolean lead = server.getTickCount() % EVERY == 0;
        for (VillageParty.Bell at : shows.library().celebrating()) {
            BlockPos bell = new BlockPos(at.x(), at.y(), at.z());
            ServerLevel level = shows.level(at.dimension());
            if (level != null && level.isPositionEntityTicking(bell)) villagers(level, bell).forEach(villager -> celebrate(level, villager, bell, lead));
        }
    }

    private static void celebrate(ServerLevel level, Villager villager, BlockPos bell, boolean lead) {
        // It is night, and they are only outside because of us.
        if (lead) villager.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6 * EVERY, 4, false, false, false));
        if (villager.isSleeping()) villager.stopSleeping();
        if (villager.isTrading()) return;
        var brain = villager.getBrain();
        // A bell otherwise sends them home to hide. So does the hour, once a second, which is why this is done every tick.
        brain.eraseMemory(MemoryModuleType.HEARD_BELL_TIME);
        brain.setActiveActivityIfPossible(Activity.IDLE);
        if (!lead) return;
        if (villager.distanceToSqr(bell.getCenter()) > NEAR * NEAR) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(bell, 0.6f, NEAR - 2));
            return;
        }
        brain.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(villager.blockPosition().above(30)));
        if (villager.getRandom().nextInt(8) == 0) {
            villager.playCelebrateSound();
            level.broadcastEntityEvent(villager, EntityEvent.VILLAGER_HAPPY);
            villager.getJumpControl().jump();
        }
    }

    /** After a raid is won vanilla's villagers throw rockets. With a pyrotechnician among them they are better ones. */
    static void victory(ServerLevel level, FireworkRocketEntity rocket) {
        if (rocket.tickCount != 0 || !(rocket.getOwner() instanceof Villager villager) || !rocket.getItem().is(Items.FIREWORK_ROCKET)) return;
        int skill = skill(level, villager.blockPosition());
        if (skill == 0) return;
        Rocket design = VillageParty.victory(skill, villager.getRandom()::nextInt);
        CompoundTag nbt = new CompoundTag();
        rocket.addAdditionalSaveData(nbt);
        nbt.put("FireworksItem", SkybloomItems.rocket(design, 1).save(level.registryAccess()));
        rocket.readAdditionalSaveData(nbt);
        Shows.makeHarmless(rocket);
    }
}

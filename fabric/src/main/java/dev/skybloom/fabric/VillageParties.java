package dev.skybloom.fabric;

import dev.skybloom.Rocket;
import dev.skybloom.VillageParty;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.ai.brain.Activity;
import net.minecraft.entity.ai.brain.BlockPosLookTarget;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Heightmap;

import java.util.List;

/** The villagers' side of {@link VillageParty}: who is there, where they go and that nothing happens to them. */
public final class VillageParties {
    private static final int EVERY = 10, NEAR = 6;
    private static Shows shows;

    private VillageParties() {}

    static void register(Shows library) {
        shows = library;
    }

    private static List<VillagerEntity> villagers(ServerWorld world, BlockPos bell) {
        return world.getEntitiesByClass(VillagerEntity.class, new Box(bell).expand(VillageParty.RANGE), VillagerEntity::isAlive);
    }

    /** Of the best pyrotechnician around, or 0. */
    private static int level(ServerWorld world, BlockPos around) {
        return villagers(world, around).stream().filter(v -> !v.isBaby() && v.getVillagerData().getProfession() == SkybloomVillagers.PYROTECHNICIAN)
            .mapToInt(v -> v.getVillagerData().getLevel()).max().orElse(0);
    }

    /** A player rang this bell. */
    public static void ring(ServerWorld world, BlockPos bell, PlayerEntity player) {
        if (world.hasRaidAt(bell)) return;
        int level = level(world, bell);
        if (level == 0) return;
        int roof = bell.getY() + 1;
        for (int x = -VillageParty.STAGE; x <= VillageParty.STAGE; x += 2) {
            for (int z = -VillageParty.STAGE; z <= VillageParty.STAGE; z += 2) {
                int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, bell.getX() + x, bell.getZ() + z);
                if (x == 0 && z == 0 && top > bell.getY() + VillageParty.HIGHEST_ROOF) return;
                roof = Math.max(roof, Math.min(top + 1, bell.getY() + VillageParty.HIGHEST_ROOF));
            }
        }
        VillageParty.Reply reply = shows.library().ringBell(world.getRegistryKey().getValue().toString(), bell.getX(), bell.getY(), bell.getZ(),
            world.getTimeOfDay(), level, roof, player.getYaw());
        if (reply.answer() == VillageParty.Answer.SILENT) return;
        player.sendMessage(Text.translatable(reply.answer().key(), reply.days()), true);
        if (reply.answer() != VillageParty.Answer.STARTED) return;
        for (ServerPlayerEntity guest : world.getPlayers(p -> p.squaredDistanceTo(bell.toCenterPos()) <= VillageParty.RANGE * VillageParty.RANGE)) {
            Skybloom.grant(world.getServer(), guest, "village_party");
        }
    }

    static void tick(net.minecraft.server.MinecraftServer server) {
        boolean lead = server.getTicks() % EVERY == 0;
        for (VillageParty.Bell at : shows.library().celebrating()) {
            BlockPos bell = new BlockPos(at.x(), at.y(), at.z());
            ServerWorld world = shows.world(at.dimension());
            if (world != null && world.shouldTickEntity(bell)) villagers(world, bell).forEach(villager -> celebrate(world, villager, bell, lead));
        }
    }

    private static void celebrate(ServerWorld world, VillagerEntity villager, BlockPos bell, boolean lead) {
        // It is night, and they are only outside because of us.
        if (lead) villager.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 6 * EVERY, 4, false, false, false));
        if (villager.isSleeping()) villager.wakeUp();
        if (villager.hasCustomer()) return;
        var brain = villager.getBrain();
        // A bell otherwise sends them home to hide. So does the hour, once a second, which is why this is done every tick.
        brain.forget(MemoryModuleType.HEARD_BELL_TIME);
        brain.doExclusively(Activity.IDLE);
        if (!lead) return;
        if (villager.squaredDistanceTo(bell.toCenterPos()) > NEAR * NEAR) {
            brain.remember(MemoryModuleType.WALK_TARGET, new WalkTarget(bell, 0.6f, NEAR - 2));
            return;
        }
        brain.remember(MemoryModuleType.LOOK_TARGET, new BlockPosLookTarget(villager.getBlockPos().up(30)));
        if (villager.getRandom().nextInt(8) == 0) {
            villager.playCelebrateSound();
            world.sendEntityStatus(villager, EntityStatuses.ADD_VILLAGER_HAPPY_PARTICLES);
            villager.getJumpControl().setActive();
        }
    }

    /** After a raid is won vanilla's villagers throw rockets. With a pyrotechnician among them they are better ones. */
    static void victory(ServerWorld world, FireworkRocketEntity rocket) {
        if (rocket.age != 0 || !(rocket.getOwner() instanceof VillagerEntity villager) || !rocket.getStack().isOf(Items.FIREWORK_ROCKET)) return;
        int level = level(world, villager.getBlockPos());
        if (level == 0) return;
        Rocket design = VillageParty.victory(level, villager.getRandom()::nextInt);
        NbtCompound nbt = new NbtCompound();
        rocket.writeCustomDataToNbt(nbt);
        nbt.put("FireworksItem", SkybloomItems.rocket(design, 1).encode(world.getRegistryManager()));
        rocket.readCustomDataFromNbt(nbt);
        Shows.makeHarmless(rocket);
    }
}

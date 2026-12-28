package com.jason.musecompanion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class DianaEntity extends PathfinderMob {
    private UUID owner;
    private boolean following = true;

    public DianaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    public void setOwner(UUID owner) { this.owner = owner; }
    public void setFollowing(boolean following) { this.following = following; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || owner == null || !following) return;
        Player player = level().getPlayerByUUID(owner);
        if (player == null) return;
        double distance = distanceTo(player);
        if (distance > 24) {
            teleportTo(player.getX() + 2, player.getY(), player.getZ() + 2);
        } else if (distance > 3) {
            getNavigation().moveTo(player, 1.1D);
        } else {
            getNavigation().stop();
            getLookControl().setLookAt(player, 30.0F, 30.0F);
        }
    }

    public static DianaEntity findFor(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(DianaEntity.class,
                        player.getBoundingBox().inflate(128))
                .stream()
                .filter(d -> player.getUUID().equals(d.owner))
                .findFirst().orElse(null);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Following", following);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        following = tag.getBoolean("Following");
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }
}

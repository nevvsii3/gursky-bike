package dev.gursky.bike.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import dev.gursky.bike.entity.BikeEntity;

/**
 * Server-authoritative item that places a bike in front of its user.
 */
public final class BikeSpawnItem extends Item {
    private final net.minecraft.world.entity.EntityType<BikeEntity> bikeType;

    public BikeSpawnItem(Properties properties,
                         net.minecraft.world.entity.EntityType<BikeEntity> bikeType) {
        super(properties);
        this.bikeType = bikeType;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            // Consume the client-side use so the server receives the item-use packet.
            return InteractionResult.SUCCESS;
        }

        Vec3 look = player.getLookAngle();
        double spawnX = player.getX() + look.x * 1.6D;
        double spawnZ = player.getZ() + look.z * 1.6D;
        BlockPos feet = BlockPos.containing(spawnX, player.getY(), spawnZ);
        var supportShape = level.getBlockState(feet).getCollisionShape(level, feet);
        // Use the actual top of the support shape. Full-block-only placement
        // made bikes float half a block above slabs and other partial blocks.
        double spawnY = feet.getY() + (supportShape.isEmpty()
                ? 0.0D
                : supportShape.max(net.minecraft.core.Direction.Axis.Y));

        BikeEntity bike = bikeType.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (bike == null) {
            return InteractionResult.FAIL;
        }

        bike.setPos(spawnX, spawnY, spawnZ);
        bike.setYRot(player.getYRot());
        if (!level.noCollision(bike) || !level.addFreshEntity(bike)) {
            return InteractionResult.FAIL;
        }

        if (!player.getAbilities().instabuild) {
            player.getItemInHand(hand).shrink(1);
        }

        return InteractionResult.SUCCESS;
    }
}

package io.papermc.paper.util;

import ca.spottedleaf.moonrise.patches.collisions.CollisionUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Port of the "optimizedFastEntityMovement" rule of Carpet TIS Addition
 * (https://github.com/TISUnion/Carpet-TIS-Addition, LGPL-3.0, (C) Fallen_Breath and contributors)
 * to Paper's Moonrise collision code.
 *
 * Instead of querying all block collisions inside the huge box that spans the whole (fast, diagonal)
 * movement, the blocks are queried once per axis, only in the thin box swept along that axis.
 * Axis order matches CollisionUtil#performCollisions (y, then the smaller of x/z, then x, then z).
 */
public final class OptimizedFastEntityMovement {
    private static final double THRESHOLD = 10.0D;
    private static final double THRESHOLD_SQR = THRESHOLD * THRESHOLD;
    // overhead due to search box expansion for possible >1m oversized blocks
    private static final double OVERSIZED_OVERHEAD_FACTOR = 12.0D;

    private OptimizedFastEntityMovement() {
    }

    public static boolean checkMovement(final Vec3 movement) {
        final double ax = Math.abs(movement.x);
        final double ay = Math.abs(movement.y);
        final double az = Math.abs(movement.z);
        return movement.lengthSqr() >= THRESHOLD_SQR && ax * ay * az > (ax + ay + az) * OVERSIZED_OVERHEAD_FACTOR;
    }

    /**
     * @param vanillaSearchBox the box that would normally be queried (current box expanded towards movement)
     * @param entityAABBs      already collected entity (hard) collisions
     */
    public static Vec3 collide(final Level level, final Entity entity, final Vec3 movement, final AABB currentBox,
                               final AABB vanillaSearchBox, final List<AABB> entityAABBs) {
        double x = movement.x;
        double y = movement.y;
        double z = movement.z;
        AABB box = currentBox;

        if (y != 0.0D) {
            y = axis(level, entity, 1, y, box, vanillaSearchBox, entityAABBs);
            if (y != 0.0D) {
                box = CollisionUtil.offsetY(box, y);
            }
        }

        final boolean xSmaller = Math.abs(x) < Math.abs(z);

        if (xSmaller && z != 0.0D) {
            z = axis(level, entity, 2, z, box, vanillaSearchBox, entityAABBs);
            if (z != 0.0D) {
                box = CollisionUtil.offsetZ(box, z);
            }
        }

        if (x != 0.0D) {
            x = axis(level, entity, 0, x, box, vanillaSearchBox, entityAABBs);
            if (!xSmaller && x != 0.0D) {
                box = CollisionUtil.offsetX(box, x);
            }
        }

        if (!xSmaller && z != 0.0D) {
            z = axis(level, entity, 2, z, box, vanillaSearchBox, entityAABBs);
        }

        return new Vec3(x, y, z);
    }

    private static double axis(final Level level, final Entity entity, final int axis, final double move,
                               final AABB box, final AABB vanillaSearchBox, final List<AABB> entityAABBs) {
        final Vec3 axisMove = switch (axis) {
            case 0 -> new Vec3(move, 0.0D, 0.0D);
            case 1 -> new Vec3(0.0D, move, 0.0D);
            default -> new Vec3(0.0D, 0.0D, move);
        };

        // inflate so oversized (>1m) blocks that are inside the vanilla search box are not missed
        final AABB searchBox = box.expandTowards(axisMove).inflate(1.0D, 1.0D, 1.0D).intersect(vanillaSearchBox);

        final List<VoxelShape> voxels = new ArrayList<>();
        final List<AABB> aabbs = new ArrayList<>(entityAABBs);
        CollisionUtil.getCollisionsForBlocksOrWorldBorder(
            level, entity, searchBox, voxels, aabbs, CollisionUtil.COLLISION_FLAG_CHECK_BORDER, null
        );

        final Vec3 result = CollisionUtil.performCollisions(axisMove, box, voxels, aabbs);
        return switch (axis) {
            case 0 -> result.x;
            case 1 -> result.y;
            default -> result.z;
        };
    }
}

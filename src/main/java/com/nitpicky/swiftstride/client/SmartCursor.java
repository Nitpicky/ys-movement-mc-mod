package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Picks the block you break or place in the action camera.
 *
 * <p>The block under the crosshair always wins when it is in reach and the eyes can see it
 * (vanilla's pick already finds it, since the pick aims from the eyes at the crosshair point).
 * Only when that finds nothing does the cursor mode step in:
 * <ul>
 *   <li>SNAP: the exposed block in reach closest to the crosshair, within the snap angle.</li>
 *   <li>SMART: a line from the eyes toward the crosshair point. Breaking takes the first block on
 *       it; placing takes the last free spot on it that touches a block, so bridges and stairs
 *       build out toward where you look.</li>
 * </ul>
 */
public final class SmartCursor {
    private SmartCursor() {}

    private static final double STEP = 0.1;

    public static void refine(float pt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || !ActionCamera.isDecoupled()) return;
        if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS) return;
        ClientConfig.CursorMode mode = ClientConfig.CURSOR_MODE.get();
        if (mode == ClientConfig.CursorMode.CROSSHAIR) return;

        double reach = player.blockInteractionRange();
        Vec3 eye = player.getEyePosition(pt);
        boolean placing = player.getMainHandItem().getItem() instanceof BlockItem;
        BlockHitResult result = mode == ClientConfig.CursorMode.SNAP
                ? snap(level, eye, reach)
                : smart(level, player, eye, reach, placing);
        if (result != null) mc.hitResult = result;
    }

    // ------------------------------------------------------------------ SNAP

    private static BlockHitResult snap(Level level, Vec3 eye, double reach) {
        Vec3 origin = ActionCamera.aimOrigin(), dir = ActionCamera.aimDir();
        double best = Math.toRadians(ClientConfig.SNAP_ANGLE.get());
        BlockPos bestPos = null;
        int r = (int) Math.ceil(reach) + 1;
        BlockPos base = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-r, -r, -r), base.offset(r, r, r))) {
            BlockState state = level.getBlockState(pos);
            if (!breakable(state) || !exposed(level, pos)) continue;
            if (distanceToBlock(eye, pos) > reach) continue;
            Vec3 to = Vec3.atCenterOf(pos).subtract(origin).normalize();
            double a = Math.acos(Math.min(1.0, to.dot(dir)));
            if (a < best) {
                best = a;
                bestPos = pos.immutable();
            }
        }
        if (bestPos == null) return null;
        // the open face that looks most toward the camera
        Direction face = null;
        double faceScore = -2;
        for (Direction d : Direction.values()) {
            if (!free(level, bestPos.relative(d))) continue;
            double s = -(d.getStepX() * dir.x + d.getStepY() * dir.y + d.getStepZ() * dir.z);
            if (s > faceScore) {
                faceScore = s;
                face = d;
            }
        }
        if (face == null) face = Direction.getNearest(-dir.x, -dir.y, -dir.z);
        return hitOn(bestPos, face);
    }

    // ------------------------------------------------------------------ SMART

    private static BlockHitResult smart(Level level, LocalPlayer player, Vec3 eye, double reach, boolean placing) {
        Vec3 to = ActionCamera.aimPoint().subtract(eye);
        double len = Math.min(reach, to.length());
        if (len < 1.0E-3) return null;
        Vec3 dir = to.normalize();
        Vec3 right = dir.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-6) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(dir).normalize();
        double w = ClientConfig.SMART_WIDTH.get();
        Vec3[] offsets = {right.scale(w), right.scale(-w), up.scale(w), up.scale(-w)};
        Direction toward = Direction.getNearest(-dir.x, -dir.y, -dir.z);

        BlockPos lastFree = null;
        BlockPos lastChecked = null;
        int steps = (int) Math.ceil(len / STEP);
        for (int i = 1; i <= steps; i++) {
            Vec3 p = eye.add(dir.scale(i * STEP));
            BlockPos pos = BlockPos.containing(p);
            if (!pos.equals(lastChecked)) {
                lastChecked = pos;
                BlockState state = level.getBlockState(pos);
                if (breakable(state)) {
                    // the line runs into a block: break it, or place against it
                    return placing ? placeAt(level, player, lastFree, pos, toward) : hitOn(pos, toward);
                }
                if (placing && canPlaceIn(level, player, pos) && touchesSolid(level, pos)) lastFree = pos.immutable();
            }
            if (!placing) {
                for (Vec3 o : offsets) {
                    BlockPos side = BlockPos.containing(p.add(o));
                    if (breakable(level.getBlockState(side)) && distanceToBlock(eye, side) <= reach) {
                        return hitOn(side, Direction.getNearest(-dir.x, -dir.y, -dir.z));
                    }
                }
            }
        }
        return placing ? placeAt(level, player, lastFree, null, toward) : null;
    }

    /** A hit that makes vanilla place a block in {@code cell}: on the face of a solid neighbour that faces it. */
    private static BlockHitResult placeAt(Level level, LocalPlayer player, BlockPos cell, BlockPos blockedBy, Direction toward) {
        if (cell == null) {
            // nothing free on the line before the block it ran into: place on that block's near face
            if (blockedBy == null) return null;
            BlockPos out = blockedBy.relative(toward);
            return canPlaceIn(level, player, out) ? hitOn(blockedBy, toward) : null;
        }
        // prefer the block below (stairs and bridges stand on things), then the sides, then above
        Direction[] order = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP};
        for (Direction d : order) {
            BlockPos n = cell.relative(d);
            if (solid(level, n)) return hitOn(n, d.getOpposite());
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    private static BlockHitResult hitOn(BlockPos pos, Direction face) {
        Vec3 loc = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        return new BlockHitResult(loc, face, pos, false);
    }

    private static boolean breakable(BlockState state) {
        return !state.isAir() && !(state.getBlock() instanceof LiquidBlock);
    }

    private static boolean solid(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return breakable(s) && !s.canBeReplaced();
    }

    private static boolean free(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() || s.canBeReplaced();
    }

    private static boolean canPlaceIn(Level level, LocalPlayer player, BlockPos pos) {
        return free(level, pos) && !player.getBoundingBox().intersects(new AABB(pos));
    }

    private static boolean exposed(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) if (free(level, pos.relative(d))) return true;
        return false;
    }

    private static boolean touchesSolid(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) if (solid(level, pos.relative(d))) return true;
        return false;
    }

    private static double distanceToBlock(Vec3 p, BlockPos pos) {
        double dx = Math.max(Math.max(pos.getX() - p.x, 0), p.x - (pos.getX() + 1));
        double dy = Math.max(Math.max(pos.getY() - p.y, 0), p.y - (pos.getY() + 1));
        double dz = Math.max(Math.max(pos.getZ() - p.z, 0), p.z - (pos.getZ() + 1));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}

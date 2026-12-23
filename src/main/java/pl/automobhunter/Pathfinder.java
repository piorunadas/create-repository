package pl.automobhunter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.*;

/** A* po blokach: chodzenie, skok o 1 blok, zejscie do 3 blokow, plywanie. */
public final class Pathfinder {
    private static final int MAX_EXPANSIONS = 20000;

    private record Node(BlockPos pos, Node parent, double cost, double score) {}

    private Pathfinder() {}

    private static boolean water = true;

    /** Zwraca droge do celu lub do najblizszego osiagalnego punktu (moze byc pusta). */
    public static List<BlockPos> find(Level level, BlockPos start, BlockPos goal, boolean allowWater) {
        water = allowWater;
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<BlockPos, Double> best = new HashMap<>();
        Node first = new Node(start, null, 0, heuristic(start, goal));
        open.add(first);
        best.put(start, 0.0);
        Node closest = first;
        int expanded = 0;

        while (!open.isEmpty() && expanded++ < MAX_EXPANSIONS) {
            Node current = open.poll();
            if (current.cost() > best.get(current.pos())) continue;
            if (heuristic(current.pos(), goal) < heuristic(closest.pos(), goal)) closest = current;
            if (heuristic(current.pos(), goal) <= 1.5) {
                closest = current;
                break;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    BlockPos next = step(level, current.pos(), dx, dz);
                    if (next == null) continue;
                    double cost = current.cost() + (dx != 0 && dz != 0 ? 1.414 : 1.0)
                            + Math.abs(next.getY() - current.pos().getY()) * 0.5;
                    if (cost < best.getOrDefault(next, Double.MAX_VALUE)) {
                        best.put(next, cost);
                        open.add(new Node(next, current, cost, cost + heuristic(next, goal)));
                    }
                }
            }
        }

        LinkedList<BlockPos> path = new LinkedList<>();
        for (Node n = closest; n.parent() != null; n = n.parent()) path.addFirst(n.pos());
        return path;
    }

    private static double heuristic(BlockPos a, BlockPos b) {
        return Math.sqrt(a.distSqr(b));
    }

    private static BlockPos step(Level level, BlockPos from, int dx, int dz) {
        BlockPos side = from.offset(dx, 0, dz);
        if (dx != 0 && dz != 0) {
            // po skosie tylko na tym samym poziomie i bez scinania rogow
            return standable(level, side)
                    && standable(level, from.offset(dx, 0, 0))
                    && standable(level, from.offset(0, 0, dz)) ? side : null;
        }
        if (standable(level, side)) return side;
        BlockPos up = side.above();
        if (passable(level, from.above(2)) && standable(level, up)) return up;
        if (!passable(level, side) || !passable(level, side.above())) return null;
        for (int drop = 1; drop <= 3; drop++) {
            BlockPos down = side.below(drop);
            if (standable(level, down)) return down;
            if (!passable(level, down)) return null;
        }
        return null;
    }

    private static boolean standable(Level level, BlockPos pos) {
        if (dangerous(level.getBlockState(pos)) || dangerous(level.getBlockState(pos.below()))) return false;
        if (!water && (level.getFluidState(pos).is(FluidTags.WATER)
                || level.getFluidState(pos.below()).is(FluidTags.WATER))) return false;
        VoxelShape feet = level.getBlockState(pos).getCollisionShape(level, pos);
        boolean lowBlock = !feet.isEmpty() && feet.max(Direction.Axis.Y) <= 0.5;
        if (!feet.isEmpty() && !lowBlock) return false;
        if (!passable(level, pos.above())) return false;
        if (lowBlock || level.getFluidState(pos).is(FluidTags.WATER)) return true;
        VoxelShape floor = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
        return !floor.isEmpty() && floor.max(Direction.Axis.Y) <= 1.0;
    }

    private static boolean passable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!water && state.getFluidState().is(FluidTags.WATER)) return false;
        return !dangerous(state) && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean dangerous(BlockState s) {
        return s.getFluidState().is(FluidTags.LAVA) || s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES)
                || s.is(Blocks.CACTUS) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.COBWEB);
    }
}

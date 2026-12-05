package com.zionic.core.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Declarative O(1)-cached multiblock validator. Instead of scanning thousands of blocks every tick,
 * controllers validate on demand or at coarse intervals and cache matched positions.
 */
public final class SpatialMultiblockEngine {
    public record Rule(BlockPos relativeOffset, Predicate<BlockState> matcher, boolean optional) {}

    private final List<Rule> rules;

    private SpatialMultiblockEngine(List<Rule> rules) {
        this.rules = Collections.unmodifiableList(rules);
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean validate(Level level, BlockPos origin) {
        for (Rule r : rules) {
            BlockState state = level.getBlockState(origin.offset(r.relativeOffset()));
            if (!r.matcher().test(state)) {
                if (!r.optional()) return false;
            }
        }
        return true;
    }

    public List<BlockPos> findMatchingPositions(Level level, BlockPos origin) {
        List<BlockPos> found = new ArrayList<>();
        for (Rule r : rules) {
            BlockPos target = origin.offset(r.relativeOffset());
            if (r.matcher().test(level.getBlockState(target))) {
                found.add(target.immutable());
            }
        }
        return found;
    }

    public static final class Builder {
        private final List<Rule> list = new ArrayList<>();

        public Builder require(int dx, int dy, int dz, Predicate<BlockState> predicate) {
            list.add(new Rule(new BlockPos(dx, dy, dz), predicate, false));
            return this;
        }

        public Builder optional(int dx, int dy, int dz, Predicate<BlockState> predicate) {
            list.add(new Rule(new BlockPos(dx, dy, dz), predicate, true));
            return this;
        }

        public SpatialMultiblockEngine build() {
            return new SpatialMultiblockEngine(list);
        }
    }
}

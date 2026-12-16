package io.github.connerkward.foundervillager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

/** The starter camp a founder sets down: campfire, a bed, a barrel, a workstation, the settlement bell and a lantern post. All vanilla blocks. */
final class Camp {
    private Camp() {}

    /** Places the camp with its campfire at {@code pos} (the ground block's top). Only air and plants are replaced. */
    static void place(ServerLevel level, BlockPos pos, int beds) {
        set(level, pos, Blocks.CAMPFIRE.defaultBlockState());
        // beds side by side east of the fire, each sleeping along x: one for the founder, one per villager settler
        for (int i = 0; i < beds; i++) {
            BlockPos foot = pos.east(2).south(i), head = foot.east();
            set(level, foot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.FOOT));
            set(level, head, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.HEAD));
        }
        set(level, pos.west(2), Blocks.BARREL.defaultBlockState());
        set(level, pos.north(2), Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.FACING, Direction.NORTH)
                .setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
        set(level, pos.west(2).north(), Blocks.COMPOSTER.defaultBlockState()); // the camp's workstation: a villager job block (farmer)
        BlockPos post = pos.west(2).south(2);
        set(level, post, Blocks.OAK_FENCE.defaultBlockState());
        set(level, post.above(), Blocks.OAK_FENCE.defaultBlockState());
        set(level, post.above(2), Blocks.LANTERN.defaultBlockState());
    }

    private static void set(ServerLevel level, BlockPos p, BlockState s) {
        BlockState cur = level.getBlockState(p);
        if (!(cur.isAir() || cur.canBeReplaced())) return;
        BlockPos below = p.below();
        if (!level.getBlockState(below).isSolid()) level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2); // the site may be uneven by a block
        level.setBlock(p, s, 2);
    }
}

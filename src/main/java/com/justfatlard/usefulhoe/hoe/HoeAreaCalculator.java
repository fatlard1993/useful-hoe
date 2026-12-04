package com.justfatlard.usefulhoe.hoe;

import com.justfatlard.usefulhoe.config.ModConfig;
import com.justfatlard.usefulhoe.enchantment.ModEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Calculates the affected block area for hoe actions.
 *
 * Positioning: target block sits at bottom-center of the area (closest to player).
 * Width is centered left/right of facing. Depth extends forward.
 * Slope tolerance: +1/-1 Y from target, preferring actionable blocks.
 * Area size comes from config via Reach enchantment level.
 */
public final class HoeAreaCalculator {

	private HoeAreaCalculator() {}

	public static List<BlockPos> calculateArea(BlockPos target, Player player, ItemStack stack, Level world) {
		int reachLevel = ModEnchantments.getReachLevel(world, stack);
		int[] area = ModConfig.get().getReachArea(reachLevel);

		Direction facing = player.getDirection();
		return calculateAreaWithSlopes(target, area[0], area[1], facing, world);
	}

	/**
	 * Calculates area with slope tolerance (+1/-1 Y per position).
	 * For even widths, the extra column is biased toward the player's left.
	 */
	public static List<BlockPos> calculateAreaWithSlopes(BlockPos target, int width, int depth, Direction facing, Level world) {
		List<BlockPos> positions = new ArrayList<>();

		int halfWidth = width / 2;
		int baseY = target.getY();
		Direction rightDir = facing.getClockWise();

		for (int w = -halfWidth; w <= halfWidth; w++) {
			if (width % 2 == 0 && w == halfWidth) continue;

			for (int d = 0; d < depth; d++) {
				int offsetX = rightDir.getStepX() * w + facing.getStepX() * d;
				int offsetZ = rightDir.getStepZ() * w + facing.getStepZ() * d;

				// A wide reach can run past what is loaded around the player; reading there
				// would load the chunk for a preview drawn every few ticks.
				if (!world.hasChunkAt(new BlockPos(target.getX() + offsetX, baseY, target.getZ() + offsetZ))) continue;

				BlockPos best = findFirstValidY(world, target.getX() + offsetX, baseY, target.getZ() + offsetZ);
				positions.add(best);
			}
		}

		return positions;
	}

	/** No world access, no slope handling. */
	public static List<BlockPos> calculateFlatArea(BlockPos target, int width, int depth, Direction facing) {
		List<BlockPos> positions = new ArrayList<>();

		int halfWidth = width / 2;
		Direction rightDir = facing.getClockWise();

		for (int w = -halfWidth; w <= halfWidth; w++) {
			if (width % 2 == 0 && w == halfWidth) continue;

			for (int d = 0; d < depth; d++) {
				int offsetX = rightDir.getStepX() * w + facing.getStepX() * d;
				int offsetZ = rightDir.getStepZ() * w + facing.getStepZ() * d;

				positions.add(target.offset(offsetX, 0, offsetZ));
			}
		}

		return positions;
	}

	private static BlockPos findFirstValidY(Level world, int x, int baseY, int z) {
		int[] yOffsets = {0, -1, 1};

		for (int yOffset : yOffsets) {
			BlockPos pos = new BlockPos(x, baseY + yOffset, z);
			if (isActionableBlock(world, pos)) {
				return pos;
			}
		}

		return new BlockPos(x, baseY, z);
	}

	private static boolean isActionableBlock(Level world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		Block block = state.getBlock();

		return state.is(BlockTags.DIRT) || block == Blocks.GRASS_BLOCK
			|| block instanceof FarmlandBlock || block == Blocks.SOUL_SAND
			|| block instanceof CropBlock || block instanceof SweetBerryBushBlock
			|| block == Blocks.SUGAR_CANE || block == Blocks.BAMBOO
			|| block == Blocks.CACTUS || block == Blocks.KELP_PLANT;
	}

	public static int[] getDimensions(ItemStack stack, Level world) {
		int reachLevel = ModEnchantments.getReachLevel(world, stack);
		return ModConfig.get().getReachArea(reachLevel);
	}
}

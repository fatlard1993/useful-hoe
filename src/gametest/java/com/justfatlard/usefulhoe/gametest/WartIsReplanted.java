package com.justfatlard.usefulhoe.gametest;

import com.justfatlard.usefulhoe.action.HarvestAction;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Ripe nether wart harvested with the hoe drops what it grew, less the one that goes back in the
 * soul sand. Seeds in the off hand that will not grow there are neither planted nor used up.
 */
public final class WartIsReplanted implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runOnServer(server -> {
				ServerPlayer player = world.getConnection().getServerPlayer();
				player.setGameMode(GameType.SURVIVAL);
				harvest(server.overworld(), player, player.blockPosition().offset(6, 3, 0), ItemStack.EMPTY);
				harvest(server.overworld(), player, player.blockPosition().offset(-6, 3, 0), new ItemStack(Items.WHEAT_SEEDS, 5));
			});
		}
	}

	private static void harvest(ServerLevel level, ServerPlayer player, BlockPos at, ItemStack offHand) {
		int seeds = offHand.getCount();
		String with = seeds == 0 ? "nothing in the off hand" : "wheat seeds in the off hand";
		level.setBlockAndUpdate(at.below(), Blocks.SOUL_SAND.defaultBlockState());
		level.setBlockAndUpdate(at, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
		check(HarvestAction.execute(level, at, player, offHand), "ripe wart could not be harvested with " + with);

		int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).stream()
			.map(ItemEntity::getItem).filter(stack -> stack.is(Items.NETHER_WART)).mapToInt(ItemStack::getCount).sum();
		check(dropped >= 1, "ripe wart harvested with " + with + " dropped no wart");
		BlockState left = level.getBlockState(at);
		check(left.is(Blocks.NETHER_WART) && left.getValue(NetherWartBlock.AGE) == 0, "harvested with " + with + " the wart was not replanted: " + left);
		check(offHand.getCount() == seeds, "wheat seeds were used up on soul sand");
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}
}

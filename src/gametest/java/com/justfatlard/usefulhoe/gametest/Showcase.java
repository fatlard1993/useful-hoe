package com.justfatlard.usefulhoe.gametest;

import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The picture for the readme and the mod page: a meadow with three square patches worked into it,
 * one click of the hoe each, left to right: tilled, sown, and ripe.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;
	/** Reach II's square, the size of the first patch a player is likely to work. */
	private static final int SIDE = 4;

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			Pictures.stage(context, server, Pictures.MORNING);
			// Farmland with nothing on it dries back to dirt on a random tick; held still for the frame.
			server.runCommand("gamerule random_tick_speed 0");

			BlockPos at = server.computeOnServer(s -> {
				BlockPos spawn = connection.getServerPlayer().blockPosition();
				BlockPos ground = Pictures.dryGround(s.overworld(), spawn.getX(), spawn.getZ(), 24);
				if (ground != null) Pictures.clearAround(s.overworld(), ground, 14, 10);
				return ground;
			});
			if (at == null) throw new AssertionError("no dry ground near spawn");
			int x = at.getX(), y = at.getY(), z = at.getZ();

			// One level of grass for the whole field and the camera's side of it.
			fill(server, x - 10, y - 2, z - 6, x + 10, y - 2, z + 12, "minecraft:dirt");
			fill(server, x - 10, y - 1, z - 6, x + 10, y - 1, z + 12, "minecraft:grass_block");
			fill(server, x - 10, y, z - 6, x + 10, y + 6, z + 12, "minecraft:air");

			String[] crops = {null, "minecraft:wheat[age=1]", "minecraft:wheat[age=7]"};
			for (int i = 0; i < 3; i++) {
				int left = x - 8 + i * (SIDE + 2);
				fill(server, left, y - 1, z - SIDE, left + SIDE - 1, y - 1, z - 1, "minecraft:farmland[moisture=7]");
				if (crops[i] != null) fill(server, left, y, z - SIDE, left + SIDE - 1, y, z - 1, crops[i]);
			}
			context.waitTicks(5);

			Vec3 target = new Vec3(x - 0.5, y, z - SIDE / 2.0);
			Pictures.look(server, new Vec3(x - 0.5, y + 3.5, z + 6.5), target);
			Pictures.shoot(context, connection, "hoe-patches");
		}
	}

	private static void fill(TestServerContext server, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
		server.runCommand("fill %d %d %d %d %d %d %s".formatted(x1, y1, z1, x2, y2, z2, block));
	}
}

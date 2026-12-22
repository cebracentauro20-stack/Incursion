package incursion;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

public class Incursion implements ModInitializer {
    private static int tick = 0, total = 0;   // total = 0: no hay incursión
    private static final int IMPACTO = 200;   // 10 segundos de choque

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(Progreso.ID, Progreso.CODEC);
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(
            CommandManager.literal("incursion").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("start")
                    .executes(c -> empezar(5))
                    .then(CommandManager.argument("minutos", IntegerArgumentType.integer(1, 60))
                        .executes(c -> empezar(IntegerArgumentType.getInteger(c, "minutos")))))
                .then(CommandManager.literal("stop").executes(c -> { total = 0; return 1; }))));
        ServerTickEvents.END_SERVER_TICK.register(this::alTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { total = 0; tick = 0; });
    }

    private static int empezar(int minutos) {
        tick = 0;
        total = minutos * 60 * 20;
        return 1;
    }

    private void alTick(MinecraftServer server) {
        if (total > 0) {
            tick++;
            if (tick > total) chocar(server.getOverworld());
            if (tick > total + IMPACTO) total = 0;
        }
        if (server.getTicks() % 5 == 0) {
            float p = total > 0 ? Math.min(1f, (float) tick / total) : 0f;
            for (ServerPlayerEntity j : server.getPlayerManager().getPlayerList())
                ServerPlayNetworking.send(j, new Progreso(p));
        }
    }

    private void chocar(ServerWorld w) {
        if (tick % 5 != 0) return;
        for (ServerPlayerEntity j : w.getPlayers()) {
            double ang = w.random.nextDouble() * Math.PI * 2;
            double dist = 10 + w.random.nextInt(40);
            int x = (int) (j.getX() + Math.cos(ang) * dist);
            int z = (int) (j.getZ() + Math.sin(ang) * dist);
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
            w.createExplosion(null, x, y, z, 6f, World.ExplosionSourceType.TNT);
            for (BlockPos pos : BlockPos.iterate(x - 2, y - 5, z - 2, x + 2, y - 3, z + 2))
                if (w.random.nextBoolean()) w.setBlockState(pos, Blocks.END_STONE.getDefaultState());
        }
    }
}

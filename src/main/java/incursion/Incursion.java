package incursion;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

public class Incursion implements ModInitializer {
    private static final int RADIO = 60, PASOS = 150;   // tamaño de la isla y bloques de recorrido
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    // Cada columna de la isla ocupa de y0 a y1; los "torre" bloques de abajo son obsidiana
    private static class Col { int x, z, y0, y1, torre; }
    private static final List<Col> isla = new ArrayList<>();
    private static BlockPos centro = BlockPos.ORIGIN;
    private static int indice = 0, paso = 0, porTick = 1;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(Progreso.ID, Progreso.CODEC);
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(
            CommandManager.literal("incursion").requires(s -> s.hasPermissionLevel(2))
                .then(CommandManager.literal("start")
                    .executes(c -> empezar(c.getSource(), 5))
                    .then(CommandManager.argument("minutos", IntegerArgumentType.integer(1, 60))
                        .executes(c -> empezar(c.getSource(), IntegerArgumentType.getInteger(c, "minutos")))))
                .then(CommandManager.literal("stop").executes(c -> borrar(c.getSource().getServer().getOverworld())))));
        ServerTickEvents.END_SERVER_TICK.register(this::alTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> isla.clear());
    }

    private static int empezar(ServerCommandSource s, int minutos) {
        ServerWorld w = s.getServer().getOverworld();
        borrar(w);
        BlockPos p = BlockPos.ofFloored(s.getPosition());
        int suelo = w.getTopY(Heightmap.Type.MOTION_BLOCKING, p.getX(), p.getZ());
        centro = new BlockPos(p.getX(), suelo, p.getZ());
        int base = Math.min(suelo + 125, w.getTopY() - 25);
        for (int i = -RADIO; i <= RADIO; i++)
            for (int k = -RADIO; k <= RADIO; k++) {
                double d = Math.hypot(i, k) / (RADIO - 3 + 3 * Math.sin(Math.atan2(k, i) * 7));
                if (d >= 1) continue;
                Col c = new Col();
                c.x = p.getX() + i;
                c.z = p.getZ() + k;
                c.y0 = base;
                c.y1 = base + 2 + (int) ((1 - d * d) * 18);
                for (int t = 0; t < 8; t++) {
                    double ang = t * Math.PI / 4;
                    if (Math.hypot(i - Math.cos(ang) * 35, k - Math.sin(ang) * 35) <= 4) {
                        c.torre = 12 + (t * 7) % 14;
                        c.y0 = base - c.torre;
                    }
                }
                isla.add(c);
                for (int y = c.y0; y < c.y1; y++)
                    w.setBlockState(new BlockPos(c.x, y, c.z),
                            (y < c.y0 + c.torre ? Blocks.OBSIDIAN : Blocks.END_STONE).getDefaultState(), FLAGS);
            }
        indice = 0;
        paso = 0;
        porTick = Math.max(1, isla.size() * PASOS / (minutos * 60 * 20));
        return 1;
    }

    private static int borrar(ServerWorld w) {
        for (Col c : isla)
            for (int y = c.y0; y < c.y1; y++)
                w.setBlockState(new BlockPos(c.x, y, c.z), Blocks.AIR.getDefaultState(), FLAGS);
        isla.clear();
        return 1;
    }

    private void alTick(MinecraftServer server) {
        ServerWorld w = server.getOverworld();
        for (int n = 0; n < porTick && !isla.isEmpty(); n++) {
            if (indice >= isla.size()) {
                indice = 0;
                paso++;
                isla.removeIf(c -> c.y0 >= c.y1);
                continue;
            }
            bajar(w, isla.get(indice++));
        }
        pegar(w);
        if (server.getTicks() % 5 == 0) {
            float p = isla.isEmpty() ? 0f : Math.max(.01f, Math.min(1f, (float) paso / PASOS));
            for (ServerPlayerEntity j : server.getPlayerManager().getPlayerList())
                ServerPlayNetworking.send(j, new Progreso(p, centro.getX(), centro.getY(), centro.getZ()));
        }
    }

    // Baja la columna un bloque. Si toca terreno, se destruyen los dos.
    private void bajar(ServerWorld w, Col c) {
        if (c.y0 >= c.y1) return;
        BlockPos debajo = new BlockPos(c.x, c.y0 - 1, c.z);
        BlockState suelo = w.getBlockState(debajo);
        if (c.y0 > w.getBottomY() + 1 && suelo.isReplaceable()) {
            w.setBlockState(debajo, (c.torre > 0 ? Blocks.OBSIDIAN : Blocks.END_STONE).getDefaultState(), FLAGS);
            if (c.torre > 0 && c.y0 + c.torre < c.y1)
                w.setBlockState(new BlockPos(c.x, c.y0 + c.torre - 1, c.z), Blocks.END_STONE.getDefaultState(), FLAGS);
            c.y0--;
        } else if (suelo.getHardness(w, debajo) >= 0) {   // la piedra base no se rompe
            if (w.random.nextInt(25) == 0)
                w.syncWorldEvent(2001, debajo, Block.getRawIdFromState(suelo));
            if (w.random.nextInt(600) == 0)
                w.playSound(null, debajo, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 4f, .7f);
            w.setBlockState(debajo, Blocks.AIR.getDefaultState(), FLAGS);
        }
        c.y1--;
        w.setBlockState(new BlockPos(c.x, c.y1, c.z), Blocks.AIR.getDefaultState(), FLAGS);
    }

    // Si estás justo debajo de la isla, te atrae hacia ella
    private void pegar(ServerWorld w) {
        if (isla.isEmpty()) return;
        for (ServerPlayerEntity j : w.getPlayers()) {
            BlockPos p = j.getBlockPos();
            if (Math.hypot(p.getX() - centro.getX(), p.getZ() - centro.getZ()) > RADIO) continue;
            for (int dy = 2; dy <= 7; dy++) {
                BlockState b = w.getBlockState(p.up(dy));
                if (b.isOf(Blocks.END_STONE) || b.isOf(Blocks.OBSIDIAN)) {
                    j.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 10, 3, false, false));
                    break;
                }
            }
        }
    }
}

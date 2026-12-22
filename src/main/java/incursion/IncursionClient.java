package incursion;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;


public class IncursionClient implements ClientModInitializer {
    private static float progreso = 0;
    private static int cx, cy, cz;   // centro de la incursión

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Progreso.ID, (msg, ctx) -> { progreso = msg.p(); cx = msg.x(); cy = msg.y(); cz = msg.z(); });
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> progreso = 0);
        HudRenderCallback.EVENT.register((g, t) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (progreso <= 0 || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
            int alfa = (int) (progreso * 60);   // cielo amarillento
            g.fill(0, 0, g.getScaledWindowWidth(), g.getScaledWindowHeight(), (alfa << 24) | 0xB09020);
            g.drawCenteredTextWithShadow(mc.textRenderer, "incursion " + (int) (progreso * 100) + "%",
                    g.getScaledWindowWidth() / 2, 20, 0xFFF0C0);
        });
    }
}

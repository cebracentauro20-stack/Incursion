package incursion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;

import java.util.Random;

public class IncursionClient implements ClientModInitializer {
    private static float progreso = 0;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Progreso.ID, (msg, ctx) -> progreso = msg.p());
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> progreso = 0);
        WorldRenderEvents.AFTER_ENTITIES.register(this::dibujarEnd);
        HudRenderCallback.EVENT.register((g, t) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (progreso <= 0 || mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return;
            int alfa = (int) (progreso * 60);   // cielo amarillento
            g.fill(0, 0, g.getScaledWindowWidth(), g.getScaledWindowHeight(), (alfa << 24) | 0xB09020);
            g.drawCenteredTextWithShadow(mc.textRenderer, "incursion " + (int) (progreso * 100) + "%",
                    g.getScaledWindowWidth() / 2, 20, 0xFFF0C0);
        });
    }

    private void dibujarEnd(WorldRenderContext ctx) {
        if (progreso <= 0 || ctx.world().getRegistryKey() != World.OVERWORLD) return;
        Vec3d cam = ctx.camera().getPos();
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        float y = (float) (320 - 230 * progreso - cam.y);   // altura de la base del End

        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);

        // Isla: capas que se estrechan hacia arriba (está boca abajo)
        BufferBuilder b = empezar("end_stone");
        Random r = new Random(7);
        for (int capa = 0; capa < 5; capa++) {
            float radio = 110 - capa * 20;
            for (int i = 0; i < 6; i++) {
                float x = (r.nextFloat() - .5f) * radio, z = (r.nextFloat() - .5f) * radio;
                caja(b, m, x, y + capa * 8, z, radio * .4f, 8);
            }
            caja(b, m, 0, y + capa * 8, 0, radio * .7f, 8);
        }
        BufferRenderer.drawWithGlobalProgram(b.end());

        // Pilares de obsidiana colgando
        b = empezar("obsidian");
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10;
            float alto = 25 + (i * 13) % 35;
            caja(b, m, (float) Math.cos(a) * 55, y - alto, (float) Math.sin(a) * 55, 5, alto);
        }
        BufferRenderer.drawWithGlobalProgram(b.end());
        RenderSystem.enableCull();
    }

    private BufferBuilder empezar(String textura) {
        RenderSystem.setShaderTexture(0, Identifier.ofVanilla("textures/block/" + textura + ".png"));
        return Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
    }

    // Caja centrada en (x,z), de base y, semiancho s y altura h
    private void caja(BufferBuilder b, Matrix4f m, float x, float y, float z, float s, float h) {
        float a = x - s, c = x + s, d = z - s, e = z + s, t = y + h, u = s / 4, v = h / 8;
        cara(b, m, u, u, .55f, a,y,d, c,y,d, c,y,e, a,y,e);
        cara(b, m, u, u, 1f,   a,t,d, c,t,d, c,t,e, a,t,e);
        cara(b, m, u, v, .75f, a,y,d, c,y,d, c,t,d, a,t,d);
        cara(b, m, u, v, .75f, a,y,e, c,y,e, c,t,e, a,t,e);
        cara(b, m, u, v, .65f, a,y,d, a,y,e, a,t,e, a,t,d);
        cara(b, m, u, v, .65f, c,y,d, c,y,e, c,t,e, c,t,d);
    }

    private void cara(BufferBuilder b, Matrix4f m, float u, float v, float luz, float... p) {
        float[][] uv = {{0, 0}, {u, 0}, {u, v}, {0, v}};
        for (int i = 0; i < 4; i++)
            b.vertex(m, p[i*3], p[i*3+1], p[i*3+2]).texture(uv[i][0], uv[i][1]).color(luz, luz, luz * .85f, 1f);
    }
}

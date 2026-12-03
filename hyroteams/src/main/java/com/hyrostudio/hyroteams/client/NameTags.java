package com.hyrostudio.hyroteams.client;

import com.hyrostudio.hyroteams.HyroTeams;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Nombre sobre la cabeza de 3 líneas, como en los servidores de eventos:
 *
 *        22 ❤
 *       Puji2              (color del equipo)
 *   [esmeralda] <Team Minitas>
 *
 * Las 3 líneas se dibujan aquí (el nombre normal de Minecraft se oculta), con las mismas reglas
 * que el juego: fondo oscuro, se ve a través de paredes salvo agachado, máximo 64 bloques.
 */
public final class NameTags {
    private NameTags() {}

    private static final ResourceLocation HEART = ResourceLocation.fromNamespaceAndPath(HyroTeams.MODID, "textures/gui/heart.png");
    private static final ResourceLocation EMERALD = ResourceLocation.withDefaultNamespace("textures/item/emerald.png");

    /** El nick en el color del equipo (sin el "(Team ...)" delante). */
    public static Component coloredName(Player p, Component original) {
        ClientTeams.Tag t = ClientTeams.TAGS.get(p.getUUID());
        if (t == null) return original;
        return Component.literal(p.getGameProfile().getName()).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(t.rgb())));
    }

    /** ¿Minecraft va a dibujar el nombre de este jugador? (mismas reglas que el juego) */
    public static boolean visible(Player p) {
        Minecraft mc = Minecraft.getInstance();
        if (selfTest(p)) return true;
        if (!Minecraft.renderNames() || mc.player == null || p == mc.getCameraEntity() || p.isVehicle()) return false;
        if (p.isInvisibleTo(mc.player)) return false;
        return mc.getEntityRenderDispatcher().distanceToSqr(p) <= 4096;
    }

    /** Solo para la prueba automática: dibuja también el nombre propio para poder hacerle captura. */
    public static boolean selfTest(Player p) {
        return Boolean.getBoolean("hyroteams.autotest.selftag") && p == Minecraft.getInstance().player;
    }

    public static void renderExtra(Player p, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 at = p.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, p.getViewYRot(partialTick));
        if (at == null) return;
        Font font = mc.font;
        boolean sneaking = p.isDiscrete();
        int bg = (int) (mc.options.getBackgroundOpacity(0.25f) * 255.0f) << 24;

        pose.pushPose();
        pose.translate(at.x, at.y + 0.5, at.z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.025f, -0.025f, 0.025f);
        Matrix4f m = pose.last().pose();

        ClientTeams.Tag t = ClientTeams.TAGS.get(p.getUUID());
        // de abajo hacia arriba: <Team> (si tiene), nick, vida — la última línea queda donde Minecraft pone el nombre
        float teamY = 0, nameY = t != null ? -10 : 0, hpY = nameY - 10;

        // ---- vida "22 ❤"
        int hp = (int) Math.ceil(p.getHealth() + p.getAbsorptionAmount());
        Component hpText = Component.literal(hp + " ");
        int hpW = font.width(hpText) + 9;
        float hx = -hpW / 2f;
        text(font, hpText, hx, hpY, 0xFFFFFFFF, m, buffers, light, bg, sneaking, hpW);
        icon(buffers, HEART, m, hx + font.width(hpText), hpY - 0.5f, 9, light, sneaking);

        // ---- nick (en el color del equipo)
        Component name = coloredName(p, p.getDisplayName());
        int nw = font.width(name);
        text(font, name, -nw / 2f, nameY, t != null ? 0xFF000000 | t.rgb() : 0xFFFFFFFF, m, buffers, light, bg, sneaking, nw);

        // ---- [esmeralda] <Team nombre>
        if (t != null) {
            Component teamText = Component.literal("<Team " + t.name() + ">");
            int w = 9 + 3 + font.width(teamText);
            float tx = -w / 2f;
            text(font, teamText, tx + 12, teamY, 0xFF000000 | t.rgb(), m, buffers, light, bg, sneaking, w, tx);
            icon(buffers, EMERALD, m, tx, teamY - 0.5f, 9, light, sneaking);
        }
        pose.popPose();
    }

    private static void text(Font font, Component c, float x, float y, int color, Matrix4f m, MultiBufferSource buffers,
                             int light, int bg, boolean sneaking, int bgWidth) {
        text(font, c, x, y, color, m, buffers, light, bg, sneaking, bgWidth, x);
    }

    /** Igual que el nombre de Minecraft: fondo oscuro, se ve un poco a través de paredes salvo agachado. */
    private static void text(Font font, Component c, float x, float y, int color, Matrix4f m, MultiBufferSource buffers,
                             int light, int bg, boolean sneaking, int bgWidth, float bgX) {
        // el fondo ocupa toda la línea (también el icono)
        if (bg != 0) font.drawInBatch(Component.literal(" ".repeat(Math.max(1, Math.round(bgWidth / (float) font.width(" "))))),
                bgX, y, 0, false, m, buffers, sneaking ? Font.DisplayMode.NORMAL : Font.DisplayMode.SEE_THROUGH, bg, light);
        if (!sneaking) font.drawInBatch(c, x, y, (color & 0xFFFFFF) | 0x20000000, false, m, buffers, Font.DisplayMode.SEE_THROUGH, 0, light);
        font.drawInBatch(c, x, y, sneaking ? (color & 0xFFFFFF) | 0x20000000 : color, false, m, buffers, Font.DisplayMode.NORMAL, 0, light);
    }

    private static void icon(MultiBufferSource buffers, ResourceLocation tex, Matrix4f m, float x, float y, float size,
                             int light, boolean sneaking) {
        VertexConsumer vc = buffers.getBuffer(RenderType.text(tex));
        int c = sneaking ? 0x80FFFFFF : 0xFFFFFFFF;
        float z = -0.01f;
        vc.addVertex(m, x, y, z).setColor(c).setUv(0, 0).setLight(light);
        vc.addVertex(m, x, y + size, z).setColor(c).setUv(0, 1).setLight(light);
        vc.addVertex(m, x + size, y + size, z).setColor(c).setUv(1, 1).setLight(light);
        vc.addVertex(m, x + size, y, z).setColor(c).setUv(1, 0).setLight(light);
    }
}

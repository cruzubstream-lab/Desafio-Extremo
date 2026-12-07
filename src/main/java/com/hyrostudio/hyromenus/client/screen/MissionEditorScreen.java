package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientData.Mission;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Editor de misiones (solo OP). Ejemplo: pon una pechera de diamante en tu mano, elige "Craftear",
 * pulsa "Usar item de la mano", luego pon 5 lingotes de hierro en tu mano y pulsa "+ Recompensa de la mano".
 */
public class MissionEditorScreen extends HyroScreen {
    private static final String[] TYPES = {"craft", "mine", "kill", "collect"};

    private final String editingId;
    private String name = "", description = "", target = "", amount = "1", icon = "", type = "craft";
    private boolean repeatable = false;
    private int dia = 0;
    private final List<ItemStack> rewards = new ArrayList<>();
    private int xp = 0;   // niveles de experiencia de premio
    private boolean confirmDelete = false;

    public MissionEditorScreen(Screen parent, Mission mission) {
        super(Component.literal(mission == null ? "Nueva misión" : "Editar misión"), parent);
        if (mission != null) {
            editingId = mission.id();
            name = mission.name();
            description = mission.description();
            target = mission.target();
            amount = String.valueOf(mission.amount());
            type = mission.type();
            repeatable = mission.repeatable();
            dia = mission.raw().has("dia") ? mission.raw().get("dia").getAsInt() : 0;
            icon = mission.raw().has("icon") ? mission.raw().get("icon").getAsString() : "";
            if (mission.raw().has("rewards")) {
                for (var e : mission.raw().getAsJsonArray("rewards")) {
                    JsonObject r = e.getAsJsonObject();
                    if (r.has("xp")) xp += r.get("xp").getAsInt();
                    else {
                        ItemStack st = com.hyrostudio.hyromenus.client.ClientData.stack(r);
                        if (!st.isEmpty()) rewards.add(st);
                    }
                }
            }
        } else {
            editingId = null;
        }
    }

    // ------------------------------------------------------------------ widgets

    @Override
    protected void init() {
        super.init();
        EditBox nameBox = box(820, 205, 1568, 250, name, 48, v -> name = v);
        nameBox.setHint(Component.literal("Ej: Pechera de Diamante"));
        EditBox descBox = box(820, 265, 1568, 310, description, 90, v -> description = v);
        descBox.setHint(Component.literal("Ej: Craftea una pechera de diamante"));

        int x = 820, w = (1568 - 820) / 4;
        for (String t : TYPES) {
            addRenderableWidget(new HyroButton(rect(x + 4, 325, x + w - 4, 370), () -> MissionsScreen.typeName(t),
                    () -> type.equals(t), () -> type = t));
            x += w;
        }

        EditBox targetBox = box(820, 385, 1330, 430, target, 100, v -> target = v);
        targetBox.setHint(Component.literal("minecraft:diamond_chestplate"));
        addRenderableWidget(new HyroButton(rect(1345, 385, 1568, 430), () -> "Usar item de la mano", () -> false, () -> {
            useHand();
            rebuildWidgets();
        }));

        EditBox amountBox = box(820, 445, 1000, 490, amount, 6, v -> amount = v);
        amountBox.setFilter(v -> v.chars().allMatch(Character::isDigit));
        addRenderableWidget(new HyroButton(rect(1020, 445, 1290, 490),
                () -> "Repetible: " + (repeatable ? "SÍ" : "NO"), () -> repeatable, () -> repeatable = !repeatable));
        addRenderableWidget(new HyroButton(rect(1300, 445, 1568, 490),
                () -> dia == 0 ? "Día: todos" : "Solo el día " + dia, () -> dia > 0, () -> dia = (dia + 1) % 8));

        addRenderableWidget(new HyroButton(rect(820, 640, 1060, 685), () -> "+ Item de la mano", () -> false, this::addRewardFromHand));
        addRenderableWidget(new HyroButton(rect(1070, 640, 1240, 685), () -> "Quitar item", () -> false, () -> {
            if (!rewards.isEmpty()) rewards.remove(rewards.size() - 1);
        }));
        addRenderableWidget(new HyroButton(rect(1250, 640, 1310, 685), () -> "-", () -> false, () -> xp = Math.max(0, xp - 1)));
        addRenderableWidget(new HyroButton(rect(1320, 640, 1508, 685), () -> "XP: " + xp + " niv.", () -> xp > 0, () -> xp = Math.min(30, xp + 1)));
        addRenderableWidget(new HyroButton(rect(1518, 640, 1568, 685), () -> "+", () -> false, () -> xp = Math.min(30, xp + 1)));

        addRenderableWidget(new HyroButton(rect(820, 760, 1100, 815), () -> "Guardar", () -> false, this::save));
        if (editingId != null) {
            addRenderableWidget(new HyroButton(rect(1120, 760, 1330, 815), () -> confirmDelete ? "¿Seguro?" : "Borrar",
                    () -> confirmDelete, () -> {
                if (confirmDelete) {
                    send(ServerLogic.ACTION_DELETE_MISSION, editingId);
                    minecraft.setScreen(parent);
                } else {
                    confirmDelete = true;
                }
            }));
        }
        addRenderableWidget(new HyroButton(rect(1350, 760, 1568, 815), () -> "Cancelar", () -> false, this::onClose));
    }

    private EditBox box(float x0, float y0, float x1, float y1, String value, int max, java.util.function.Consumer<String> onChange) {
        Rect r = rect(x0, y0, x1, y1);
        EditBox b = new EditBox(font, r.x(), r.y(), r.w(), r.h(), Component.empty());
        b.setMaxLength(max);
        b.setValue(value);
        b.setResponder(onChange);
        addRenderableWidget(b);
        return b;
    }

    private void useHand() {
        if (minecraft.player == null) return;
        ItemStack hand = minecraft.player.getMainHandItem();
        if (hand.isEmpty()) {
            ClientData.message = "Pon un item en tu mano primero.";
            ClientData.messageOk = false;
            ClientData.messageTime = net.minecraft.Util.getMillis();
            return;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(hand.getItem()).toString();
        icon = itemId;
        if (type.equals("kill") && hand.getItem() instanceof SpawnEggItem egg) {
            EntityType<?> et = egg.getType(hand);
            target = BuiltInRegistries.ENTITY_TYPE.getKey(et).toString();
        } else if (type.equals("mine") && hand.getItem() instanceof BlockItem bi) {
            target = BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString();
        } else {
            target = itemId;
        }
        if (name.isEmpty()) name = hand.getHoverName().getString();
        if (description.isEmpty()) {
            description = MissionsScreen.typeName(type) + " " + (amount.isEmpty() ? "1" : amount) + "x " + hand.getHoverName().getString();
        }
    }

    private void addRewardFromHand() {
        if (minecraft.player == null) return;
        ItemStack hand = minecraft.player.getMainHandItem();
        if (hand.isEmpty()) {
            ClientData.message = "Pon la recompensa en tu mano (con la cantidad que quieras).";
            ClientData.messageOk = false;
            ClientData.messageTime = net.minecraft.Util.getMillis();
            return;
        }
        if (rewards.size() < 8) rewards.add(hand.copy());
    }

    private void save() {
        JsonObject o = new JsonObject();
        if (editingId != null) o.addProperty("id", editingId);
        o.addProperty("name", name.trim());
        o.addProperty("description", description.trim());
        o.addProperty("type", type);
        o.addProperty("target", target.trim());
        int a;
        try { a = Integer.parseInt(amount); } catch (Exception e) { a = 1; }
        o.addProperty("amount", Math.max(1, a));
        o.addProperty("icon", icon.isEmpty() ? target.trim() : icon);
        o.addProperty("repeatable", repeatable);
        o.addProperty("dia", dia);
        JsonArray rw = new JsonArray();
        for (ItemStack s : rewards) {
            JsonObject r = new JsonObject();
            r.addProperty("item", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            r.addProperty("count", s.getCount());
            rw.add(r);
        }
        if (xp > 0) {
            JsonObject r = new JsonObject();
            r.addProperty("xp", xp);
            rw.add(r);
        }
        o.add("rewards", rw);
        send(ServerLogic.ACTION_SAVE_MISSION, o.toString());
        minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ dibujo

    @Override protected String subtitle() { return "Editor de misiones (solo OP)"; }
    @Override protected String footer() { return "Pon el item en tu mano y pulsa «Usar item de la mano»"; }
    @Override protected String info() { return editingId == null ? "Nueva misión" : "Editando: " + editingId; }
    @Override protected int itemCount() { return 0; }
    @Override protected boolean paged() { return false; }
    @Override protected void renderCard(GuiGraphics g, int index, Rect r, boolean hovered) {}
    @Override protected void clickCard(int index, int button) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        float ls = Math.max(0.75f, Math.min(1.6f, ph / 380f));
        int lx = sx(600);
        drawLeft(g, "Nombre", lx, sy(228), ls, C_SUB, sx(810) - lx);
        drawLeft(g, "Descripción", lx, sy(288), ls, C_SUB, sx(810) - lx);
        drawLeft(g, "Tipo", lx, sy(348), ls, C_SUB, sx(810) - lx);
        drawLeft(g, "Objetivo", lx, sy(408), ls, C_SUB, sx(810) - lx);
        drawLeft(g, "Cantidad", lx, sy(468), ls, C_SUB, sx(810) - lx);
        drawLeft(g, "Recompensas", lx, sy(580), ls, C_SUB, sx(810) - lx);

        // recompensas
        Rect rw = rect(820, 520, 1568, 625);
        drawBox(g, rw, 0xFF2A3138, 0xFF12161A);
        int size = Math.max(10, rw.h() - 8);
        int x = rw.x() + 4;
        for (ItemStack s : rewards) {
            drawItem(g, s, x, rw.y() + 4, size);
            x += size + 4;
        }
        if (xp > 0) drawLeft(g, "+ " + xp + " niveles de XP", x + 4, rw.cy(), ls, C_GREEN, rw.x() + rw.w() - x - 8);
        else if (rewards.isEmpty()) drawCentered(g, "Sin recompensas todavía", rw.cx(), rw.cy(), ls, C_GRAY);

        // vista previa (tarjeta igual que en el menu)
        Rect card = rect(85, 233, 563, 841);
        drawCardFrame(g, card, C_BORDER);
        Rect art = artRect(card);
        ItemStack preview = ClientData.icon(icon, target.trim());
        float isz = Math.min(art.w(), art.h()) * 0.45f;
        drawItem(g, preview, art.cx() - Math.round(isz / 2), art.y() + Math.round(art.h() * 0.12f), isz);
        String obj = MissionsScreen.typeName(type) + " " + (amount.isEmpty() ? "1" : amount) + "x "
                + (target.isBlank() ? "?" : MissionsScreen.targetName(target.trim()));
        drawWrapped(g, obj, art.cx(), art.y() + Math.round(art.h() * 0.12f + isz) + 6, art.w() - 8, ls, C_SUB, 3);
        int rs = Math.max(10, Math.round(art.h() * 0.13f));
        int rx = art.cx() - (Math.min(4, rewards.size()) * (rs + 3)) / 2;
        for (int i = 0; i < Math.min(4, rewards.size()); i++) {
            drawItem(g, rewards.get(i), rx, art.y() + art.h() - rs - 4, rs);
            rx += rs + 3;
        }
        drawLabel(g, card, name.isBlank() ? "Vista previa" : name, C_TEXT);
    }

    // ------------------------------------------------------------------ boton con el estilo del menu

    private class HyroButton extends AbstractButton {
        private final Supplier<String> label;
        private final Supplier<Boolean> selected;
        private final Runnable action;

        HyroButton(Rect r, Supplier<String> label, Supplier<Boolean> selected, Runnable action) {
            super(r.x(), r.y(), r.w(), r.h(), Component.empty());
            this.label = label;
            this.selected = selected;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean on = selected.get();
            boolean hov = isHoveredOrFocused();
            int border = hov ? C_CYAN : on ? C_CYAN : C_BORDER;
            Rect r = new Rect(getX(), getY(), getWidth(), getHeight());
            g.fill(r.x() - 1, r.y() - 1, r.x() + r.w() + 1, r.y() + r.h() + 1, C_BORDER_DARK);
            drawBox(g, r, border, on ? 0xFF0F3438 : C_CARD);
            float s = Math.max(0.6f, Math.min(1.6f, getHeight() * 0.5f / 9f));
            drawCentered(g, fit(label.get(), (int) ((getWidth() - 6) / s)), r.cx(), r.cy(), s, hov || on ? C_CYAN : C_TEXT);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    @Override
    public void onDataUpdated() {}
}

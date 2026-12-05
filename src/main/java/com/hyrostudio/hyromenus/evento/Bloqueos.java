package com.hyrostudio.hyromenus.evento;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Bloqueo de dimensiones, objetos y crafteos hasta cierto dia del calendario.
 * Se guardan tambien en el "command storage" desafio:bloqueos para que los otros mods (naves) los respeten.
 */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class Bloqueos {
    private Bloqueos() {}

    public static final ResourceLocation STORAGE = ResourceLocation.fromNamespaceAndPath("desafio", "bloqueos");
    private static final Map<String, String> DIMS = new HashMap<>();
    private static final Map<String, String> ITEMS = new HashMap<>();

    public static int diaAlcanzado(MinecraftServer server) {
        int max = 0;
        for (int d : EventoState.get(server).diasActivados) max = Math.max(max, d);
        return max;
    }

    public static void actualizar(MinecraftServer server) {
        DIMS.clear();
        ITEMS.clear();
        int dia = diaAlcanzado(server);
        for (JsonElement el : EventoConfig.desbloqueos()) {
            JsonObject o = el.getAsJsonObject();
            int d = ServerLogic.num(o, "dia", 99);
            if (d <= dia) continue;
            String motivo = d >= 99 ? "Bloqueado durante el evento" : "Se desbloquea el día " + d;
            if ("dimension".equals(ServerLogic.str(o, "tipo", ""))) DIMS.put(ServerLogic.str(o, "id", ""), motivo);
            else ITEMS.put(ServerLogic.str(o, "id", ""), motivo);
        }
        CompoundTag root = new CompoundTag();
        CompoundTag dims = new CompoundTag();
        DIMS.forEach(dims::putString);
        CompoundTag items = new CompoundTag();
        ITEMS.forEach(items::putString);
        root.put("dimensiones", dims);
        root.put("items", items);
        server.getCommandStorage().set(STORAGE, root);
    }

    private static boolean exento(Player p) {
        return p.isCreative() || p.isSpectator();
    }

    public static String motivoItem(ItemStack st) {
        if (st.isEmpty() || ITEMS.isEmpty()) return null;
        return ITEMS.get(BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
    }

    @SubscribeEvent
    public static void onViaje(EntityTravelToDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || exento(p)) return;
        String m = DIMS.get(e.getDimension().location().toString());
        if (m != null) {
            e.setCanceled(true);
            p.displayClientMessage(Component.literal("§cEsa dimensión está bloqueada. §7" + m), true);
        }
    }

    private static boolean bloquearUso(Player p, ItemStack st) {
        if (exento(p)) return false;
        String m = motivoItem(st);
        if (m == null) return false;
        if (!p.level().isClientSide) p.displayClientMessage(Component.literal("§c" + st.getHoverName().getString() + " está bloqueado. §7" + m), true);
        return true;
    }

    @SubscribeEvent
    public static void onUsar(PlayerInteractEvent.RightClickItem e) {
        if (bloquearUso(e.getEntity(), e.getItemStack())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUsarBloque(PlayerInteractEvent.RightClickBlock e) {
        if (bloquearUso(e.getEntity(), e.getItemStack())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAtacar(AttackEntityEvent e) {
        if (bloquearUso(e.getEntity(), e.getEntity().getMainHandItem())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || exento(p) || ITEMS.isEmpty()) return;
        // no se puede sacar el resultado de un crafteo bloqueado
        if (p.containerMenu instanceof CraftingMenu || p.containerMenu instanceof InventoryMenu) {
            Slot res = p.containerMenu.getSlot(0);
            if (motivoItem(res.getItem()) != null) {
                res.set(ItemStack.EMPTY);
                if (p.tickCount % 40 == 0) p.displayClientMessage(Component.literal("§cEse crafteo está bloqueado por ahora."), true);
            }
        }
        // armadura bloqueada: se quita
        if (p.tickCount % 20 == 0) {
            for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack st = p.getItemBySlot(s);
                if (motivoItem(st) != null) {
                    p.setItemSlot(s, ItemStack.EMPTY);
                    if (!p.getInventory().add(st)) p.drop(st, false);
                    p.displayClientMessage(Component.literal("§cEsa armadura está bloqueada por ahora."), true);
                }
            }
        }
    }
}

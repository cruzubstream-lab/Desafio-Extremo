package com.hyrostudio.naves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** Objeto que coloca la nave. Solo se puede colocar en la Tierra. */
public class NaveItem extends Item {
    private final Tipo tipo;

    public NaveItem(Properties props, Tipo tipo) {
        super(props);
        this.tipo = tipo;
    }

    public static int combustible(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return 50;
        CompoundTag tag = data.copyTag();
        return tag.contains("Combustible") ? tag.getInt("Combustible") : 50;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.dimension() != Level.OVERWORLD) {
            if (player != null) player.displayClientMessage(Component.literal("§cAquí no se pueden colocar naves. Solo en la Tierra."), true);
            return InteractionResult.FAIL;
        }
        BlockPos clic = ctx.getClickedPos();
        BlockPos pos = ctx.getClickedFace() == Direction.UP ? clic.above() : clic.relative(ctx.getClickedFace());
        NaveEntity nave = NavesMod.tipoEntidad(tipo).create((ServerLevel) level);
        if (nave == null) return InteractionResult.FAIL;
        float yaw = player != null ? player.getYRot() + 180F : 0F;
        nave.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        if (!level.noCollision(nave, nave.getBoundingBox().deflate(0.1))) {
            if (player != null) player.displayClientMessage(Component.literal("§cNo hay espacio suficiente para la nave aquí."), true);
            return InteractionResult.FAIL;
        }
        ItemStack stack = ctx.getItemInHand();
        nave.setFuel(combustible(stack));
        if (player != null) nave.setDueno(player.getUUID());
        level.addFreshEntity(nave);
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("§7Capacidad: §f" + tipo.asientos() + (tipo.asientos() == 1 ? " persona" : " personas")));
        lines.add(Component.literal("§7Combustible: §f" + combustible(stack) + "%"));
        lines.add(Component.literal("§8Cada vuelo gasta 25%. Se coloca solo en la Tierra,"));
        lines.add(Component.literal("§8y despega desde una Plataforma de despegue."));
    }
}

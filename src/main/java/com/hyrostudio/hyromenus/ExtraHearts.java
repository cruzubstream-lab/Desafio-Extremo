package com.hyrostudio.hyromenus;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Corazón Hardcore: al comerlo da 1 corazón extra para siempre (se guarda al morir).
 * No tiene receta: solo se saca del modo creativo (pestaña "Comida y bebida") o con /give.
 * La vida normal sigue siendo la de Minecraft (20 = 10 corazones).
 */
public final class ExtraHearts {
    private ExtraHearts() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HyroMenus.MODID);

    public static final DeferredItem<Item> HARDCORE_HEART = ITEMS.registerItem("corazon_hardcore", HeartItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()
                    .food(new FoodProperties.Builder().nutrition(0).saturationModifier(0f).alwaysEdible().build()));

    private static final ResourceLocation MOD_ID = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "corazones_extra");

    /** Máximo de corazones extra por jugador (config "max_extra_hearts", 10 por defecto = 20 corazones en total). */
    public static int max() { return Math.max(0, Math.min(90, MenuConfig.number("max_extra_hearts", 10))); }

    public static int get(ServerPlayer p) { return p.getData(ModAttachments.EXTRA_HEARTS); }

    public static void set(ServerPlayer p, int hearts) {
        p.setData(ModAttachments.EXTRA_HEARTS, Math.max(0, Math.min(90, hearts)));
        apply(p);
    }

    /** Pone el modificador de vida máxima según los corazones extra guardados. */
    public static void apply(ServerPlayer p) {
        AttributeInstance attr = p.getAttribute(Attributes.MAX_HEALTH);
        if (attr == null) return;
        int extra = get(p);
        attr.removeModifier(MOD_ID);
        if (extra > 0) attr.addPermanentModifier(new AttributeModifier(MOD_ID, extra * 2.0, AttributeModifier.Operation.ADD_VALUE));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    public static class HeartItem extends Item {
        public HeartItem(Properties props) { super(props); }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            if (!(entity instanceof ServerPlayer p)) return super.finishUsingItem(stack, level, entity);
            if (get(p) >= max()) {
                p.sendSystemMessage(Component.literal("§cYa tienes el máximo de corazones extra (" + max() + ")."));
                return stack; // no se gasta
            }
            ItemStack rest = super.finishUsingItem(stack, level, entity);
            set(p, get(p) + 1);
            p.heal(2f);
            p.sendSystemMessage(Component.literal("§c❤ §6¡Has ganado 1 corazón extra! §7(ahora tienes " + (int) Math.ceil(p.getMaxHealth() / 2) + " corazones)"));
            level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 0.8f);
            if (level instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.8, p.getZ(), 10, 0.5, 0.4, 0.5, 0.1);
            return rest;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.literal("Cómelo para ganar 1 corazón extra para siempre").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("No se puede fabricar").withStyle(ChatFormatting.DARK_RED));
        }

        @Override
        public boolean isFoil(ItemStack stack) { return true; }
    }

    @EventBusSubscriber(modid = HyroMenus.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void creativeTab(BuildCreativeModeTabContentsEvent event) {
            if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) event.accept(HARDCORE_HEART.get());
        }
    }

    @EventBusSubscriber(modid = HyroMenus.MODID)
    public static final class GameBus {
        @SubscribeEvent
        public static void login(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) apply(p);
        }

        @SubscribeEvent
        public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) { apply(p); p.setHealth(p.getMaxHealth()); }
        }

        @SubscribeEvent
        public static void commands(RegisterCommandsEvent event) {
            event.getDispatcher().register(Commands.literal("corazones").requires(s -> s.hasPermission(2))
                    .then(Commands.literal("ver").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                        ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                        c.getSource().sendSuccess(() -> Component.literal("§f" + p.getGameProfile().getName() + ": §c" + get(p)
                                + " §fcorazones extra (" + (int) Math.ceil(p.getMaxHealth() / 2) + " en total)"), false);
                        return 1;
                    })))
                    .then(Commands.literal("poner").then(Commands.argument("jugador", EntityArgument.player())
                            .then(Commands.argument("cantidad", IntegerArgumentType.integer(0, 90)).executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                                set(p, IntegerArgumentType.getInteger(c, "cantidad"));
                                c.getSource().sendSuccess(() -> Component.literal("§a" + p.getGameProfile().getName() + " ahora tiene " + get(p) + " corazones extra."), true);
                                return 1;
                            }))))
                    .then(Commands.literal("max").then(Commands.argument("cantidad", IntegerArgumentType.integer(0, 90)).executes(c -> {
                        MenuConfig.setNumber("max_extra_hearts", IntegerArgumentType.getInteger(c, "cantidad"));
                        MenuConfig.save();
                        c.getSource().sendSuccess(() -> Component.literal("§aMáximo de corazones extra: " + max()), true);
                        return 1;
                    }))));
        }
    }
}

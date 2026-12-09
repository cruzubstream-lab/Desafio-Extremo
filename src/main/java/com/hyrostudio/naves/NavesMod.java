package com.hyrostudio.naves;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Desafío Extremo - Naves espaciales: Tierra <-> Venus. */
@Mod(NavesMod.MODID)
public class NavesMod {
    public static final String MODID = "desafionaves";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public static final ResourceKey<Level> VENUS = ResourceKey.create(Registries.DIMENSION, id("venus"));
    public static final ResourceKey<Level> ESPACIO = ResourceKey.create(Registries.DIMENSION, id("espacio"));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<Block> PLATAFORMA = BLOCKS.registerSimpleBlock("plataforma",
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 9.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL));
    public static final DeferredItem<?> PLATAFORMA_ITEM = ITEMS.registerSimpleBlockItem(PLATAFORMA);

    public static final DeferredItem<Item> COMBUSTIBLE = ITEMS.register("combustible",
            () -> new Item(new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<EntityType<?>, EntityType<NaveEntity>> NAVE_PEQUENA = nave("nave_pequena", Tipo.PEQUENA);
    public static final DeferredHolder<EntityType<?>, EntityType<NaveEntity>> NAVE_MEDIANA = nave("nave_mediana", Tipo.MEDIANA);
    public static final DeferredHolder<EntityType<?>, EntityType<NaveEntity>> NAVE_GRANDE = nave("nave_grande", Tipo.GRANDE);

    public static final DeferredItem<NaveItem> NAVE_PEQUENA_ITEM = ITEMS.register("nave_pequena",
            () -> new NaveItem(new Item.Properties().stacksTo(1).fireResistant(), Tipo.PEQUENA));
    public static final DeferredItem<NaveItem> NAVE_MEDIANA_ITEM = ITEMS.register("nave_mediana",
            () -> new NaveItem(new Item.Properties().stacksTo(1).fireResistant(), Tipo.MEDIANA));
    public static final DeferredItem<NaveItem> NAVE_GRANDE_ITEM = ITEMS.register("nave_grande",
            () -> new NaveItem(new Item.Properties().stacksTo(1).fireResistant(), Tipo.GRANDE));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("naves",
            () -> CreativeModeTab.builder()
                    .title(Component.literal("Desafío Extremo: Naves y Venus"))
                    .icon(() -> new ItemStack(NAVE_GRANDE_ITEM.get()))
                    .displayItems((params, out) -> {
                        out.accept(NAVE_PEQUENA_ITEM.get());
                        out.accept(NAVE_MEDIANA_ITEM.get());
                        out.accept(NAVE_GRANDE_ITEM.get());
                        out.accept(COMBUSTIBLE.get());
                        out.accept(PLATAFORMA_ITEM.get());
                        for (var item : com.hyrostudio.naves.venus.Venus.ITEMS.getEntries()) out.accept(item.get());
                        out.accept(com.hyrostudio.naves.dragon.Dragones.HUEVO.get());
                    }).build());

    private static DeferredHolder<EntityType<?>, EntityType<NaveEntity>> nave(String name, Tipo tipo) {
        return ENTITIES.register(name, () -> EntityType.Builder
                .<NaveEntity>of((type, level) -> new NaveEntity(type, level, tipo), MobCategory.MISC)
                .sized(tipo.ancho, tipo.alto)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(name));
    }

    public static EntityType<NaveEntity> tipoEntidad(Tipo tipo) {
        return switch (tipo) {
            case PEQUENA -> NAVE_PEQUENA.get();
            case MEDIANA -> NAVE_MEDIANA.get();
            case GRANDE -> NAVE_GRANDE.get();
        };
    }

    public static Item item(Tipo tipo) {
        return switch (tipo) {
            case PEQUENA -> NAVE_PEQUENA_ITEM.get();
            case MEDIANA -> NAVE_MEDIANA_ITEM.get();
            case GRANDE -> NAVE_GRANDE_ITEM.get();
        };
    }

    public NavesMod(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        com.hyrostudio.naves.venus.Venus.registrar(modBus);
        com.hyrostudio.naves.japon.Japon.registrar(modBus);
        com.hyrostudio.naves.dragon.Dragones.registrar(modBus);
    }
}

package com.hyrostudio.naves.venus;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/** Todo el contenido propio de Venus: bloques, madera, mineral, traje espacial, armas, comida, mobs y estructuras. */
public final class Venus {
    private Venus() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NavesMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NavesMod.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NavesMod.MODID);
    public static final DeferredRegister<ArmorMaterial> MATERIALES = DeferredRegister.create(Registries.ARMOR_MATERIAL, NavesMod.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NavesMod.MODID);

    // ------------------------------------------------------------------ bloques
    public static final DeferredBlock<Block> ROCA = BLOCKS.registerSimpleBlock("roca_venus",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.8F, 6F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> ARENA = BLOCKS.registerSimpleBlock("arena_azufre",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.SAND));
    public static final DeferredBlock<DropExperienceBlock> MENA = BLOCKS.register("mena_venusita",
            () -> new DropExperienceBlock(UniformInt.of(3, 7),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.5F, 6F).requiresCorrectToolForDrops().lightLevel(s -> 5)));
    public static final DeferredBlock<Block> BLOQUE_VENUSITA = BLOCKS.registerSimpleBlock("bloque_venusita",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(5F, 6F).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 9));
    public static final DeferredBlock<RotatedPillarBlock> TRONCO = BLOCKS.register("tronco_venus",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CRIMSON_STEM).lightLevel(s -> 3)));
    public static final DeferredBlock<Block> TABLONES = BLOCKS.registerSimpleBlock("tablones_venus",
            BlockBehaviour.Properties.ofFullCopy(Blocks.CRIMSON_PLANKS));
    public static final DeferredBlock<LeavesBlock> HOJAS = BLOCKS.register("hojas_venus",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_ORANGE).lightLevel(s -> 6)));
    public static final DeferredBlock<Block> LAMPARA = BLOCKS.registerSimpleBlock("lampara_venus",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.3F).sound(SoundType.GLASS).lightLevel(s -> 15));

    static {
        for (DeferredBlock<?> b : List.of(ROCA, ARENA, MENA, BLOQUE_VENUSITA, TRONCO, TABLONES, HOJAS, LAMPARA)) {
            ITEMS.registerSimpleBlockItem(b);
        }
    }

    // ------------------------------------------------------------------ objetos
    public static final DeferredItem<Item> VENUSITA = ITEMS.registerSimpleItem("venusita");
    public static final DeferredItem<Item> FRUTA = ITEMS.register("fruta_ignea", () -> new Item(new Item.Properties().food(
            new FoodProperties.Builder().nutrition(5).saturationModifier(0.7F)
                    .effect(() -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 45), 1.0F).build())));

    public static final Tier TIER_VENUSITA = new Tier() {
        @Override public int getUses() { return 1400; }
        @Override public float getSpeed() { return 8.5F; }
        @Override public float getAttackDamageBonus() { return 3.5F; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
        @Override public int getEnchantmentValue() { return 16; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(VENUSITA.get()); }
    };

    public static final DeferredItem<SwordItem> ESPADA = ITEMS.register("espada_venusita",
            () -> new EspadaVenusita(TIER_VENUSITA, new Item.Properties().fireResistant()
                    .attributes(SwordItem.createAttributes(TIER_VENUSITA, 3, -2.4F))));
    public static final DeferredItem<Item> PISTOLA = ITEMS.register("pistola_plasma",
            () -> new PistolaPlasma(new Item.Properties().durability(300).fireResistant()));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TRAJE = MATERIALES.register("traje_espacial",
            () -> new ArmorMaterial(Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 2);
                m.put(ArmorItem.Type.LEGGINGS, 5);
                m.put(ArmorItem.Type.CHESTPLATE, 6);
                m.put(ArmorItem.Type.HELMET, 2);
                m.put(ArmorItem.Type.BODY, 5);
            }), 14, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(VENUSITA.get()),
                    List.of(new ArmorMaterial.Layer(NavesMod.id("traje_espacial"))), 1.0F, 0.05F));

    public static final DeferredItem<ArmorItem> CASCO = armadura("casco_espacial", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> PECHERA = armadura("pechera_espacial", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> PANTALONES = armadura("pantalones_espaciales", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOTAS = armadura("botas_espaciales", ArmorItem.Type.BOOTS);

    private static DeferredItem<ArmorItem> armadura(String name, ArmorItem.Type tipo) {
        return ITEMS.register(name, () -> new ArmorItem(TRAJE, tipo, new Item.Properties().durability(tipo.getDurability(25)).fireResistant()));
    }

    // ------------------------------------------------------------------ mobs
    public static final DeferredHolder<EntityType<?>, EntityType<Escorpion>> ESCORPION = ENTITIES.register("escorpion_azufre",
            () -> EntityType.Builder.<Escorpion>of(Escorpion::new, MobCategory.MONSTER).sized(1.3F, 0.9F).fireImmune()
                    .clientTrackingRange(8).build("escorpion_azufre"));
    public static final DeferredHolder<EntityType<?>, EntityType<MedusaAcida>> MEDUSA = ENTITIES.register("medusa_acida",
            () -> EntityType.Builder.<MedusaAcida>of(MedusaAcida::new, MobCategory.MONSTER).sized(1.0F, 2.0F).fireImmune()
                    .clientTrackingRange(8).build("medusa_acida"));

    public static final DeferredHolder<EntityType<?>, EntityType<GolemBasalto>> GOLEM = ENTITIES.register("golem_basalto",
            () -> EntityType.Builder.<GolemBasalto>of(GolemBasalto::new, MobCategory.MONSTER).sized(1.6F, 2.6F).fireImmune()
                    .clientTrackingRange(10).build("golem_basalto"));
    public static final DeferredHolder<EntityType<?>, EntityType<AveCeniza>> AVE = ENTITIES.register("ave_ceniza",
            () -> EntityType.Builder.<AveCeniza>of(AveCeniza::new, MobCategory.MONSTER).sized(1.2F, 0.6F).fireImmune()
                    .clientTrackingRange(10).build("ave_ceniza"));
    public static final DeferredHolder<EntityType<?>, EntityType<GusanoAzufre>> GUSANO = ENTITIES.register("gusano_azufre",
            () -> EntityType.Builder.<GusanoAzufre>of(GusanoAzufre::new, MobCategory.MONSTER).sized(0.6F, 0.45F).fireImmune()
                    .clientTrackingRange(8).build("gusano_azufre"));

    public static final DeferredItem<Item> HUEVO_GOLEM = ITEMS.register("huevo_golem",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(GOLEM, 0x2E2B2D, 0xFF6A1A, new Item.Properties()));
    public static final DeferredItem<Item> HUEVO_AVE = ITEMS.register("huevo_ave",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(AVE, 0x5C5A57, 0xFFB347, new Item.Properties()));
    public static final DeferredItem<Item> HUEVO_GUSANO = ITEMS.register("huevo_gusano",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(GUSANO, 0xE8D33A, 0x8A6B12, new Item.Properties()));
    public static final DeferredItem<Item> HUEVO_ESCORPION = ITEMS.register("huevo_escorpion",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ESCORPION, 0xD9A62E, 0x5A3C12, new Item.Properties()));
    public static final DeferredItem<Item> HUEVO_MEDUSA = ITEMS.register("huevo_medusa",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(MEDUSA, 0x9B5CFF, 0x64FFD8, new Item.Properties()));

    // ------------------------------------------------------------------ estructuras
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> RUINA = FEATURES.register("ruina_venus",
            () -> new RuinaVenus(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> NAVE_ESTRELLADA = FEATURES.register("nave_estrellada",
            () -> new NaveEstrellada(NoneFeatureConfiguration.CODEC));

    public static void registrar(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MATERIALES.register(bus);
        FEATURES.register(bus);
    }
}

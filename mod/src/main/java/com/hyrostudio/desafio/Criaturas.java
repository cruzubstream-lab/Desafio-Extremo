package com.hyrostudio.desafio;

import com.hyrostudio.desafio.entidades.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Criaturas del mod: yōkai y jefes. */
public final class Criaturas {
    private Criaturas() {}

    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(Registries.ENTITY_TYPE, DesafioMod.MODID);

    // ------------------------------------------------------------------ yōkai
    public static final DeferredHolder<EntityType<?>, EntityType<Yokai.Oni>> ONI = ENTIDADES.register("oni",
            () -> EntityType.Builder.of(Yokai.Oni::new, MobCategory.MONSTER).sized(1.0F, 2.9F).clientTrackingRange(10).build("oni"));
    public static final DeferredHolder<EntityType<?>, EntityType<Yokai.Tengu>> TENGU = ENTIDADES.register("tengu",
            () -> EntityType.Builder.of(Yokai.Tengu::new, MobCategory.MONSTER).sized(0.7F, 2.2F).clientTrackingRange(10).build("tengu"));
    public static final DeferredHolder<EntityType<?>, EntityType<Yokai.Kappa>> KAPPA = ENTIDADES.register("kappa",
            () -> EntityType.Builder.of(Yokai.Kappa::new, MobCategory.MONSTER).sized(0.7F, 1.5F).clientTrackingRange(10).build("kappa"));
    public static final DeferredHolder<EntityType<?>, EntityType<Yokai.Yurei>> YUREI = ENTIDADES.register("yurei",
            () -> EntityType.Builder.of(Yokai.Yurei::new, MobCategory.MONSTER).sized(0.7F, 2.0F).clientTrackingRange(10).build("yurei"));
    public static final DeferredHolder<EntityType<?>, EntityType<Yokai.Gaki>> GAKI = ENTIDADES.register("gaki",
            () -> EntityType.Builder.of(Yokai.Gaki::new, MobCategory.MONSTER).sized(0.7F, 1.7F).clientTrackingRange(10).build("gaki"));
    public static final DeferredHolder<EntityType<?>, EntityType<Yokai.HijaJorogumo>> HIJA_JOROGUMO = ENTIDADES.register("hija_jorogumo",
            () -> EntityType.Builder.of(Yokai.HijaJorogumo::new, MobCategory.MONSTER).sized(1.3F, 1.1F).clientTrackingRange(10).build("hija_jorogumo"));

    // ------------------------------------------------------------------ jefes
    public static final DeferredHolder<EntityType<?>, EntityType<Jefes.Shuten>> SHUTEN = ENTIDADES.register("shuten",
            () -> EntityType.Builder.of(Jefes.Shuten::new, MobCategory.MONSTER).sized(2.2F, 6.2F).fireImmune().clientTrackingRange(16).build("shuten"));
    public static final DeferredHolder<EntityType<?>, EntityType<Jefes.Tamamo>> TAMAMO = ENTIDADES.register("tamamo",
            () -> EntityType.Builder.of(Jefes.Tamamo::new, MobCategory.MONSTER).sized(2.0F, 2.8F).fireImmune().clientTrackingRange(16).build("tamamo"));
    public static final DeferredHolder<EntityType<?>, EntityType<Jefes.Jorogumo>> JOROGUMO = ENTIDADES.register("jorogumo",
            () -> EntityType.Builder.of(Jefes.Jorogumo::new, MobCategory.MONSTER).sized(3.2F, 3.5F).fireImmune().clientTrackingRange(16).build("jorogumo"));
    public static final DeferredHolder<EntityType<?>, EntityType<Jefes.Orochi>> OROCHI = ENTIDADES.register("orochi",
            () -> EntityType.Builder.of(Jefes.Orochi::new, MobCategory.MONSTER).sized(5.0F, 6.0F).fireImmune().clientTrackingRange(20).build("orochi"));

    // ------------------------------------------------------------------ huevos (para el staff)
    static {
        huevo("oni", ONI, 0xB3231F, 0xE3A21A);
        huevo("tengu", TENGU, 0xD42A2A, 0x1A1A1A);
        huevo("kappa", KAPPA, 0x3E8E41, 0x5B4A2A);
        huevo("yurei", YUREI, 0xF4F4F4, 0x0A0A0A);
        huevo("gaki", GAKI, 0x7A6A55, 0xFF6A00);
        huevo("hija_jorogumo", HIJA_JOROGUMO, 0x2A1F33, 0x9C6BD6);
        huevo("shuten", SHUTEN, 0x7A0E14, 0xE8E8E8);
        huevo("tamamo", TAMAMO, 0xF4ECD8, 0xC8102E);
        huevo("jorogumo", JOROGUMO, 0x1B1B22, 0xE3B21A);
        huevo("orochi", OROCHI, 0x1E5B2A, 0xFF2A2A);
    }

    private static void huevo(String id, Supplier<? extends EntityType<? extends Mob>> tipo, int a, int b) {
        Objetos.ITEMS.register(id + "_huevo", () -> new DeferredSpawnEggItem(tipo, a, b, new Item.Properties()));
    }

    public static void atributos(EntityAttributeCreationEvent e) {
        e.put(ONI.get(), Yokai.Oni.atributos().build());
        e.put(TENGU.get(), Yokai.Tengu.atributos().build());
        e.put(KAPPA.get(), Yokai.Kappa.atributos().build());
        e.put(YUREI.get(), Yokai.Yurei.atributos().build());
        e.put(GAKI.get(), Yokai.Gaki.atributos().build());
        e.put(HIJA_JOROGUMO.get(), Yokai.HijaJorogumo.atributos().build());
        e.put(SHUTEN.get(), Jefes.Shuten.atributos().build());
        e.put(TAMAMO.get(), Jefes.Tamamo.atributos().build());
        e.put(JOROGUMO.get(), Jefes.Jorogumo.atributos().build());
        e.put(OROCHI.get(), Jefes.Orochi.atributos().build());
    }

    public static void apariciones(RegisterSpawnPlacementsEvent e) {
        reg(e, ONI.get()); reg(e, TENGU.get()); reg(e, KAPPA.get());
        reg(e, YUREI.get()); reg(e, GAKI.get()); reg(e, HIJA_JOROGUMO.get());
    }

    private static <T extends Monster> void reg(RegisterSpawnPlacementsEvent e, EntityType<T> t) {
        e.register(t, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}

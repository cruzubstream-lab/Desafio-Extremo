package com.hyrostudio.naves.japon;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Estructuras japonesas con botin repartidas por el mundo normal. */
public final class Japon {
    private Japon() {}

    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NavesMod.MODID);

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> CASA = FEATURES.register("casa_leyenda", () -> new CasaLeyenda(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> SANTUARIO = FEATURES.register("santuario", () -> new Santuario(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> PAGODA = FEATURES.register("pagoda", () -> new Pagoda(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> VILLA = FEATURES.register("villa_japonesa", () -> new VillaJaponesa(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> TEMPLO = FEATURES.register("templo_oni", () -> new TemploOni(NoneFeatureConfiguration.CODEC));

    public static void registrar(IEventBus bus) {
        FEATURES.register(bus);
    }

    /** Busca el suelo; null si es agua, lava, hojas o un desnivel muy grande. */
    static BlockPos suelo(WorldGenLevel l, BlockPos o) {
        BlockPos p = o;
        for (int i = 0; i < 40 && !l.isEmptyBlock(p) && p.getY() < l.getMaxBuildHeight() - 30; i++) p = p.above();
        for (int i = 0; i < 60 && l.isEmptyBlock(p.below()) && p.getY() > l.getMinBuildHeight() + 10; i++) p = p.below();
        var abajo = l.getBlockState(p.below());
        if (!abajo.getFluidState().isEmpty() || abajo.is(BlockTags.LEAVES) || abajo.is(BlockTags.LOGS)) return null;
        // terreno mas o menos plano en las esquinas
        int[] h = new int[4];
        int i = 0;
        for (int dx : new int[]{-6, 6})
            for (int dz : new int[]{-6, 6}) {
                BlockPos q = p.offset(dx, 0, dz);
                int y = 0;
                while (y < 8 && !l.isEmptyBlock(q.above(y))) y++;
                while (y > -8 && l.isEmptyBlock(q.above(y - 1))) y--;
                if (!l.getFluidState(q.above(y - 1)).isEmpty()) return null;
                h[i++] = y;
            }
        for (int v : h) if (Math.abs(v) > 5) return null;
        return p;
    }
}

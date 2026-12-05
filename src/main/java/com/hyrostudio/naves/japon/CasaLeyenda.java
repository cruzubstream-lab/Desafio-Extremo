package com.hyrostudio.naves.japon;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Casa de la leyenda: minka japonesa con tejado curvo, tatami, faroles, cerezo y cofre con botin. */
public class CasaLeyenda extends Feature<NoneFeatureConfiguration> {
    public CasaLeyenda(Codec<NoneFeatureConfiguration> c) { super(c); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = Japon.suelo(ctx.level(), ctx.origin());
        if (o == null) return false;
        Obra b = new Obra(ctx.level(), o, ctx.random());
        BlockState piedra = Blocks.STONE_BRICKS.defaultBlockState();
        b.base(-7, -6, 7, 9, 11, piedra, Blocks.COBBLESTONE.defaultBlockState());
        // engawa (pasillo de madera) y suelo de tatami
        b.fill(-6, 0, -5, 6, 0, 5, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        b.fill(-5, 0, -4, 5, 0, 4, Blocks.SPRUCE_PLANKS);
        b.fill(-4, 0, -3, 4, 0, 3, Blocks.BAMBOO_MOSAIC);
        // paredes: abajo madera, arriba shoji blanco
        b.fill(-5, 1, -4, 5, 1, 4, Blocks.SPRUCE_PLANKS);
        b.fill(-5, 2, -4, 5, 3, 4, Blocks.WHITE_TERRACOTTA);
        b.fill(-4, 1, -3, 4, 4, 3, Blocks.AIR);
        // postes y vigas oscuras
        BlockState poste = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        for (int x : new int[]{-5, -2, 2, 5}) for (int z : new int[]{-4, 4}) b.fill(x, 1, z, x, 4, z, poste);
        for (int z : new int[]{-1, 1}) for (int x : new int[]{-5, 5}) b.fill(x, 1, z, x, 4, z, poste);
        b.fill(-5, 4, -4, 5, 4, -4, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        b.fill(-5, 4, 4, 5, 4, 4, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        b.fill(-5, 4, -4, -5, 4, 4, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        b.fill(5, 4, -4, 5, 4, 4, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        b.fill(-5, 4, 0, 5, 4, 0, Blocks.DARK_OAK_PLANKS);
        // ventanas de celosia
        BlockState celosia = Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true);
        for (int x : new int[]{-4, -3, 3, 4}) {
            b.set(x, 2, 4, celosia.setValue(TrapDoorBlock.FACING, Direction.NORTH));
            b.set(x, 2, -4, celosia.setValue(TrapDoorBlock.FACING, Direction.SOUTH));
        }
        b.set(-5, 2, -3, celosia.setValue(TrapDoorBlock.FACING, Direction.EAST));
        b.set(5, 2, 3, celosia.setValue(TrapDoorBlock.FACING, Direction.WEST));
        // puerta corredera (doble)
        b.puerta(0, 1, 4, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.set(-1, 1, 4, Blocks.AIR); b.set(-1, 2, 4, Blocks.AIR); b.set(1, 1, 4, Blocks.AIR); b.set(1, 2, 4, Blocks.AIR);
        b.set(1, 1, 4, Blocks.SPRUCE_PLANKS);
        b.set(-1, 1, 4, Blocks.SPRUCE_PLANKS);
        // relleno de los hastiales y tejado curvo de tejas oscuras
        for (int y = 5; y <= 9; y++) {
            int a = 9 - y;
            b.fill(-5, y, -a, -5, y, a, Blocks.DARK_OAK_PLANKS);
            b.fill(5, y, -a, 5, y, a, Blocks.DARK_OAK_PLANKS);
        }
        b.tejado(-7, 7, -6, 6, 4, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES.defaultBlockState());
        b.fill(-7, 11, 0, 7, 11, 0, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        // interior
        b.farolColgante(-3, 3, 0);
        b.farolColgante(3, 3, 0);
        b.cofre(-4, 1, -3, "casa_leyenda", Direction.SOUTH);
        if (b.r.nextBoolean()) b.cofre(4, 1, -3, "casa_leyenda", Direction.SOUTH);
        else b.set(4, 1, -3, Blocks.BARREL);
        b.set(-4, 1, -2, Blocks.BARREL);
        b.set(4, 1, -2, Blocks.SMOKER);
        b.set(0, 1, -1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));   // mesa baja
        b.set(-4, 1, 3, Blocks.POTTED_BAMBOO);
        b.set(4, 1, 3, Blocks.POTTED_CHERRY_SAPLING);
        b.set(0, 1, -3, Blocks.LOOM);
        // jardin: toros, sendero y cerezo
        b.toro(-3, 7);
        b.toro(3, 7);
        b.fill(-1, -1, 5, 1, -1, 9, Blocks.GRAVEL);
        b.fill(0, -1, 5, 0, -1, 9, Blocks.STONE_BRICKS);
        b.cerezo(-7, 8);
        if (b.r.nextBoolean()) b.cerezo(7, -7);
        return true;
    }
}

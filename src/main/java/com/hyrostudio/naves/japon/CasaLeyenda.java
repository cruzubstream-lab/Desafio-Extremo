package com.hyrostudio.naves.japon;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Casa de la leyenda (grande): minka japonesa de dos salas con tejado curvo, tatami, faroles, jardín con cerezos,
 * cofres con botín, un Guía de misiones dentro y rōnin vigilando la entrada.
 */
public class CasaLeyenda extends Feature<NoneFeatureConfiguration> {
    public CasaLeyenda(Codec<NoneFeatureConfiguration> c) { super(c); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = Japon.suelo(ctx.level(), ctx.origin());
        if (o == null) return false;
        Obra b = new Obra(ctx.level(), o, ctx.random());
        BlockState piedra = Blocks.STONE_BRICKS.defaultBlockState();
        b.base(-12, -10, 12, 13, 16, piedra, Blocks.COBBLESTONE.defaultBlockState());
        // engawa (pasillo de madera) alrededor y suelo de tatami
        b.fill(-10, 0, -8, 10, 0, 8, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        b.fill(-9, 0, -7, 9, 0, 7, Blocks.SPRUCE_PLANKS);
        b.fill(-8, 0, -6, 8, 0, 6, Blocks.BAMBOO_MOSAIC);
        // paredes: abajo madera, arriba shoji blanco
        b.fill(-9, 1, -7, 9, 1, 7, Blocks.SPRUCE_PLANKS);
        b.fill(-9, 2, -7, 9, 4, 7, Blocks.WHITE_TERRACOTTA);
        b.fill(-8, 1, -6, 8, 5, 6, Blocks.AIR);
        // tabique central con paso
        b.fill(0, 1, -6, 0, 4, 6, Blocks.WHITE_TERRACOTTA);
        b.fill(0, 1, -1, 0, 3, 1, Blocks.AIR);
        // postes y vigas oscuras
        BlockState poste = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        for (int x : new int[]{-9, -5, 0, 5, 9}) for (int z : new int[]{-7, 7}) b.fill(x, 1, z, x, 5, z, poste);
        for (int z : new int[]{-3, 0, 3}) for (int x : new int[]{-9, 9}) b.fill(x, 1, z, x, 5, z, poste);
        BlockState vigaX = poste.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState vigaZ = poste.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        b.fill(-9, 5, -7, 9, 5, -7, vigaX);
        b.fill(-9, 5, 7, 9, 5, 7, vigaX);
        b.fill(-9, 5, -7, -9, 5, 7, vigaZ);
        b.fill(9, 5, -7, 9, 5, 7, vigaZ);
        b.fill(-9, 5, 0, 9, 5, 0, Blocks.DARK_OAK_PLANKS);
        b.fill(0, 5, -7, 0, 5, 7, Blocks.DARK_OAK_PLANKS);
        // ventanas de celosia
        BlockState celosia = Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true);
        for (int x : new int[]{-7, -6, -3, 3, 6, 7}) {
            b.set(x, 3, 7, celosia.setValue(TrapDoorBlock.FACING, Direction.NORTH));
            b.set(x, 3, -7, celosia.setValue(TrapDoorBlock.FACING, Direction.SOUTH));
        }
        for (int z : new int[]{-5, 5}) {
            b.set(-9, 3, z, celosia.setValue(TrapDoorBlock.FACING, Direction.EAST));
            b.set(9, 3, z, celosia.setValue(TrapDoorBlock.FACING, Direction.WEST));
        }
        // puertas: principal al frente y una trasera
        b.puerta(-4, 1, 7, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.puerta(4, 1, 7, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.puerta(-4, 1, -7, Blocks.SPRUCE_DOOR, Direction.NORTH);
        // hastiales y tejado curvo de tejas oscuras (dos aguas a lo largo de X)
        for (int y = 6; y <= 13; y++) {
            int a = 13 - y;
            b.fill(-9, y, -a, -9, y, a, Blocks.DARK_OAK_PLANKS);
            b.fill(9, y, -a, 9, y, a, Blocks.DARK_OAK_PLANKS);
        }
        b.tejado(-11, 11, -9, 9, 5, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES.defaultBlockState());
        b.fill(-11, 15, 0, 11, 15, 0, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        b.set(-11, 15, 0, Blocks.DEEPSLATE_TILES);
        b.set(11, 15, 0, Blocks.DEEPSLATE_TILES);
        // interior: sala de estar (izquierda) y sala del tesoro (derecha)
        for (int x : new int[]{-6, -3, 3, 6}) for (int z : new int[]{-3, 3}) b.farolColgante(x, 4, z);
        b.cofre(-8, 1, -6, "casa_leyenda", Direction.SOUTH);
        b.cofre(8, 1, -6, "casa_leyenda", Direction.SOUTH);
        if (b.r.nextBoolean()) b.cofre(8, 1, 6, "casa_leyenda", Direction.NORTH);
        else b.set(8, 1, 6, Blocks.BARREL);
        b.set(-8, 1, -5, Blocks.BARREL);
        b.set(-8, 1, 6, Blocks.SMOKER);
        b.set(-7, 1, 6, Blocks.CRAFTING_TABLE);
        for (int x = -6; x <= -3; x++)
            b.set(x, 1, -1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));   // mesa baja
        b.set(-5, 1, -6, Blocks.LOOM);
        b.set(-2, 1, -6, Blocks.POTTED_BAMBOO);
        b.set(2, 1, -6, Blocks.POTTED_CHERRY_SAPLING);
        b.set(5, 1, -6, Blocks.BOOKSHELF);
        b.set(6, 1, -6, Blocks.BOOKSHELF);
        b.set(5, 2, -6, Blocks.BOOKSHELF);
        b.set(6, 2, -6, Blocks.LECTERN);
        b.set(3, 1, 6, Blocks.POTTED_AZALEA_BUSH);
        // jardin delantero: toros, sendero, estanque y cerezos
        b.toro(-6, 11);
        b.toro(6, 11);
        b.toro(-2, 12);
        b.toro(2, 12);
        b.fill(-5, -1, 8, -3, -1, 13, Blocks.GRAVEL);
        b.fill(3, -1, 8, 5, -1, 13, Blocks.GRAVEL);
        b.fill(-4, -1, 8, -4, -1, 13, Blocks.STONE_BRICKS);
        b.fill(4, -1, 8, 4, -1, 13, Blocks.STONE_BRICKS);
        b.fill(-1, -1, 9, 1, -1, 11, Blocks.WATER);
        b.cerezo(-11, 11);
        b.cerezo(11, -9);
        if (b.r.nextBoolean()) b.cerezo(11, 11);
        // habitantes: guía de misiones dentro y guardianes fuera
        b.guia(-6, 1, 2);
        b.ronin(-8, 0, 11);
        b.ronin(8, 0, 11);
        b.arquero(0, 0, 13);
        return true;
    }
}

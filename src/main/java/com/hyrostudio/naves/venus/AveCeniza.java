package com.hyrostudio.naves.venus;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;

/** Ave de ceniza: planea sobre Venus y cae en picado. Su golpe te prende fuego y te ciega con ceniza. */
public class AveCeniza extends Phantom {
    public AveCeniza(EntityType<? extends Phantom> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    @Override
    protected boolean isSunBurnTick() {
        return false;
    }
}

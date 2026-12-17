package com.storagewars.shell;

import net.minecraft.class_1299;
import net.minecraft.class_1314;
import net.minecraft.class_1937;
import net.minecraft.class_2940;
import net.minecraft.class_2943;
import net.minecraft.class_2945;

/**
 * Player-model AI Contestant entity for Storage Wars (auction promenade, warehouse looting, and PvP Battle Royale).
 */
public class SwBotEntity extends class_1314 {
    public static final class_2940<Integer> DATA_SKIN_IDX =
            class_2945.method_12791(SwBotEntity.class, class_2943.field_13327);

    public SwBotEntity(class_1299<? extends class_1314> entityType, class_1937 world) {
        super(entityType, world);
    }

    @Override
    protected void method_5693() {
        super.method_5693();
        this.field_6011.method_12784(DATA_SKIN_IDX, 0);
    }

    public int getSkinIndex() {
        return this.field_6011.method_12789(DATA_SKIN_IDX);
    }

    public void setSkinIndex(int idx) {
        this.field_6011.method_12778(DATA_SKIN_IDX, Math.max(0, idx));
    }

    @Override
    public boolean method_5974(double distanceSquared) {
        return false; // never despawn naturally while match runs
    }
}

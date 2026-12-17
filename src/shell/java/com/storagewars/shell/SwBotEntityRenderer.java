package com.storagewars.shell;

import net.minecraft.class_1268;
import net.minecraft.class_1799;
import net.minecraft.class_2960;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_5602;
import net.minecraft.class_5617;
import net.minecraft.class_572;
import net.minecraft.class_591;
import net.minecraft.class_927;
import net.minecraft.class_970;
import net.minecraft.class_989;

public class SwBotEntityRenderer extends class_927<SwBotEntity, class_591<SwBotEntity>> {
    private static final class_2960[] PLAYER_SKINS = {
            new class_2960("minecraft", "textures/entity/player/wide/steve.png"),
            new class_2960("minecraft", "textures/entity/player/slim/alex.png"),
            new class_2960("minecraft", "textures/entity/player/wide/ari.png"),
            new class_2960("minecraft", "textures/entity/player/wide/kai.png"),
            new class_2960("minecraft", "textures/entity/player/wide/noor.png"),
            new class_2960("minecraft", "textures/entity/player/wide/sunny.png")
    };

    private final class_591<SwBotEntity> wideModel;
    private final class_591<SwBotEntity> slimModel;

    public SwBotEntityRenderer(class_5617.class_5618 ctx) {
        super(ctx, new class_591<>(ctx.method_32167(class_5602.field_27577), false), 0.5f);
        this.wideModel = this.field_4737;
        this.slimModel = new class_591<>(ctx.method_32167(class_5602.field_27581), true);
        this.method_4046(new class_970<>(
                this,
                new class_572<>(ctx.method_32167(class_5602.field_27579)),
                new class_572<>(ctx.method_32167(class_5602.field_27580)),
                ctx.method_48481()
        ));
        this.method_4046(new class_989<>(this, ctx.method_43338()));
    }

    @Override
    public class_2960 method_3931(SwBotEntity entity) {
        int idx = Math.floorMod(entity.getSkinIndex(), PLAYER_SKINS.length);
        return PLAYER_SKINS[idx];
    }

    @Override
    public void method_4072(SwBotEntity entity, float yaw, float tickDelta, class_4587 matrices, class_4597 consumers, int light) {
        int idx = Math.floorMod(entity.getSkinIndex(), PLAYER_SKINS.length);
        class_591<SwBotEntity> active = (idx == 1) ? slimModel : wideModel;
        this.field_4737 = active;

        class_1799 main = entity.method_5998(class_1268.field_5808);
        class_1799 off = entity.method_5998(class_1268.field_5810);
        active.field_3399 = main.method_7960() ? class_572.class_573.field_3409 : class_572.class_573.field_3410;
        active.field_3395 = off.method_7960() ? class_572.class_573.field_3409 : class_572.class_573.field_3410;

        super.method_4072(entity, yaw, tickDelta, matrices, consumers, light);
    }

    @Override
    protected boolean method_4071(SwBotEntity entity) {
        return entity.method_16914();
    }
}

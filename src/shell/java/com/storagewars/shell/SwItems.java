package com.storagewars.shell;

import net.minecraft.class_1268;
import net.minecraft.class_1271;
import net.minecraft.class_1657;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1937;
import net.minecraft.class_2378;
import net.minecraft.class_2960;
import net.minecraft.class_3222;
import net.minecraft.class_7923;

/**
 * Static registry items hosted in shell mod JAR. Delegates use-actions to the live SwHotEngine.
 */
public final class SwItems {
    private SwItems() {}

    public static void registerAll() {
        SwBridge.HOST_TABLET = reg("host_tablet", new HostTabletItem(new class_1792.class_1793().method_7889(1)));
        SwBridge.LOT_WAND = reg("lot_wand", new class_1792(new class_1792.class_1793().method_7889(1)));
        SwBridge.CASH_100 = reg("cash_100", new CashCheckItem(100, new class_1792.class_1793().method_7889(64)));
        SwBridge.CASH_300 = reg("cash_300", new CashCheckItem(300, new class_1792.class_1793().method_7889(64)));
        SwBridge.CASH_500 = reg("cash_500", new CashCheckItem(500, new class_1792.class_1793().method_7889(64)));
    }

    private static class_1792 reg(String name, class_1792 item) {
        return class_2378.method_10230(class_7923.field_41178, new class_2960(SwBridge.MOD_ID, name), item);
    }

    public static int getCashValue(class_1792 item) {
        if (item == SwBridge.CASH_100) return 100;
        if (item == SwBridge.CASH_300) return 300;
        if (item == SwBridge.CASH_500) return 500;
        return 0;
    }

    public static class CashCheckItem extends class_1792 {
        private final int value;

        public CashCheckItem(int value, class_1793 settings) {
            super(settings);
            this.value = value;
        }

        public int getValue() {
            return value;
        }

        @Override
        public class_1271<class_1799> method_7836(class_1937 world, class_1657 user, class_1268 hand) {
            class_1799 stack = user.method_5998(hand);
            if (!world.field_9236 && user instanceof class_3222 sp && SwBridge.getEngine() != null) {
                if (SwBridge.getEngine().redeemCashStack(sp, stack)) {
                    return class_1271.method_22427(stack);
                }
            }
            return class_1271.method_22430(stack);
        }
    }

    public static class HostTabletItem extends class_1792 {
        public HostTabletItem(class_1793 settings) {
            super(settings);
        }

        @Override
        public class_1271<class_1799> method_7836(class_1937 world, class_1657 user, class_1268 hand) {
            class_1799 stack = user.method_5998(hand);
            SwHotEngine eng = SwBridge.getEngine();
            if (eng != null) {
                if (world.field_9236) {
                    eng.requestOpenHostScreen();
                } else if (user instanceof class_3222 sp) {
                    eng.syncHostDossierTo(sp);
                }
            }
            return class_1271.method_22427(stack);
        }
    }
}

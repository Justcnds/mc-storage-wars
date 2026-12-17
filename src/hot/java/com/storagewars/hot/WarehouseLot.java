package com.storagewars.hot;

import net.minecraft.class_2338;
import net.minecraft.class_2350;

import java.util.UUID;

public class WarehouseLot {
    public enum LotStatus {
        UNOPENED,
        BIDDING,
        OPENING,
        SOLD_OPEN,
        PASSED
    }

    public int index;
    public String name;
    public class_2338 doorMin;
    public class_2338 doorMax;
    public class_2338 interiorMin;
    public class_2338 interiorMax;
    public class_2338 signPos;
    public class_2350 aisleFacing; // Direction from interior OUTWARD toward street aisle

    // Runtime round state
    public String personaId = "butcher";
    public int startPrice = 200;
    public LotStatus status = LotStatus.UNOPENED;
    public UUID buyerUuid = null;
    public String buyerName = "";
    public int soldPrice = 0;
    public long soldTick = 0L;
    public String rolledOutcome = ""; // Set ONLY when door actually opens!
    public int doorOpenLayer = 0;
    public boolean hiddenTrapTriggered = false;
    public UUID labelEntityUuid = null;

    public class_2338 getFrontStandPos() {
        int cx = (doorMin.method_10263() + doorMax.method_10263()) / 2;
        int cy = doorMin.method_10264();
        int cz = (doorMin.method_10260() + doorMax.method_10260()) / 2;
        return new class_2338(
                cx + aisleFacing.method_10148() * 3,
                cy,
                cz + aisleFacing.method_10165() * 3
        );
    }

    public boolean containsInterior(class_2338 pos) {
        return pos.method_10263() >= interiorMin.method_10263() && pos.method_10263() <= interiorMax.method_10263()
                && pos.method_10264() >= interiorMin.method_10264() && pos.method_10264() <= interiorMax.method_10264()
                && pos.method_10260() >= interiorMin.method_10260() && pos.method_10260() <= interiorMax.method_10260();
    }

    public boolean containsDoor(class_2338 pos) {
        return pos.method_10263() >= doorMin.method_10263() && pos.method_10263() <= doorMax.method_10263()
                && pos.method_10264() >= doorMin.method_10264() && pos.method_10264() <= doorMax.method_10264()
                && pos.method_10260() >= doorMin.method_10260() && pos.method_10260() <= doorMax.method_10260();
    }

    public int getDoorHeight() {
        return doorMax.method_10264() - doorMin.method_10264() + 1;
    }

    public class_2338 getInteriorCenterFloor() {
        return new class_2338(
                (interiorMin.method_10263() + interiorMax.method_10263()) / 2,
                interiorMin.method_10264(),
                (interiorMin.method_10260() + interiorMax.method_10260()) / 2
        );
    }
}

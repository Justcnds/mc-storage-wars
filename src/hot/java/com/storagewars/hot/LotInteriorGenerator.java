package com.storagewars.hot;

import com.storagewars.shell.SwBridge;
import com.storagewars.shell.SwItems;
import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1299;
import net.minecraft.class_1304;
import net.minecraft.class_1308;
import net.minecraft.class_1493;
import net.minecraft.class_1531;
import net.minecraft.class_1542;
import net.minecraft.class_1588;
import net.minecraft.class_1613;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1887;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_2398;
import net.minecraft.class_2487;
import net.minecraft.class_2512;
import net.minecraft.class_2561;
import net.minecraft.class_2586;
import net.minecraft.class_2595;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3414;
import net.minecraft.class_3419;
import net.minecraft.class_3719;
import net.minecraft.class_6880;
import net.minecraft.class_7923;
import net.minecraft.class_8113;

import java.util.*;

/**
 * Controls roller-shutter doors, street TextDisplay signs, architectural Yuushya/HWG themed
 * warehouse staging (9x4x5 local room grid), loot containers, and surprise events.
 */
public final class LotInteriorGenerator {

    public enum OutcomeTier {
        JACKPOT_CASH("暴富回本仓", 0xFFFFD147),
        COMBAT_GEAR("纯军备发育仓", 0xFF4ADE80),
        BROKE_JUNK("血亏穷鬼仓", 0xFFA1A1AA),
        SURPRISE_EVENT("突发奇遇仓", 0xFFD96BFF);

        public final String label;
        public final int color;

        OutcomeTier(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    private LotInteriorGenerator() {}

    public static class_2680 blockState(String id, String propKey, String propVal) {
        if (propKey == null) return blockState(id, Collections.emptyMap());
        return blockState(id, Map.of(propKey, propVal));
    }

    public static class_2680 blockState(String id, Map<String, String> propsMap) {
        class_2960 rl = class_2960.method_12829(id);
        if (rl == null || !class_7923.field_41175.method_10250(rl)) {
            return null;
        }
        if (propsMap == null || propsMap.isEmpty()) {
            return class_7923.field_41175.method_10223(rl).method_9564();
        }
        class_2487 tag = new class_2487();
        tag.method_10582("Name", id);
        class_2487 props = new class_2487();
        for (Map.Entry<String, String> e : propsMap.entrySet()) {
            props.method_10582(e.getKey(), e.getValue());
        }
        tag.method_10566("Properties", props);
        try {
            return class_2512.method_10681(class_7923.field_41175.method_46772(), tag);
        } catch (Throwable t) {
            return class_7923.field_41175.method_10223(rl).method_9564();
        }
    }

    public static class_2680 blockOrFallback(String preferredId, String fallbackId, Map<String, String> props) {
        class_2680 st = blockState(preferredId, props);
        if (st != null) return st;
        st = blockState(fallbackId, props);
        if (st != null) return st;
        return blockState(fallbackId, Collections.emptyMap());
    }

    public static class_2680 blockOrFallback(String preferredId, String fallbackId, String propKey, String propVal) {
        Map<String, String> m = propKey == null ? Collections.emptyMap() : Map.of(propKey, propVal);
        return blockOrFallback(preferredId, fallbackId, m);
    }

    public static class_1799 item(String id, int count) {
        class_2960 rl = class_2960.method_12829(id);
        if (rl == null || !class_7923.field_41178.method_10250(rl)) {
            return class_1799.field_8037;
        }
        return new class_1799(class_7923.field_41178.method_10223(rl), count);
    }

    public static class_1799 itemOrFallback(String preferredId, String fallbackId, int count) {
        class_1799 st = item(preferredId, count);
        return !st.method_7960() ? st : item(fallbackId, count);
    }

    public static class_1799 enchantedItem(String id, Map<String, Integer> enchants) {
        class_1799 st = item(id, 1);
        if (st.method_7960()) return st;
        for (Map.Entry<String, Integer> e : enchants.entrySet()) {
            class_2960 erl = class_2960.method_12829("minecraft:" + e.getKey());
            class_1887 ench = erl != null ? class_7923.field_41176.method_10223(erl) : null;
            if (ench != null) {
                st.method_7978(ench, e.getValue());
            }
        }
        return st;
    }

    public static class_1799 potion(String potionType, boolean splash) {
        class_1799 st = item(splash ? "minecraft:splash_potion" : "minecraft:potion", 1);
        st.method_7948().method_10582("Potion", "minecraft:" + potionType);
        return st;
    }

    public static void playSound(class_3218 world, class_2338 pos, String soundId, float vol, float pitch) {
        try {
            class_3414 ev = class_3414.method_47908(new class_2960("minecraft", soundId));
            world.method_8465(null, pos.method_10263() + 0.5, pos.method_10264() + 0.5, pos.method_10260() + 0.5,
                    class_6880.method_40223(ev), class_3419.field_15250, vol, pitch, 1L);
        } catch (Throwable ignored) {}
    }

    public static void closeDoorAndClearInterior(class_3218 world, WarehouseLot lot) {
        clearInterior(world, lot);
        fillDoorLayerRange(world, lot, 0, lot.getDoorHeight() - 1, false);
        lot.doorOpenLayer = 0;
        lot.hiddenTrapTriggered = false;
        updateStreetDisplay(world, lot);
    }

    public static void clearInterior(class_3218 world, WarehouseLot lot) {
        for (int x = lot.interiorMin.method_10263(); x <= lot.interiorMax.method_10263(); x++) {
            for (int y = lot.interiorMin.method_10264(); y <= lot.interiorMax.method_10264(); y++) {
                for (int z = lot.interiorMin.method_10260(); z <= lot.interiorMax.method_10260(); z++) {
                    class_2338 p = new class_2338(x, y, z);
                    world.method_8652(p, class_2246.field_10124.method_9564(), 2);
                }
            }
        }
        class_238 box = new class_238(
                lot.interiorMin.method_10263() - 1, lot.interiorMin.method_10264() - 1, lot.interiorMin.method_10260() - 1,
                lot.interiorMax.method_10263() + 2, lot.interiorMax.method_10264() + 2, lot.interiorMax.method_10260() + 2
        );
        for (class_1297 e : world.method_8333(null, box, ent -> !(ent instanceof class_3222) && !(ent instanceof class_8113))) {
            e.method_31472();
        }
    }

    public static void fillDoorLayerRange(class_3218 world, WarehouseLot lot, int layerFrom, int layerTo, boolean openAir) {
        String doorFacing = lot.aisleFacing.name().toLowerCase(Locale.ROOT);
        class_2680 doorState = openAir
                ? class_2246.field_10124.method_9564()
                : blockOrFallback("yuushya:a_metal_blindwall_1", "minecraft:iron_block", "facing", doorFacing);

        for (int dy = Math.max(0, layerFrom); dy <= Math.min(lot.getDoorHeight() - 1, layerTo); dy++) {
            int y = lot.doorMin.method_10264() + dy;
            for (int x = lot.doorMin.method_10263(); x <= lot.doorMax.method_10263(); x++) {
                for (int z = lot.doorMin.method_10260(); z <= lot.doorMax.method_10260(); z++) {
                    world.method_8652(new class_2338(x, y, z), doorState, 2);
                }
            }
        }
    }

    public static void animateDoorStep(class_3218 world, WarehouseLot lot) {
        if (lot.doorOpenLayer >= lot.getDoorHeight()) return;
        int y = lot.doorMin.method_10264() + lot.doorOpenLayer;
        fillDoorLayerRange(world, lot, lot.doorOpenLayer, lot.doorOpenLayer, true);
        double cx = (lot.doorMin.method_10263() + lot.doorMax.method_10263()) * 0.5 + 0.5;
        double cz = (lot.doorMin.method_10260() + lot.doorMax.method_10260()) * 0.5 + 0.5;
        world.method_14199(class_2398.field_11203, cx, y + 0.4, cz, 12, 2.2, 0.2, 0.4, 0.02);
        try {
            world.method_8465(null, cx, y + 0.5, cz,
                    class_6880.method_40223(class_3414.method_47908(new class_2960("minecraft", "block.iron_door.open"))),
                    class_3419.field_15245, 0.8f, 0.9f + lot.doorOpenLayer * 0.12f, 1L);
        } catch (Throwable ignored) {}
        lot.doorOpenLayer++;
    }

    public static void setPeekCrack(class_3218 world, WarehouseLot lot, boolean openCrack) {
        fillDoorLayerRange(world, lot, 0, 0, openCrack);
        double cx = (lot.doorMin.method_10263() + lot.doorMax.method_10263()) * 0.5 + 0.5;
        double cz = (lot.doorMin.method_10260() + lot.doorMax.method_10260()) * 0.5 + 0.5;
        try {
            String snd = openCrack ? "block.piston.extend" : "block.piston.contract";
            world.method_8465(null, cx, lot.doorMin.method_10264() + 0.5, cz,
                    class_6880.method_40223(class_3414.method_47908(new class_2960("minecraft", snd))),
                    class_3419.field_15245, 0.9f, 1.0f, 1L);
        } catch (Throwable ignored) {}
    }

    public static void updateStreetDisplay(class_3218 world, WarehouseLot lot) {
        OwnerPersonaRegistry.Persona persona = OwnerPersonaRegistry.byId(lot.personaId);
        String statusStr;
        switch (lot.status) {
            case BIDDING -> statusStr = "§e▶ 正在竞拍!";
            case OPENING, SOLD_OPEN -> statusStr = "§a✔ 买家: " + lot.buyerName + " ($" + lot.soldPrice + ")";
            case PASSED -> statusStr = "§7✘ 已流拍";
            default -> statusStr = "§f起拍: §6$" + lot.startPrice + " §7| 待拍";
        }
        String jsonText = String.format(
                "{\"text\":\"#%d 前主人: %s\\n\",\"color\":\"gold\",\"bold\":true,\"extra\":[{\"text\":\"%s\",\"color\":\"white\",\"bold\":false}]}",
                lot.index, persona.displayName, statusStr
        );

        class_8113.class_8123 td = null;
        if (lot.labelEntityUuid != null) {
            class_1297 e = world.method_14190(lot.labelEntityUuid);
            if (e instanceof class_8113.class_8123 found && !e.method_31481()) {
                td = found;
            }
        }
        if (td == null) {
            class_238 box = new class_238(
                    lot.doorMin.method_10263() - 2, lot.doorMin.method_10264() - 1, lot.doorMin.method_10260() - 2,
                    lot.doorMax.method_10263() + 3, lot.doorMax.method_10264() + 4, lot.doorMax.method_10260() + 3
            );
            List<class_8113.class_8123> near = world.method_18467(class_8113.class_8123.class, box);
            if (!near.isEmpty()) {
                td = near.get(0);
                lot.labelEntityUuid = td.method_5667();
            }
        }
        if (td == null) {
            td = new class_8113.class_8123(class_1299.field_42457, world);
            double tx = (lot.doorMin.method_10263() + lot.doorMax.method_10263()) * 0.5 + 0.5 + lot.aisleFacing.method_10148() * 1.4;
            double ty = lot.doorMax.method_10264() + 1.2;
            double tz = (lot.doorMin.method_10260() + lot.doorMax.method_10260()) * 0.5 + 0.5 + lot.aisleFacing.method_10165() * 1.4;
            td.method_5814(tx, ty, tz);
            world.method_8649(td);
            lot.labelEntityUuid = td.method_5667();
        }
        float yaw = switch (lot.aisleFacing) {
            case field_11043 -> 180f;
            case field_11039 -> 90f;
            case field_11034 -> -90f;
            default -> 0f;
        };
        float oldYaw = td.method_36454();
        if (Math.abs(oldYaw - yaw) > 1.0f) {
            double px = td.method_23317();
            double py = td.method_23318();
            double pz = td.method_23321();
            class_2487 oldScale = tdNbtSafeTransform(td);
            td.method_31472();
            td = new class_8113.class_8123(class_1299.field_42457, world);
            td.method_5808(px, py, pz, yaw, 0f);
            world.method_8649(td);
            lot.labelEntityUuid = td.method_5667();
            class_2487 fresh = new class_2487();
            td.method_5647(fresh);
            if (oldScale != null) fresh.method_10566("transformation", oldScale);
            td.method_5651(fresh);
        }

        class_2487 nbt = new class_2487();
        td.method_5647(nbt);
        nbt.method_10582("text", jsonText);
        nbt.method_10582("billboard", "fixed");
        td.method_36456(yaw);
        td.method_36457(0f);
        net.minecraft.class_2499 rotList = new net.minecraft.class_2499();
        rotList.add(net.minecraft.class_2494.method_23244(yaw));
        rotList.add(net.minecraft.class_2494.method_23244(0f));
        nbt.method_10566("Rotation", rotList);
        nbt.method_10569("line_width", 320);
        nbt.method_10569("background", 0x60000000);
        if (!nbt.method_10545("transformation")) {
            class_2487 tr = new class_2487();
            net.minecraft.class_2499 sc = new net.minecraft.class_2499();
            sc.add(net.minecraft.class_2494.method_23244(2.2f));
            sc.add(net.minecraft.class_2494.method_23244(2.2f));
            sc.add(net.minecraft.class_2494.method_23244(2.2f));
            tr.method_10566("scale", sc);
            nbt.method_10566("transformation", tr);
        }
        td.method_5651(nbt);
        td.method_5808(td.method_23317(), td.method_23318(), td.method_23321(), yaw, 0f);
        td.method_5847(yaw);
    }

    private static class_2487 tdNbtSafeTransform(class_8113.class_8123 td) {
        try {
            class_2487 cur = new class_2487();
            td.method_5647(cur);
            if (cur.method_10545("transformation")) {
                return cur.method_10562("transformation").method_10553();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    // ==================== Local Room Coordinate Staging (w in [-4..4], h in [0..3], d in [0..4]) ====================

    private static class_2338 relPos(WarehouseLot lot, int w, int h, int d) {
        class_2350 into = lot.aisleFacing.method_10153();
        class_2350 right = into.method_10170();
        int doorCx = (lot.doorMin.method_10263() + lot.doorMax.method_10263()) / 2;
        int doorCz = (lot.doorMin.method_10260() + lot.doorMax.method_10260()) / 2;
        int x = doorCx + into.method_10148() * (d + 1) + right.method_10148() * w;
        int y = lot.interiorMin.method_10264() + h;
        int z = doorCz + into.method_10165() * (d + 1) + right.method_10165() * w;
        return new class_2338(x, y, z);
    }

    private static boolean placeRel(class_3218 world, WarehouseLot lot, int w, int h, int d, class_2680 state) {
        if (state == null) return false;
        class_2338 p = relPos(lot, w, h, d);
        if (!lot.containsInterior(p)) return false;
        return world.method_8652(p, state, 2);
    }

    private static void spawnDisplayArmorStand(
            class_3218 world, WarehouseLot lot, int w, int h, int d,
            String helmet, String chest, String legs, String boots, String mainHand) {
        class_2338 p = relPos(lot, w, h, d);
        if (!lot.containsInterior(p)) return;
        class_1531 stand = new class_1531(class_1299.field_6131, world);
        float yaw = switch (lot.aisleFacing) {
            case field_11043 -> 180f;
            case field_11039 -> 90f;
            case field_11034 -> -90f;
            default -> 0f;
        };
        stand.method_5808(p.method_10263() + 0.5, p.method_10264(), p.method_10260() + 0.5, yaw, 0f);
        stand.method_5684(true);
        if (helmet != null) stand.method_5673(class_1304.field_6169, item(helmet, 1));
        if (chest != null) stand.method_5673(class_1304.field_6174, item(chest, 1));
        if (legs != null) stand.method_5673(class_1304.field_6171, item(legs, 1));
        if (boots != null) stand.method_5673(class_1304.field_6172, item(boots, 1));
        if (mainHand != null) stand.method_5673(class_1304.field_6173, item(mainHand, 1));
        world.method_8649(stand);
    }

    // ==================== Outcome Roll & Staged Interior Construction ====================

    public static OutcomeTier rollAndPopulate(class_3218 world, WarehouseLot lot, class_3222 buyer, Random rng) {
        clearInterior(world, lot);
        OwnerPersonaRegistry.Persona persona = OwnerPersonaRegistry.byId(lot.personaId);
        OutcomeTier outcome = pickWeightedOutcome(persona.id, rng);
        lot.rolledOutcome = outcome.name();

        populateStagedArchitecture(world, lot, persona.id, outcome, rng);
        populateContainersAndEvents(world, lot, persona.id, outcome, buyer, rng);
        return outcome;
    }

    private static OutcomeTier pickWeightedOutcome(String personaId, Random rng) {
        int roll = rng.nextInt(100);
        return switch (personaId) {
            case "gambler", "pirate", "barber" -> roll < 26 ? OutcomeTier.JACKPOT_CASH
                    : (roll < 46 ? OutcomeTier.COMBAT_GEAR
                    : (roll < 62 ? OutcomeTier.SURPRISE_EVENT : OutcomeTier.BROKE_JUNK));
            case "blacksmith", "adventurer", "arms_dealer", "mechanic", "firefighter", "security" ->
                    roll < 22 ? OutcomeTier.JACKPOT_CASH
                    : (roll < 56 ? OutcomeTier.COMBAT_GEAR
                    : (roll < 70 ? OutcomeTier.SURPRISE_EVENT : OutcomeTier.BROKE_JUNK));
            case "pet_shop", "magician", "alchemist", "assassin", "hacker", "astronaut", "detective", "streamer" ->
                    roll < 22 ? OutcomeTier.JACKPOT_CASH
                    : (roll < 47 ? OutcomeTier.COMBAT_GEAR
                    : (roll < 70 ? OutcomeTier.SURPRISE_EVENT : OutcomeTier.BROKE_JUNK));
            default -> roll < 23 ? OutcomeTier.JACKPOT_CASH
                    : (roll < 53 ? OutcomeTier.COMBAT_GEAR
                    : (roll < 70 ? OutcomeTier.SURPRISE_EVENT : OutcomeTier.BROKE_JUNK));
        };
    }

    private static void populateStagedArchitecture(
            class_3218 world, WarehouseLot lot, String personaId, OutcomeTier outcome, Random rng) {
        class_2350 into = lot.aisleFacing.method_10153();
        class_2350 rightDir = into.method_10170();
        String faceOut = lot.aisleFacing.name().toLowerCase(Locale.ROOT);
        String faceIn = into.name().toLowerCase(Locale.ROOT);
        String faceLeftWallInward = rightDir.name().toLowerCase(Locale.ROOT);      // faces center (+right)
        String faceRightWallInward = rightDir.method_10153().name().toLowerCase(Locale.ROOT); // faces center (-right)

        // Bleak ruined look for BROKE_JUNK: sparse webs, overturned boxes & dim redstone torch
        if (outcome == OutcomeTier.BROKE_JUNK) {
            placeRel(world, lot, -3, 0, 3, blockOrFallback("yuushya:unboxed_package", "minecraft:oak_planks", "facing", faceRightWallInward));
            placeRel(world, lot, 3, 0, 2, blockOrFallback("yuushya:wore_metal", "minecraft:cobblestone", null, null));
            placeRel(world, lot, -2, 1, 4, blockState("minecraft:cobweb", null, null));
            placeRel(world, lot, 3, 2, 4, blockState("minecraft:cobweb", null, null));
            placeRel(world, lot, 0, 2, 4, blockState("minecraft:cobweb", null, null));
            placeRel(world, lot, -4, 3, 1, blockState("minecraft:cobweb", null, null));
            placeRel(world, lot, 4, 2, 4, blockState("minecraft:redstone_torch", null, null));
            return;
        }

        // Standard bright Yuushya ceiling strip lighting + corner CCTV for all furnished rooms
        placeRel(world, lot, -1, 3, 2, blockOrFallback("yuushya:strip_light", "minecraft:lantern", Map.of("face", "ceiling", "facing", faceOut)));
        placeRel(world, lot, 1, 3, 2, blockOrFallback("yuushya:strip_light", "minecraft:lantern", Map.of("face", "ceiling", "facing", faceOut)));
        placeRel(world, lot, -4, 3, 0, blockOrFallback("yuushya:cctv_camera", "minecraft:lantern", "facing", faceOut));

        // Center aisle welcoming carpet runner (w = -1..+1, d = 0..2) so players & AI walk smoothly
        String carpetId = switch (personaId) {
            case "butcher", "gambler", "firefighter", "arms_dealer" -> "yuushya:carpet_14";
            case "magician", "alchemist", "bartender", "streamer" -> "yuushya:carpet_10";
            case "pet_shop", "baker", "pirate", "bookstore" -> "yuushya:carpet_4";
            case "angler", "astronaut", "hacker", "barber", "security" -> "yuushya:carpet_3";
            case "miner", "adventurer", "florist", "grocery" -> "yuushya:carpet_5";
            case "tailor", "artist", "musician" -> "yuushya:carpet_6";
            case "doctor", "chef" -> "yuushya:carpet_0";
            default -> "yuushya:carpet_8";
        };
        for (int d = 0; d <= 2; d++) {
            placeRel(world, lot, 0, 0, d, blockOrFallback(carpetId, "minecraft:red_carpet", "facing", faceOut));
        }

        // Persona-specific architectural staging (Left shelf bank w=-4..-3, Back centerpiece d=4, Right desk/rack bank w=+3..+4)
        switch (personaId) {
            case "butcher" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:freezer", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:freezer_", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:smoker", "facing", faceOut));
                placeRel(world, lot, -3, 0, 4, blockState("minecraft:anvil", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_paste", "minecraft:oak_planks", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_chopping_board", "minecraft:crafting_table", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:goods_shelf_frying_pan", "minecraft:oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:raw_oak_table", "minecraft:oak_planks", "facing", faceOut));
                placeRel(world, lot, 0, 1, 4, blockOrFallback("yuushya:food_gift_box", "minecraft:lantern", "facing", faceOut));
            }
            case "adventurer" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:packed_crate", "minecraft:oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:unboxed_package", "minecraft:oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_books", "minecraft:bookshelf", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:cartography_table", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:packed_golden_apple_crate", "minecraft:gold_block", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:tall_work_light", "minecraft:lantern", "facing", faceRightWallInward));
                spawnDisplayArmorStand(world, lot, 0, 0, 4,
                        "minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:diamond_sword");
            }
            case "pet_shop" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:hay_block", null, null));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:orange_cat", "minecraft:orange_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:raw_birch_table", "minecraft:oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 1, 2, blockOrFallback("yuushya:white_cat", "minecraft:white_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockState("minecraft:hay_block", null, null));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:black_cat", "minecraft:black_wool", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:large_water_bottle", "minecraft:water_cauldron", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:cat_lover_gift_box", "minecraft:hay_block", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:siamese", "minecraft:yellow_wool", "facing", faceOut));
                placeRel(world, lot, -1, 0, 4, blockOrFallback("yuushya:ragdoll", "minecraft:light_gray_wool", "facing", faceOut));
            }
            case "magician" -> {
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:amethyst_block", null, null));
                placeRel(world, lot, -4, 1, 2, blockState("minecraft:amethyst_cluster", null, null));
                placeRel(world, lot, 4, 0, 2, blockState("minecraft:amethyst_block", null, null));
                placeRel(world, lot, 4, 1, 2, blockState("minecraft:amethyst_cluster", null, null));
                placeRel(world, lot, 0, 0, 4, blockState("minecraft:enchanting_table", null, null));
                placeRel(world, lot, -2, 0, 4, blockOrFallback("yuushya:red_curtain", "minecraft:purple_wool", "facing", faceOut));
                placeRel(world, lot, 2, 0, 4, blockOrFallback("yuushya:red_curtain", "minecraft:purple_wool", "facing", faceOut));
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:boom_box", "minecraft:jukebox", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:tv_online", "minecraft:amethyst_block", Map.of("facing", faceRightWallInward, "form", "0")));
            }
            case "angler" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:freezer", "minecraft:packed_ice", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:freezer_", "minecraft:blue_ice", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:sea_lantern", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_wine", "minecraft:prismarine", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockState("minecraft:sponge", null, null));
                placeRel(world, lot, 0, 0, 4, blockState("minecraft:sea_lantern", null, null));
                placeRel(world, lot, -1, 0, 4, blockOrFallback("yuushya:large_water_bottle", "minecraft:prismarine_bricks", Map.of("facing", faceOut, "form", "0")));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:sorted_bottle", "minecraft:glass", "facing", faceOut));
            }
            case "miner" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:deepslate_diamond_ore", null, null));
                placeRel(world, lot, -4, 1, 1, blockState("minecraft:raw_gold_block", null, null));
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:blast_furnace", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:tall_work_light", "minecraft:lantern", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 2, blockState("minecraft:deepslate_emerald_ore", null, null));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:tall_safe", "minecraft:iron_block", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:safe", "minecraft:iron_block", "facing", faceOut));
                placeRel(world, lot, -1, 0, 4, blockOrFallback("yuushya:packed_crate", "minecraft:oak_planks", "facing", faceOut));
            }
            case "antique_dealer" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:dark_oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:gold_vase", "minecraft:flower_pot", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 3, blockOrFallback("yuushya:unlocked_safe", "minecraft:gold_block", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:dark_oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:checkout_computer", "minecraft:lectern", "facing", faceRightWallInward));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:gaming_chair", "minecraft:oak_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:glass_showcase", "minecraft:glass", Map.of("facing", faceOut, "pos", "none")));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:businessman_gift_box", "minecraft:gold_block", "facing", faceOut));
            }
            case "alchemist" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:raw_spruce_table", "minecraft:spruce_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 1, 1, blockState("minecraft:brewing_stand", null, null));
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:cauldron", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_wine", "minecraft:bookshelf", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("hwg:fuel_tank", "minecraft:amethyst_block", null, null));
                placeRel(world, lot, 0, 0, 4, blockState("minecraft:amethyst_block", null, null));
                placeRel(world, lot, 0, 1, 4, blockState("minecraft:brewing_stand", null, null));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:sorted_bottle", "minecraft:cauldron", "facing", faceOut));
            }
            case "blacksmith" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:blast_furnace", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:anvil", null, null));
                placeRel(world, lot, -4, 0, 3, blockState("minecraft:grindstone", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockState("minecraft:smithing_table", null, null));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:tall_work_light", "minecraft:lantern", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("hwg:gun_table", "minecraft:smithing_table", "facing", faceOut));
                spawnDisplayArmorStand(world, lot, -2, 0, 4,
                        "minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:iron_axe");
                spawnDisplayArmorStand(world, lot, 2, 0, 4,
                        "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots", "minecraft:diamond_sword");
            }
            case "gambler" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:raw_oak_table", "minecraft:oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:bottles", "minecraft:glass", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:old_tv", "minecraft:note_block", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 3, 0, 2, blockOrFallback("yuushya:gaming_chair", "minecraft:oak_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, -3, 0, 3, blockOrFallback("yuushya:unboxed_package", "minecraft:oak_planks", "facing", faceOut));
                placeRel(world, lot, 0, 0, 4, blockOrFallback(outcome == OutcomeTier.JACKPOT_CASH ? "yuushya:safe" : "yuushya:unboxed_package",
                        "minecraft:oak_planks", "facing", faceOut));
            }
            case "assassin" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:tall_safe", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 3, blockOrFallback("yuushya:tall_work_light", "minecraft:lantern", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:dark_oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:monitor_with_tablet", "minecraft:lectern", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:gaming_chair", "minecraft:dark_oak_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("hwg:gun_table", "minecraft:fletching_table", "facing", faceOut));
                spawnDisplayArmorStand(world, lot, 2, 0, 4,
                        "minecraft:leather_helmet", "minecraft:chainmail_chestplate", "minecraft:chainmail_leggings", "minecraft:leather_boots", "minecraft:crossbow");
            }
            case "firefighter" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:vending_machine_red_v", "minecraft:red_concrete", Map.of("facing", faceLeftWallInward, "pos", "bottom")));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:vending_machine_red_v", "minecraft:red_concrete", Map.of("facing", faceLeftWallInward, "pos", "middle")));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:large_water_bottle", "minecraft:water_cauldron", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:cauldron", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:work_light", "minecraft:lantern", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:safe", "minecraft:iron_block", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:packed_crate", "minecraft:red_wool", "facing", faceRightWallInward));
                spawnDisplayArmorStand(world, lot, 0, 0, 4,
                        "minecraft:golden_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:iron_axe");
            }
            case "baker" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:smoker", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_chopping_board", "minecraft:crafting_table", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 3, blockOrFallback("yuushya:goods_shelf_snack", "minecraft:oak_planks", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_candy", "minecraft:oak_planks", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_milk", "minecraft:white_wool", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:raw_birch_table", "minecraft:birch_planks", "facing", faceOut));
                placeRel(world, lot, 0, 1, 4, blockState("minecraft:cake", null, null));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:food_gift_box", "minecraft:hay_block", "facing", faceOut));
            }
            case "streamer" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:goods_shelf_soft_drink", "minecraft:magenta_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:boom_box", "minecraft:jukebox", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockOrFallback("yuushya:round_ceiling_lamp", "minecraft:sea_lantern", "facing", faceOut));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:dark_oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:monitor_with_tablet", "minecraft:purple_glazed_terracotta", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:gaming_chair", "minecraft:pink_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:tv_online", "minecraft:note_block", Map.of("facing", faceOut, "form", "0")));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:idol_gift_box", "minecraft:pink_wool", "facing", faceOut));
            }
            case "mechanic" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("hwg:fuel_tank", "minecraft:iron_block", null, null));
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:anvil", null, null));
                placeRel(world, lot, -4, 0, 3, blockState("minecraft:blast_furnace", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:work_light", "minecraft:lantern", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_boxes", "minecraft:iron_block", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:packed_crate", "minecraft:oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:safe", "minecraft:iron_block", "facing", faceOut));
                placeRel(world, lot, -1, 0, 4, blockOrFallback("hwg:fuel_tank", "minecraft:copper_block", null, null));
            }
            case "bartender" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:goods_shelf_wine", "minecraft:dark_oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_wine", "minecraft:dark_oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:jukebox", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:dark_oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:bottles", "minecraft:glass", "facing", faceRightWallInward));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:bar_stool_raw_oak_wood", "minecraft:oak_fence", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:sorted_bottle", "minecraft:brewing_stand", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:boom_box", "minecraft:note_block", "facing", faceOut));
            }
            case "chef" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:freezer", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:freezer_", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:smoker", "facing", faceOut));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_plate", "minecraft:white_terracotta", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_frying_pan", "minecraft:iron_block", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:goods_shelf_chopping_board", "minecraft:crafting_table", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:raw_oak_table", "minecraft:oak_planks", "facing", faceOut));
                placeRel(world, lot, 0, 1, 4, blockOrFallback("yuushya:seasoning_box", "minecraft:flower_pot", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:food_gift_box", "minecraft:orange_wool", "facing", faceOut));
            }
            case "florist" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:moss_block", null, null));
                placeRel(world, lot, -4, 1, 1, blockState("minecraft:flowering_azalea", null, null));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:large_water_bottle", "minecraft:water_cauldron", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockState("minecraft:moss_block", null, null));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:gold_vase", "minecraft:flower_pot", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:goods_shelf_mug", "minecraft:oak_planks", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:gardener_gift_box", "minecraft:moss_block", "facing", faceOut));
                placeRel(world, lot, 0, 2, 4, blockState("minecraft:spore_blossom", null, null));
            }
            case "hacker" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:tall_safe", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:unlocked_safe", "minecraft:cyan_concrete", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:black_concrete", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:monitor_with_tablet", "minecraft:light_blue_glazed_terracotta", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:black_concrete", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 2, blockOrFallback("yuushya:checkout_computer", "minecraft:observer", "facing", faceRightWallInward));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:gaming_chair", "minecraft:cyan_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:monitor_with_tablet", "minecraft:sea_lantern", Map.of("facing", faceOut, "form", "0")));
            }
            case "arms_dealer" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("hwg:fuel_tank", "minecraft:iron_block", null, null));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:tall_safe", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockOrFallback("yuushya:packed_crate", "minecraft:dark_oak_planks", "facing", faceOut));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:work_light", "minecraft:lantern", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("hwg:fuel_tank", "minecraft:redstone_block", null, null));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("hwg:gun_table", "minecraft:smithing_table", "facing", faceOut));
                spawnDisplayArmorStand(world, lot, -1, 0, 4,
                        "minecraft:netherite_helmet", "minecraft:netherite_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "hwg:ak47");
                spawnDisplayArmorStand(world, lot, 1, 0, 4,
                        "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots", "hwg:shotgun");
            }
            case "bookstore" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:goods_shelf_books", "minecraft:bookshelf", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_magazine", "minecraft:bookshelf", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:lectern", "facing", faceOut));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_books", "minecraft:bookshelf", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:medieval_lamp", "minecraft:lantern", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockState("minecraft:bookshelf", null, null));
                placeRel(world, lot, 0, 1, 4, blockOrFallback("yuushya:medieval_lamp", "minecraft:lantern", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockState("minecraft:enchanting_table", null, null));
            }
            case "astronaut" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:end_stone_bricks", null, null));
                placeRel(world, lot, -4, 1, 1, blockState("minecraft:sea_lantern", null, null));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("hwg:fuel_tank", "minecraft:iron_block", null, null));
                placeRel(world, lot, 4, 0, 1, blockState("minecraft:amethyst_block", null, null));
                placeRel(world, lot, 4, 1, 1, blockState("minecraft:amethyst_cluster", null, null));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:tall_safe", "minecraft:white_concrete", "facing", faceRightWallInward));
                spawnDisplayArmorStand(world, lot, 0, 0, 4,
                        "minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:trident");
            }
            case "detective" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:newspaper_box", "minecraft:oak_planks", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:mailbox", "minecraft:iron_block", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -4, 0, 4, blockOrFallback("yuushya:goods_shelf_magazine", "minecraft:bookshelf", "facing", faceOut));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_dark_oak_table", "minecraft:dark_oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:checkout_computer", "minecraft:lectern", "facing", faceRightWallInward));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:gaming_chair", "minecraft:dark_oak_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:unlocked_safe", "minecraft:dark_oak_planks", Map.of("facing", faceOut, "form", "0")));
            }
            case "tailor" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:red_curtain", "minecraft:red_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:blue_curtain", "minecraft:blue_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:loom", "facing", faceOut));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:glass_showcase", "minecraft:glass", Map.of("facing", faceRightWallInward, "pos", "none")));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:painter_gift_box", "minecraft:pink_wool", "facing", faceRightWallInward));
                spawnDisplayArmorStand(world, lot, 0, 0, 4,
                        "minecraft:golden_helmet", "minecraft:golden_chestplate", "minecraft:golden_leggings", "minecraft:golden_boots", "minecraft:shears");
            }
            case "doctor" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:freezer", "minecraft:white_concrete", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:white_curtain", "minecraft:white_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockOrFallback("yuushya:large_water_bottle", "minecraft:sea_lantern", Map.of("facing", faceOut, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_glass", "minecraft:glass", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:sorted_bottle", "minecraft:brewing_stand", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockState("minecraft:quartz_block", null, null));
                placeRel(world, lot, 0, 1, 4, blockState("minecraft:brewing_stand", null, null));
            }
            case "musician" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:boom_box", "minecraft:note_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:jukebox", null, null));
                placeRel(world, lot, -4, 0, 4, blockState("minecraft:note_block", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:boom_box", "minecraft:note_block", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_soft_drink", "minecraft:magenta_wool", "facing", faceRightWallInward));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:bar_stool_raw_oak_wood", "minecraft:oak_fence", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:idol_gift_box", "minecraft:purple_wool", "facing", faceOut));
            }
            case "barber" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:goods_shelf_shampoo", "minecraft:light_blue_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_paste", "minecraft:white_wool", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:raw_birch_table", "minecraft:birch_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:bottles", "minecraft:glass", "facing", faceRightWallInward));
                placeRel(world, lot, 3, 0, 1, blockOrFallback("yuushya:gaming_chair", "minecraft:red_stairs", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:checkout_computer", "minecraft:quartz_block", "facing", faceOut));
            }
            case "pirate" -> {
                placeRel(world, lot, -4, 0, 1, blockState("minecraft:gold_block", null, null));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:gold_vase", "minecraft:flower_pot", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_wine", "minecraft:oak_planks", "facing", faceLeftWallInward));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:packed_crate", "minecraft:oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 1, 1, blockOrFallback("yuushya:bottles", "minecraft:glass", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:safe", "minecraft:gold_block", "facing", faceRightWallInward));
                spawnDisplayArmorStand(world, lot, 0, 0, 4,
                        "minecraft:golden_helmet", "minecraft:iron_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots", "minecraft:diamond_sword");
            }
            case "grocery" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:vending_machine_blue_v", "minecraft:light_blue_concrete", Map.of("facing", faceLeftWallInward, "pos", "bottom")));
                placeRel(world, lot, -4, 1, 1, blockOrFallback("yuushya:vending_machine_blue_v", "minecraft:light_blue_concrete", Map.of("facing", faceLeftWallInward, "pos", "middle")));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_potatochip", "minecraft:yellow_wool", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -3, 0, 1, blockOrFallback("yuushya:shopping_cart", "minecraft:minecart", Map.of("facing", faceOut, "pos", "none")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_candy", "minecraft:pink_wool", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_milk", "minecraft:white_wool", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:checkout_computer", "minecraft:oak_planks", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:food_gift_box", "minecraft:lime_wool", "facing", faceOut));
            }
            case "artist" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:yellow_curtain", "minecraft:yellow_wool", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockState("minecraft:scaffolding", null, null));
                placeRel(world, lot, -4, 1, 2, blockState("minecraft:scaffolding", null, null));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:painter_gift_box", "minecraft:magenta_wool", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:carver_gift_box", "minecraft:oak_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:carpenter_gift_box", "minecraft:spruce_planks", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:gold_vase", "minecraft:flower_pot", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:modern_lamp_0", "minecraft:lantern", "facing", faceOut));
            }
            case "security" -> {
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:tall_safe", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:safe", "minecraft:iron_block", "facing", faceLeftWallInward));
                placeRel(world, lot, -4, 0, 4, blockOrFallback("yuushya:unlocked_safe", "minecraft:gray_concrete", Map.of("facing", faceOut, "form", "0")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:work_light", "minecraft:lantern", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 3, blockOrFallback("yuushya:tall_safe", "minecraft:iron_block", "facing", faceRightWallInward));
                spawnDisplayArmorStand(world, lot, 0, 0, 4,
                        "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "hwg:shotgun");
            }
            default -> {
                // collector / miscellaneous treasure trove
                placeRel(world, lot, -4, 0, 1, blockOrFallback("yuushya:goods_shelf_boxes", "minecraft:oak_planks", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -4, 0, 2, blockOrFallback("yuushya:goods_shelf_snack", "minecraft:oak_planks", Map.of("facing", faceLeftWallInward, "form", "0")));
                placeRel(world, lot, -3, 0, 1, blockOrFallback("yuushya:shopping_cart", "minecraft:minecart", Map.of("facing", faceOut, "pos", "none")));
                placeRel(world, lot, 4, 0, 1, blockOrFallback("yuushya:goods_shelf_mini_boxes", "minecraft:oak_planks", Map.of("facing", faceRightWallInward, "form", "0")));
                placeRel(world, lot, 4, 0, 2, blockOrFallback("yuushya:goods_shelf_magazine", "minecraft:bookshelf", "facing", faceRightWallInward));
                placeRel(world, lot, 0, 0, 4, blockOrFallback("yuushya:painter_gift_box", "minecraft:gold_block", "facing", faceOut));
                placeRel(world, lot, 1, 0, 4, blockOrFallback("yuushya:packed_crate", "minecraft:oak_planks", "facing", faceOut));
            }
        }

        if (outcome == OutcomeTier.JACKPOT_CASH) {
            placeRel(world, lot, -2, 0, 4, blockOrFallback("yuushya:businessman_gift_box", "minecraft:yellow_wool", "facing", faceOut));
            placeRel(world, lot, 2, 0, 4, blockOrFallback("yuushya:safe", "minecraft:iron_block", "facing", faceOut));
        }
    }

    /**
     * Enforces strict economy ceiling: total generated cash + pawnable loot value per warehouse
     * never exceeds (0.6 * max(soldPrice, startPrice)) * 0.01 * startPrice (= 0.006 * highestBid * startBid).
     */
    public static int computeMaxLotValueCap(WarehouseLot lot) {
        if (lot == null) return 200;
        int highestBid = Math.max(lot.startPrice, lot.soldPrice);
        int startBid = Math.max(50, lot.startPrice);
        double raw = (0.6 * highestBid) * 0.01 * startBid;
        return Math.max(50, (int) Math.floor(raw));
    }

    private static int getSingleValue(class_1799 st) {
        if (st == null || st.method_7960()) return 0;
        int cash = SwItems.getCashValue(st.method_7909());
        if (cash > 0) return cash;
        return ItemValuationRegistry.getSinglePawnValue(st);
    }

    private static class_1799 clampStackToBudget(class_1799 st, int[] budget) {
        return clampStackToBudget(st, budget, new Random());
    }

    private static class_1799 clampStackToBudget(class_1799 st, int[] budget, Random rng) {
        if (st == null || st.method_7960()) return class_1799.field_8037;
        int single = getSingleValue(st);
        if (single <= 0) return st;

        // If a large cash check exceeds remaining budget, step down to $300 or $100
        if (SwItems.getCashValue(st.method_7909()) > 0 && single > budget[0]) {
            if (budget[0] >= 300) {
                st = new class_1799(SwBridge.CASH_300, 1);
                single = 300;
            } else if (budget[0] >= 100) {
                st = new class_1799(SwBridge.CASH_100, 1);
                single = 100;
            } else {
                return class_1799.field_8037;
            }
        }

        if (single > budget[0]) {
            // Diverse weapon/tool/gun step-down ladder so tight budgets still yield varied gear!
            if (budget[0] >= 175) {
                String[] pool = {"hwg:smg", "hwg:tommy_gun", "minecraft:diamond_sword", "minecraft:diamond_pickaxe"};
                st = itemOrFallback(pool[rng.nextInt(pool.length)], "minecraft:diamond_sword", 1);
                single = getSingleValue(st);
            } else if (budget[0] >= 110) {
                String[] pool = {"hwg:pistol", "hwg:luger", "hwg:silvergun", "minecraft:crossbow", "minecraft:iron_chestplate"};
                st = itemOrFallback(pool[rng.nextInt(pool.length)], "minecraft:crossbow", 1);
                single = getSingleValue(st);
            } else if (budget[0] >= 75) {
                String[] pool = {"minecraft:iron_sword", "minecraft:iron_axe", "minecraft:iron_pickaxe", "minecraft:bow", "minecraft:shield", "hwg:flare_gun"};
                st = itemOrFallback(pool[rng.nextInt(pool.length)], "minecraft:iron_sword", 1);
                single = getSingleValue(st);
            } else if (budget[0] >= 40) {
                String[] pool = {"minecraft:iron_hoe", "minecraft:shears", "minecraft:fishing_rod", "minecraft:spyglass", "hwg:grenade_smoke", "minecraft:stone_axe"};
                st = itemOrFallback(pool[rng.nextInt(pool.length)], "minecraft:stone_axe", 1);
                single = getSingleValue(st);
            } else if (budget[0] >= 25) {
                String[] pool = {"minecraft:stone_sword", "minecraft:stone_pickaxe", "minecraft:flint_and_steel", "minecraft:stone_shovel"};
                st = item(pool[rng.nextInt(pool.length)], 1);
                single = getSingleValue(st);
            } else if (budget[0] >= 12) {
                String[] pool = {"minecraft:wooden_sword", "minecraft:wooden_axe", "hwg:red_flare"};
                st = itemOrFallback(pool[rng.nextInt(pool.length)], "minecraft:wooden_sword", 1);
                single = getSingleValue(st);
            } else {
                return class_1799.field_8037;
            }
            if (single > budget[0]) return class_1799.field_8037;
        }

        int maxCount = Math.min(st.method_7947(), budget[0] / single);
        if (maxCount <= 0) return class_1799.field_8037;
        class_1799 clamped = st.method_7972();
        clamped.method_7939(maxCount);
        budget[0] -= single * maxCount;
        return clamped;
    }

    private static List<class_1799> clampListToBudget(List<class_1799> raw, int[] budget, Random rng) {
        List<class_1799> out = new ArrayList<>();
        for (class_1799 st : raw) {
            class_1799 fit = clampStackToBudget(st, budget, rng);
            if (!fit.method_7960()) {
                out.add(fit);
            }
        }
        return out;
    }

    private static class_1799 takeCashWithinBudget(int[] budget, int preferredDenom) {
        if (budget[0] < 100) return class_1799.field_8037;
        if (preferredDenom >= 500 && budget[0] >= 500) {
            budget[0] -= 500;
            return new class_1799(SwBridge.CASH_500, 1);
        }
        if (preferredDenom >= 300 && budget[0] >= 300) {
            budget[0] -= 300;
            return new class_1799(SwBridge.CASH_300, 1);
        }
        budget[0] -= 100;
        return new class_1799(SwBridge.CASH_100, 1);
    }

    private static void populateContainersAndEvents(
            class_3218 world, WarehouseLot lot, String personaId, OutcomeTier outcome, class_3222 buyer, Random rng) {
        int maxCap = computeMaxLotValueCap(lot);
        int highestBid = Math.max(lot.startPrice, lot.soldPrice);
        int tierBudget = switch (outcome) {
            case JACKPOT_CASH -> Math.min(maxCap,
                    Math.max(50, (int) Math.round(highestBid * (0.96 + 0.54 * rng.nextDouble()))));
            case COMBAT_GEAR -> Math.min(maxCap,
                    Math.max(50, (int) Math.round(highestBid * (0.45 + 0.64 * rng.nextDouble()))));
            case SURPRISE_EVENT -> Math.min(maxCap,
                    Math.max(40, (int) Math.round(highestBid * (0.30 + 0.92 * rng.nextDouble()))));
            case BROKE_JUNK -> Math.min(maxCap, 25 + rng.nextInt(46));
        };
        System.out.println("[StorageWars] Lot #" + lot.index + " outcome=" + outcome + " start=$" + lot.startPrice
                + " sold=$" + lot.soldPrice + " tierBudget=$" + tierBudget + " maxCap=$" + maxCap);
        int[] totalBudget = new int[] { tierBudget };

        String chestFacing = lot.aisleFacing.name().toLowerCase(Locale.ROOT);
        int containerCount = switch (outcome) {
            case JACKPOT_CASH -> 3;
            case COMBAT_GEAR -> 3;
            case BROKE_JUNK -> 1;
            case SURPRISE_EVENT -> 2;
        };

        // Reserve fair slice for Surprise Events or Jackpot floor drops while strictly respecting totalBudget!
        int floorBudgetVal = 0;
        if (outcome == OutcomeTier.JACKPOT_CASH) {
            floorBudgetVal = Math.min(totalBudget[0], (int) Math.round(totalBudget[0] * 0.45));
        } else if (outcome == OutcomeTier.SURPRISE_EVENT) {
            floorBudgetVal = Math.min(totalBudget[0], (int) Math.round(totalBudget[0] * 0.55));
        }
        totalBudget[0] -= floorBudgetVal;
        int[] eventBudget = new int[] { floorBudgetVal };

        // Accessible spots right beside the central runner so both players & AI can open chests/barrels smoothly!
        int[][] candidateSpots = {
                {-2, 0, 2},
                {2, 0, 2},
                {-2, 0, 3},
                {2, 0, 3},
                {0, 0, 3}
        };

        int placed = 0;
        for (int[] spot : candidateSpots) {
            if (placed >= containerCount) break;
            class_2338 p = relPos(lot, spot[0], spot[1], spot[2]);
            if (!lot.containsInterior(p)) continue;

            boolean useBarrel = (placed % 2 == 1) || outcome == OutcomeTier.BROKE_JUNK;
            class_2680 cState = useBarrel
                    ? blockState("minecraft:barrel", null, null)
                    : blockState("minecraft:chest", "facing", chestFacing);
            if (cState == null) continue;
            world.method_8652(p, cState, 2);

            class_2586 be = world.method_8321(p);
            int remainingBoxes = containerCount - placed;
            int boxBudgetVal = remainingBoxes <= 1
                    ? totalBudget[0]
                    : (int) Math.round(totalBudget[0] * (remainingBoxes >= 3 ? 0.50 : 0.60));
            totalBudget[0] -= boxBudgetVal;
            int[] boxBudget = new int[] { boxBudgetVal };
            List<class_1799> rawLoot = buildLootForTier(personaId, outcome, placed, rng);
            List<class_1799> cappedLoot = clampListToBudget(rawLoot, boxBudget, rng);
            totalBudget[0] += boxBudget[0]; // return unused remainder to pool
            fillContainer(be, cappedLoot, rng);
            placed++;
        }

        // Physical cash pile drops on floor during Jackpot (within reserved floorBudget!)
        if (outcome == OutcomeTier.JACKPOT_CASH) {
            eventBudget[0] += totalBudget[0];
            class_2338 center = lot.getInteriorCenterFloor();
            int stacks = 2 + rng.nextInt(3);
            for (int i = 0; i < stacks && eventBudget[0] >= 100; i++) {
                int want = rng.nextInt(100) < 35 ? 500 : (rng.nextInt(100) < 60 ? 300 : 100);
                class_1799 cashStack = takeCashWithinBudget(eventBudget, want);
                if (cashStack.method_7960()) break;
                class_1542 drop = new class_1542(world,
                        center.method_10263() + 0.5 + (rng.nextDouble() - 0.5) * 1.6,
                        center.method_10264() + 0.5,
                        center.method_10260() + 0.5 + (rng.nextDouble() - 0.5) * 1.6,
                        cashStack);
                world.method_8649(drop);
            }
        }

        if (outcome == OutcomeTier.SURPRISE_EVENT) {
            eventBudget[0] += totalBudget[0];
            triggerSurpriseEvent(world, lot, personaId, buyer, eventBudget, rng);
        }
    }

    private static void triggerSurpriseEvent(
            class_3218 world, WarehouseLot lot, String personaId, class_3222 buyer, int[] budget, Random rng) {
        class_2338 center = lot.getInteriorCenterFloor();
        double cx = center.method_10263() + 0.5;
        double cy = center.method_10264() + 0.2;
        double cz = center.method_10260() + 0.5;

        int eventRoll = rng.nextInt(4);
        if ("pet_shop".equals(personaId) || eventRoll == 0) {
            int wolves = 2 + rng.nextInt(3);
            String[] names = {"忠犬·大黄", "啸天护卫", "毛球猛男", "闪电旺财"};
            for (int i = 0; i < wolves; i++) {
                class_1493 wolf = new class_1493(class_1299.field_6055, world);
                wolf.method_5814(cx + (rng.nextDouble() - 0.5) * 1.8, cy, cz + (rng.nextDouble() - 0.5) * 1.8);
                if (buyer != null) wolf.method_6170(buyer);
                wolf.method_6173(true);
                wolf.method_5665(class_2561.method_43470("§e" + names[i % names.length]));
                wolf.method_5880(true);
                world.method_8649(wolf);
            }
            if (buyer != null) {
                buyer.method_43496(class_2561.method_43470("§a[奇遇] 前主人留下了 " + wolves + " 只忠犬护卫，已全部认你为主！"));
            }
            world.method_14199(class_2398.field_11201, cx, cy + 1.0, cz, 25, 1.0, 0.5, 1.0, 0.05);
        } else if (eventRoll == 1) {
            class_1308 guard = rng.nextBoolean()
                    ? class_1299.field_6051.method_5883(world)
                    : class_1299.field_6137.method_5883(world);
            guard.method_5814(cx, cy, cz);
            guard.method_5665(class_2561.method_43470("§c仓内保安亡魂"));
            guard.method_5880(true);
            guard.method_5673(class_1304.field_6173, item(guard instanceof class_1613 ? "minecraft:bow" : "minecraft:iron_sword", 1));
            guard.method_5673(class_1304.field_6169, item("minecraft:iron_helmet", 1));
            guard.method_5673(class_1304.field_6174, item("minecraft:iron_chestplate", 1));
            world.method_8649(guard);

            class_1799 cashDrop = takeCashWithinBudget(budget, 500);
            if (!cashDrop.method_7960()) {
                world.method_8649(new class_1542(world, cx, cy + 0.6, cz, cashDrop));
            }
            if (buyer != null) {
                buyer.method_43496(class_2561.method_43470("§c[突发事件] 仓内冲出了前主人保安！小心抢走他身后的奖金支票！"));
            }
        } else if (eventRoll == 2) {
            if (buyer != null) {
                buyer.method_6092(new class_1293(class_1294.field_5919, 50, 0));
                buyer.method_6092(new class_1293(class_1294.field_5904, 240, 1));
                buyer.method_43496(class_2561.method_43470("§d[奇遇整蛊] 前主人残留烟雾机关炸开了，烟后好像掉了一堆奇物！"));
            }
            world.method_14199(class_2398.field_11237, cx, cy + 1.0, cz, 40, 1.5, 0.8, 1.5, 0.05);
            class_1799 pot = clampStackToBudget(potion("invisibility", false), budget);
            if (!pot.method_7960()) world.method_8649(new class_1542(world, cx, cy + 0.5, cz, pot));
            class_1799 pearl = clampStackToBudget(item("minecraft:ender_pearl", 2), budget);
            if (!pearl.method_7960()) world.method_8649(new class_1542(world, cx + 0.4, cy + 0.5, cz, pearl));
            class_1799 cashDrop = takeCashWithinBudget(budget, 300);
            if (!cashDrop.method_7960()) world.method_8649(new class_1542(world, cx - 0.4, cy + 0.5, cz, cashDrop));
        } else {
            world.method_14199(class_2398.field_11220, cx, cy + 0.8, cz, 35, 1.2, 0.6, 1.2, 0.08);
            class_1799 cashDrop = takeCashWithinBudget(budget, 500);
            if (!cashDrop.method_7960()) world.method_8649(new class_1542(world, cx, cy + 0.6, cz, cashDrop));
            class_1799 gApple = clampStackToBudget(item("minecraft:golden_apple", 2), budget);
            if (!gApple.method_7960()) world.method_8649(new class_1542(world, cx, cy + 0.6, cz, gApple));
            class_1799 sword = clampStackToBudget(enchantedItem("minecraft:diamond_sword", Map.of("sharpness", 2)), budget);
            if (!sword.method_7960()) world.method_8649(new class_1542(world, cx, cy + 0.6, cz, sword));
            if (buyer != null) {
                buyer.method_43496(class_2561.method_43470("§6[大爆暗格] 地板暗格震开！爆出隐藏私房支票和武器！"));
            }
        }
    }

    private static void fillContainer(class_2586 be, List<class_1799> items, Random rng) {
        if (be == null || items.isEmpty()) return;
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 27; i++) slots.add(i);
        Collections.shuffle(slots, rng);
        int idx = 0;
        for (class_1799 st : items) {
            if (st == null || st.method_7960() || idx >= 27) continue;
            int slot = slots.get(idx++);
            if (be instanceof class_2595 chest) {
                chest.method_5447(slot, st);
            } else if (be instanceof class_3719 barrel) {
                barrel.method_5447(slot, st);
            }
        }
        be.method_5431();
    }

    private static List<class_1799> buildLootForTier(String personaId, OutcomeTier outcome, int boxIndex, Random rng) {
        List<class_1799> list = new ArrayList<>();
        if (outcome == OutcomeTier.BROKE_JUNK) {
            String[] scrapWeapons = {"minecraft:stone_sword", "minecraft:stone_axe", "minecraft:stone_pickaxe", "minecraft:wooden_axe", "minecraft:flint_and_steel", "minecraft:fishing_rod", "minecraft:shears"};
            list.add(item(scrapWeapons[rng.nextInt(scrapWeapons.length)], 1));
            if (rng.nextInt(100) < 65) {
                String[] flares = {"hwg:red_flare", "hwg:blue_flare", "hwg:yellow_flare", "minecraft:stone_shovel"};
                list.add(itemOrFallback(flares[rng.nextInt(flares.length)], "minecraft:torch", 1 + rng.nextInt(2)));
            }
            list.add(item("minecraft:stick", 1 + rng.nextInt(2)));
            list.add(item("minecraft:leather_boots", 1));
            list.add(item("minecraft:rotten_flesh", 2 + rng.nextInt(4)));
            list.add("angler".equals(personaId) ? item("minecraft:wet_sponge", 2) : item("minecraft:dirt", 4));
            return list;
        }

        if (outcome == OutcomeTier.JACKPOT_CASH) {
            list.add(new class_1799(boxIndex == 0 ? SwBridge.CASH_500 : SwBridge.CASH_300, 1));
            if (("antique_dealer".equals(personaId) || "pirate".equals(personaId)) && boxIndex == 0) {
                list.add(itemOrFallback("hwg:golden_gun", "minecraft:golden_sword", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:gold_ingot", 16));
            } else if ("arms_dealer".equals(personaId) && boxIndex == 0) {
                list.add(itemOrFallback("hwg:ak47", "minecraft:diamond_sword", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:iron_ingot", 20));
            } else {
                String[] jackpotGuns = {"hwg:shellhorse_revolver", "hwg:golden_gun", "hwg:tommy_gun", "hwg:smg", "hwg:pistol", "minecraft:diamond_sword", "minecraft:iron_axe"};
                list.add(itemOrFallback(jackpotGuns[rng.nextInt(jackpotGuns.length)], "minecraft:iron_sword", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 12));
            }
            String[] jackpotTools = {"minecraft:diamond_pickaxe", "minecraft:iron_pickaxe", "minecraft:shield", "hwg:grenade_frag", "hwg:flare_gun", "minecraft:spyglass"};
            list.add(itemOrFallback(jackpotTools[rng.nextInt(jackpotTools.length)], "minecraft:iron_pickaxe", 1));
            list.add(new class_1799(SwBridge.CASH_100, 1 + rng.nextInt(2)));
            list.add(item("minecraft:gold_ingot", 2 + rng.nextInt(4)));
            list.add(item("minecraft:emerald", 2 + rng.nextInt(3)));
            list.add(item("minecraft:cooked_beef", 4));
            return list;
        }

        boolean highRoll = rng.nextInt(100) < 40;
        switch (personaId) {
            case "butcher" -> {
                list.add(highRoll
                        ? enchantedItem("minecraft:diamond_axe", Map.of("sharpness", 2))
                        : enchantedItem("minecraft:iron_axe", Map.of("sharpness", 2, "fire_aspect", 1)));
                list.add(item("minecraft:iron_chestplate", 1));
                list.add(item("minecraft:cooked_beef", 8));
            }
            case "angler" -> {
                list.add(highRoll
                        ? enchantedItem("minecraft:trident", Map.of("loyalty", 2))
                        : enchantedItem("minecraft:bow", Map.of("power", 2)));
                if (!highRoll) list.add(item("minecraft:arrow", 16));
                list.add(item("minecraft:iron_leggings", 1));
                list.add(item("minecraft:golden_apple", 1));
            }
            case "magician", "alchemist" -> {
                list.add(potion("strong_healing", true));
                list.add(potion("swiftness", false));
                list.add(potion("invisibility", false));
                list.add(item("minecraft:ender_pearl", 2));
                list.add(enchantedItem("minecraft:crossbow", Map.of("quick_charge", 2)));
                list.add(item("minecraft:arrow", 12));
                if (boxIndex == 1) {
                    list.add(itemOrFallback("hwg:grenade_smoke", "minecraft:snowball", 2));
                }
            }
            case "blacksmith", "miner" -> {
                list.add(highRoll ? item("minecraft:diamond_chestplate", 1) : item("minecraft:iron_chestplate", 1));
                if (boxIndex == 0) {
                    list.add(item(highRoll ? "minecraft:diamond_sword" : "minecraft:iron_sword", 1));
                } else {
                    list.add(itemOrFallback(highRoll ? "hwg:shotgun" : "hwg:smg", "minecraft:iron_axe", 1));
                    list.add(itemOrFallback(highRoll ? "hwg:shotgun_shell" : "hwg:bullets", "minecraft:arrow", 16));
                }
                list.add(item("minecraft:shield", 1));
            }
            case "assassin" -> {
                if (boxIndex == 0) {
                    list.add(itemOrFallback(highRoll ? "hwg:sniper_rifle" : "hwg:spistol", "minecraft:crossbow", 1));
                    list.add(itemOrFallback(highRoll ? "hwg:sniper_round" : "hwg:bullets", "minecraft:arrow", 16));
                } else {
                    list.add(itemOrFallback("hwg:ak47", "minecraft:iron_sword", 1));
                    list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 24));
                }
                list.add(potion("invisibility", false));
                list.add(item("minecraft:ender_pearl", 2));
                list.add(itemOrFallback("hwg:grenade_stun", "minecraft:ender_pearl", 2));
            }
            case "antique_dealer" -> {
                list.add(itemOrFallback(highRoll ? "hwg:golden_gun" : "hwg:tommy_gun", "minecraft:iron_sword", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:gold_ingot", 20));
                list.add(item("minecraft:golden_chestplate", 1));
                list.add(item("minecraft:golden_apple", 1));
            }
            case "firefighter" -> {
                list.add(highRoll
                        ? enchantedItem("minecraft:diamond_axe", Map.of("sharpness", 2))
                        : enchantedItem("minecraft:iron_axe", Map.of("sharpness", 2)));
                list.add(potion("fire_resistance", false));
                list.add(itemOrFallback("hwg:grenade_smoke", "minecraft:snowball", 2));
                list.add(item("minecraft:iron_chestplate", 1));
                list.add(item("minecraft:golden_apple", 1));
            }
            case "baker" -> {
                list.add(item("minecraft:cake", 1));
                list.add(item("minecraft:golden_carrot", 6));
                list.add(item("minecraft:pumpkin_pie", 4));
                list.add(item("minecraft:bread", 8));
                list.add(item(highRoll ? "minecraft:diamond_sword" : "minecraft:iron_sword", 1));
                list.add(item("minecraft:gold_ingot", 2));
            }
            case "streamer" -> {
                list.add(itemOrFallback(highRoll ? "hwg:smg" : "hwg:spistol", "minecraft:crossbow", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 16));
                list.add(potion("swiftness", false));
                list.add(item("minecraft:experience_bottle", 4));
                list.add(item("minecraft:emerald", 2));
            }
            case "mechanic" -> {
                list.add(itemOrFallback(highRoll ? "hwg:flamethrower" : "hwg:shotgun", "minecraft:iron_axe", 1));
                list.add(itemOrFallback("hwg:shotgun_shell", "minecraft:iron_ingot", 10));
                list.add(item("minecraft:iron_pickaxe", 1));
                list.add(item("minecraft:iron_chestplate", 1));
                list.add(item("minecraft:iron_ingot", 4));
            }
            case "bartender" -> {
                list.add(potion("strong_healing", true));
                list.add(potion("strength", false));
                list.add(itemOrFallback(highRoll ? "hwg:tommy_gun" : "hwg:luger", "minecraft:bow", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 16));
                list.add(item("minecraft:emerald", 2));
            }
            case "chef" -> {
                list.add(highRoll
                        ? enchantedItem("minecraft:diamond_sword", Map.of("fire_aspect", 1))
                        : enchantedItem("minecraft:iron_sword", Map.of("sharpness", 2, "fire_aspect", 1)));
                list.add(item("minecraft:cooked_beef", 8));
                list.add(item("minecraft:golden_carrot", 6));
                list.add(item("minecraft:golden_apple", 1));
            }
            case "florist" -> {
                list.add(item("minecraft:shears", 1));
                list.add(potion("regeneration", false));
                list.add(item("minecraft:golden_apple", 1));
                list.add(item("minecraft:emerald", 3));
                list.add(enchantedItem("minecraft:bow", Map.of("power", 1)));
                list.add(item("minecraft:arrow", 12));
            }
            case "hacker" -> {
                list.add(itemOrFallback("hwg:grenade_emp", "minecraft:ender_pearl", 2));
                list.add(itemOrFallback(highRoll ? "hwg:smg" : "hwg:spistol", "minecraft:crossbow", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 16));
                list.add(potion("invisibility", false));
                list.add(item("minecraft:diamond", 1));
            }
            case "arms_dealer" -> {
                if (boxIndex == 0) {
                    list.add(itemOrFallback(highRoll ? "hwg:minigun" : "hwg:ak47", "minecraft:diamond_sword", 1));
                    list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 24));
                } else {
                    list.add(itemOrFallback(highRoll ? "hwg:rocketlauncher" : "hwg:shotgun", "minecraft:iron_axe", 1));
                    list.add(itemOrFallback(highRoll ? "hwg:rocket" : "hwg:shotgun_shell", "minecraft:arrow", 6));
                }
                list.add(itemOrFallback("hwg:grenade_frag", "minecraft:tnt", 2));
                list.add(item("minecraft:iron_chestplate", 1));
            }
            case "bookstore" -> {
                list.add(item("minecraft:enchanted_book", 1));
                list.add(item("minecraft:experience_bottle", 6));
                list.add(enchantedItem("minecraft:crossbow", Map.of("quick_charge", 2)));
                list.add(item("minecraft:arrow", 14));
                list.add(item("minecraft:emerald", 2));
            }
            case "astronaut" -> {
                list.add(highRoll
                        ? enchantedItem("minecraft:trident", Map.of("loyalty", 2))
                        : enchantedItem("minecraft:crossbow", Map.of("multishot", 1)));
                list.add(potion("slow_falling", false));
                list.add(item("minecraft:ender_pearl", 2));
                list.add(item("minecraft:firework_rocket", 6));
                list.add(item("minecraft:amethyst_shard", 6));
            }
            case "detective" -> {
                list.add(itemOrFallback(highRoll ? "hwg:hellhorse_revolver" : "hwg:luger", "minecraft:bow", 1));
                list.add(itemOrFallback("hwg:silver_bullet", "minecraft:spectral_arrow", 12));
                list.add(potion("night_vision", false));
                list.add(item("minecraft:spyglass", 1));
                list.add(item("minecraft:emerald", 2));
            }
            case "tailor" -> {
                list.add(item("minecraft:shears", 1));
                list.add(item(highRoll ? "minecraft:diamond_leggings" : "minecraft:iron_chestplate", 1));
                list.add(item("minecraft:golden_chestplate", 1));
                list.add(item("minecraft:gold_ingot", 3));
                list.add(item("minecraft:emerald", 2));
            }
            case "doctor" -> {
                list.add(potion("strong_healing", true));
                list.add(potion("strong_healing", false));
                list.add(potion("regeneration", false));
                list.add(item("minecraft:golden_apple", 1));
                if (highRoll && boxIndex == 0) {
                    list.add(item("minecraft:totem_of_undying", 1));
                } else {
                    list.add(item("minecraft:iron_sword", 1));
                }
            }
            case "musician" -> {
                list.add(potion("swiftness", false));
                list.add(itemOrFallback("hwg:grenade_stun", "minecraft:ender_pearl", 2));
                list.add(item(highRoll ? "minecraft:diamond_sword" : "minecraft:iron_sword", 1));
                list.add(item("minecraft:emerald", 2));
                list.add(item("minecraft:gold_ingot", 2));
            }
            case "barber" -> {
                list.add(item("minecraft:shears", 1));
                list.add(item("minecraft:iron_sword", 1));
                list.add(item("minecraft:iron_helmet", 1));
                list.add(item("minecraft:gold_ingot", 2));
                list.add(item("minecraft:bread", 4));
            }
            case "pirate" -> {
                list.add(itemOrFallback(highRoll ? "hwg:hellhorse_revolver" : "hwg:shotgun", "minecraft:diamond_sword", 1));
                list.add(itemOrFallback(highRoll ? "hwg:bullets" : "hwg:shotgun_shell", "minecraft:arrow", 14));
                list.add(item("minecraft:gold_ingot", 3));
                list.add(item("minecraft:golden_apple", 1));
            }
            case "grocery" -> {
                list.add(item("minecraft:bread", 6));
                list.add(item("minecraft:cooked_beef", 4));
                list.add(item("minecraft:golden_apple", 1));
                list.add(itemOrFallback("hwg:pistol", "minecraft:iron_sword", 1));
                list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 12));
                list.add(item("minecraft:experience_bottle", 3));
            }
            case "artist" -> {
                list.add(item("minecraft:enchanted_book", 1));
                list.add(item("minecraft:amethyst_shard", 6));
                list.add(item("minecraft:emerald", 2));
                list.add(item("minecraft:golden_apple", 1));
                list.add(item("minecraft:iron_axe", 1));
            }
            case "security" -> {
                list.add(itemOrFallback(highRoll ? "hwg:shotgun" : "hwg:smg", "minecraft:iron_sword", 1));
                list.add(itemOrFallback(highRoll ? "hwg:shotgun_shell" : "hwg:bullets", "minecraft:arrow", 14));
                list.add(item(highRoll ? "minecraft:diamond_chestplate" : "minecraft:iron_chestplate", 1));
                list.add(item("minecraft:shield", 1));
                list.add(itemOrFallback("hwg:grenade_stun", "minecraft:golden_apple", 1));
            }
            default -> {
                list.add(item(highRoll ? "minecraft:diamond_sword" : "minecraft:iron_sword", 1));
                list.add(item("minecraft:iron_helmet", 1));
                list.add(item("minecraft:iron_boots", 1));
                list.add(item("minecraft:shield", 1));
                list.add(item("minecraft:bread", 6));
                if (rng.nextInt(100) < 40) list.add(item("minecraft:golden_apple", 1));
            }
        }
        appendBonusWeaponsAndTools(list, boxIndex, rng);
        return list;
    }

    private static void appendBonusWeaponsAndTools(List<class_1799> list, int boxIndex, Random rng) {
        String[] hwgFirearms = {
                "hwg:pistol", "hwg:luger", "hwg:silvergun", "hwg:spistol",
                "hwg:smg", "hwg:tommy_gun", "hwg:shotgun", "hwg:hellhorse_revolver",
                "hwg:shellhorse_revolver", "hwg:ak47", "hwg:sniper_rifle_scoped",
                "hwg:nostromo_flamethrower", "hwg:grenade_launcher", "hwg:flare_gun",
                "hwg:brimstone_gun", "hwg:balrog_gun", "hwg:meanie_gun_1", "hwg:meanie_gun_2"
        };
        String[] hwgGrenades = {
                "hwg:grenade_smoke", "hwg:grenade_stun", "hwg:grenade_frag",
                "hwg:grenade_emp", "hwg:grenade_napalm"
        };
        String[] hwgFlares = {
                "hwg:red_flare", "hwg:blue_flare", "hwg:green_flare", "hwg:yellow_flare",
                "hwg:purple_flare", "hwg:cyan_flare", "hwg:orange_flare"
        };
        String[] vanillaToolsAndMelee = {
                "minecraft:iron_pickaxe", "minecraft:diamond_pickaxe", "minecraft:iron_axe",
                "minecraft:iron_shovel", "minecraft:iron_hoe", "minecraft:flint_and_steel",
                "minecraft:shears", "minecraft:fishing_rod", "minecraft:spyglass",
                "minecraft:shield", "minecraft:bow", "minecraft:crossbow", "minecraft:trident"
        };

        // Always mix in extra guns, tools, grenades & flares so every warehouse feels packed with gear
        String gun = hwgFirearms[rng.nextInt(hwgFirearms.length)];
        list.add(itemOrFallback(gun, "minecraft:iron_sword", 1));
        if ("hwg:shotgun".equals(gun)) {
            list.add(itemOrFallback("hwg:shotgun_shell", "minecraft:arrow", 8));
        } else if ("hwg:sniper_rifle_scoped".equals(gun)) {
            list.add(itemOrFallback("hwg:sniper_round", "minecraft:spectral_arrow", 8));
        } else if ("hwg:flare_gun".equals(gun)) {
            list.add(itemOrFallback(hwgFlares[rng.nextInt(hwgFlares.length)], "minecraft:torch", 4));
        } else {
            list.add(itemOrFallback("hwg:bullets", "minecraft:arrow", 12));
        }

        String tool1 = vanillaToolsAndMelee[rng.nextInt(vanillaToolsAndMelee.length)];
        list.add(item(tool1, 1));
        if ("minecraft:bow".equals(tool1) || "minecraft:crossbow".equals(tool1)) {
            list.add(item("minecraft:spectral_arrow", 10));
        }

        String tool2 = vanillaToolsAndMelee[rng.nextInt(vanillaToolsAndMelee.length)];
        if (!tool2.equals(tool1)) {
            list.add(item(tool2, 1));
        }

        if (boxIndex == 0 || rng.nextBoolean()) {
            list.add(itemOrFallback(hwgGrenades[rng.nextInt(hwgGrenades.length)], "minecraft:snowball", 1 + rng.nextInt(2)));
        }
        list.add(itemOrFallback(hwgFlares[rng.nextInt(hwgFlares.length)], "minecraft:torch", 2));
    }
}

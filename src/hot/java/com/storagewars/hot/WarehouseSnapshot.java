package com.storagewars.hot;

import com.google.gson.*;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2487;
import net.minecraft.class_2499;
import net.minecraft.class_2507;
import net.minecraft.class_2512;
import net.minecraft.class_2520;
import net.minecraft.class_2586;
import net.minecraft.class_2680;
import net.minecraft.class_3218;
import net.minecraft.class_7923;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists registered warehouse lots and lossless NBT block/entity snapshots
 * inside the world folder so original user-built streets can be restored cleanly at any time.
 */
public final class WarehouseSnapshot {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static void saveLotsAndBackup(class_3218 world, List<WarehouseLot> lots, Path worldDir) {
        try {
            Path cfgDir = worldDir.resolve("storage_wars");
            Files.createDirectories(cfgDir);

            // 1. Save lots JSON
            JsonArray arr = new JsonArray();
            for (WarehouseLot lot : lots) {
                JsonObject o = new JsonObject();
                o.addProperty("index", lot.index);
                o.addProperty("name", lot.name);
                o.add("doorMin", posToJson(lot.doorMin));
                o.add("doorMax", posToJson(lot.doorMax));
                o.add("interiorMin", posToJson(lot.interiorMin));
                o.add("interiorMax", posToJson(lot.interiorMax));
                o.add("signPos", posToJson(lot.signPos));
                o.addProperty("aisleFacing", lot.aisleFacing.name());
                o.addProperty("personaId", lot.personaId);
                o.addProperty("startPrice", lot.startPrice);
                arr.add(o);
            }
            Files.writeString(cfgDir.resolve("lots.json"), GSON.toJson(arr), StandardCharsets.UTF_8);

            // 2. Capture lossless block + blockEntity NBT snapshot ONLY if backup doesn't exist yet (or force overwrite)
            Path nbtFile = cfgDir.resolve("original_backup.nbt");
            if (!Files.exists(nbtFile)) {
                captureBackupNbt(world, lots, nbtFile);
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void forceRecaptureBackup(class_3218 world, List<WarehouseLot> lots, Path worldDir) {
        try {
            Path cfgDir = worldDir.resolve("storage_wars");
            Files.createDirectories(cfgDir);
            captureBackupNbt(world, lots, cfgDir.resolve("original_backup.nbt"));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private static void captureBackupNbt(class_3218 world, List<WarehouseLot> lots, Path nbtFile) throws IOException {
        class_2487 root = new class_2487();
        class_2499 lotList = new class_2499();

        for (WarehouseLot lot : lots) {
            int minX = Math.min(lot.doorMin.method_10263(), lot.interiorMin.method_10263());
            int minY = Math.min(lot.doorMin.method_10264(), lot.interiorMin.method_10264());
            int minZ = Math.min(lot.doorMin.method_10260(), lot.interiorMin.method_10260());
            int maxX = Math.max(lot.doorMax.method_10263(), lot.interiorMax.method_10263());
            int maxY = Math.max(lot.doorMax.method_10264(), lot.interiorMax.method_10264());
            int maxZ = Math.max(lot.doorMax.method_10260(), lot.interiorMax.method_10260());

            class_2487 lotTag = new class_2487();
            lotTag.method_10569("index", lot.index);
            class_2499 blocks = new class_2499();

            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        class_2338 p = new class_2338(x, y, z);
                        class_2680 st = world.method_8320(p);
                        class_2487 bTag = new class_2487();
                        bTag.method_10569("x", x);
                        bTag.method_10569("y", y);
                        bTag.method_10569("z", z);
                        bTag.method_10566("state", class_2512.method_10686(st));
                        class_2586 be = world.method_8321(p);
                        if (be != null) {
                            bTag.method_10566("be", be.method_38243());
                        }
                        blocks.add(bTag);
                    }
                }
            }
            lotTag.method_10566("blocks", blocks);
            lotList.add(lotTag);
        }

        root.method_10566("lots", lotList);
        class_2507.method_30614(root, nbtFile);
    }

    public static boolean restoreFromBackup(class_3218 world, Path worldDir, int lotIndexFilter) {
        Path nbtFile = worldDir.resolve("storage_wars").resolve("original_backup.nbt");
        if (!Files.exists(nbtFile)) return false;
        try {
            class_2487 root = class_2507.method_30613(nbtFile, net.minecraft.class_2505.method_53898());
            class_2499 lotList = root.method_10554("lots", 10);
            var lookup = class_7923.field_41175.method_46772();
            boolean restoredAny = false;
            for (int i = 0; i < lotList.size(); i++) {
                class_2487 lotTag = lotList.method_10602(i);
                int idx = lotTag.method_10550("index");
                if (lotIndexFilter >= 0 && idx != lotIndexFilter) continue;
                class_2499 blocks = lotTag.method_10554("blocks", 10);
                for (int b = 0; b < blocks.size(); b++) {
                    class_2487 bTag = blocks.method_10602(b);
                    class_2338 p = new class_2338(
                            bTag.method_10550("x"),
                            bTag.method_10550("y"),
                            bTag.method_10550("z")
                    );
                    class_2680 st = class_2512.method_10681(lookup, bTag.method_10562("state"));
                    world.method_8652(p, st, 2);
                    if (bTag.method_10545("be")) {
                        class_2586 be = world.method_8321(p);
                        if (be != null) {
                            be.method_11014(bTag.method_10562("be"));
                            be.method_5431();
                        }
                    }
                }
                restoredAny = true;
            }
            return restoredAny;
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }

    public static List<WarehouseLot> loadLots(Path worldDir) {
        List<WarehouseLot> out = new ArrayList<>();
        Path f = worldDir.resolve("storage_wars").resolve("lots.json");
        if (!Files.exists(f)) return out;
        try {
            JsonArray arr = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonArray();
            for (JsonElement el : arr) {
                JsonObject o = el.getAsJsonObject();
                WarehouseLot lot = new WarehouseLot();
                lot.index = o.get("index").getAsInt();
                lot.name = o.get("name").getAsString();
                lot.doorMin = posFromJson(o.getAsJsonArray("doorMin"));
                lot.doorMax = posFromJson(o.getAsJsonArray("doorMax"));
                lot.interiorMin = posFromJson(o.getAsJsonArray("interiorMin"));
                lot.interiorMax = posFromJson(o.getAsJsonArray("interiorMax"));
                lot.signPos = posFromJson(o.getAsJsonArray("signPos"));
                try {
                    lot.aisleFacing = class_2350.valueOf(o.get("aisleFacing").getAsString().toUpperCase(java.util.Locale.ROOT));
                } catch (Exception ignored) {
                    lot.aisleFacing = class_2350.field_11035;
                }
                lot.personaId = o.has("personaId") ? o.get("personaId").getAsString() : "butcher";
                lot.startPrice = o.has("startPrice") ? o.get("startPrice").getAsInt() : 200;
                out.add(lot);
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
        return out;
    }

    private static JsonArray posToJson(class_2338 p) {
        JsonArray a = new JsonArray();
        a.add(p.method_10263());
        a.add(p.method_10264());
        a.add(p.method_10260());
        return a;
    }

    private static class_2338 posFromJson(JsonArray a) {
        return new class_2338(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }
}

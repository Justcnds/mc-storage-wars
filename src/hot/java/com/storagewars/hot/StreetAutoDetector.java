package com.storagewars.hot;


import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_2487;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_3218;
import net.minecraft.class_7923;
import net.minecraft.class_8113;

import java.util.*;

/**
 * Automatically detects warehouse roller-shutter doors (e.g. yuushya:a_metal_blindwall_1)
 * and nearby TextDisplayEntity owner signs along the street, or creates lots from manual wand bounds.
 */
public final class StreetAutoDetector {

    public static boolean isShutterBlock(class_2680 state) {
        if (state == null || state.method_26215()) return false;
        class_2960 id = class_7923.field_41175.method_10221(state.method_26204());
        if (id == null) return false;
        String path = id.method_12832().toLowerCase(Locale.ROOT);
        return path.contains("blindwall") || path.contains("shutter") || path.contains("roll_door");
    }

    public static List<WarehouseLot> autoDetectStreet(class_3218 world, class_2338 center, int radiusXZ, int radiusY) {
        Set<Long> visited = new HashSet<>();
        List<WarehouseLot> found = new ArrayList<>();
        Random rng = new Random();

        int cx = center.method_10263();
        int cy = center.method_10264();
        int cz = center.method_10260();

        for (int x = cx - radiusXZ; x <= cx + radiusXZ; x++) {
            for (int y = cy - radiusY; y <= cy + radiusY; y++) {
                for (int z = cz - radiusXZ; z <= cz + radiusXZ; z++) {
                    class_2338 p = new class_2338(x, y, z);
                    long key = p.method_10063();
                    if (visited.contains(key)) continue;
                    class_2680 st = world.method_8320(p);
                    if (!isShutterBlock(st)) continue;

                    // Flood fill connected shutter sheet
                    List<class_2338> comp = new ArrayList<>();
                    ArrayDeque<class_2338> q = new ArrayDeque<>();
                    q.add(p);
                    visited.add(key);
                    int minX = x, maxX = x, minY = y, maxY = y, minZ = z, maxZ = z;
                    while (!q.isEmpty()) {
                        class_2338 cur = q.poll();
                        comp.add(cur);
                        minX = Math.min(minX, cur.method_10263());
                        maxX = Math.max(maxX, cur.method_10263());
                        minY = Math.min(minY, cur.method_10264());
                        maxY = Math.max(maxY, cur.method_10264());
                        minZ = Math.min(minZ, cur.method_10260());
                        maxZ = Math.max(maxZ, cur.method_10260());
                        for (class_2350 dir : class_2350.values()) {
                            class_2338 np = cur.method_10093(dir);
                            long nk = np.method_10063();
                            if (!visited.contains(nk) && Math.abs(np.method_10263() - cx) <= radiusXZ + 12
                                    && Math.abs(np.method_10260() - cz) <= radiusXZ + 12
                                    && isShutterBlock(world.method_8320(np))) {
                                visited.add(nk);
                                q.add(np);
                            }
                        }
                    }

                    int wX = maxX - minX + 1;
                    int hY = maxY - minY + 1;
                    int wZ = maxZ - minZ + 1;
                    // Valid warehouse door: flat vertical panel (1 thick along Z or X, >= 3 wide, >= 2 tall)
                    boolean zPanel = (wZ == 1 && wX >= 3 && hY >= 2);
                    boolean xPanel = (wX == 1 && wZ >= 3 && hY >= 2);
                    if (!zPanel && !xPanel) continue;

                    class_2338 dMin = new class_2338(minX, minY, minZ);
                    class_2338 dMax = new class_2338(maxX, maxY, maxZ);
                    class_2350 sideA = zPanel ? class_2350.field_11035 : class_2350.field_11034; // SOUTH or EAST
                    class_2350 sideB = sideA.method_10153();
                    class_2350 intoInterior = (measureEnclosureScore(world, dMin, dMax, sideA) >= measureEnclosureScore(world, dMin, dMax, sideB))
                            ? sideA : sideB;
                    int rawDepth = measureInteriorDepth(world, dMin, dMax, intoInterior);
                    int depth = (rawDepth >= 2 && rawDepth <= 16) ? rawDepth : 5;

                    found.add(buildLot(world, dMin, dMax, intoInterior, depth, zPanel, found.size(), rng));
                }
            }
        }

        // Pass 2: Recover warehouses whose roller-shutter door is ALREADY open (e.g. left open from an active/prior round)
        if (!found.isEmpty()) {
            recoverOpenDoorLots(world, cx, cz, radiusXZ, found, rng);
        }

        // Sort cleanly along street (X then Z) and re-number
        found.sort(Comparator.<WarehouseLot>comparingInt(l -> l.doorMin.method_10263())
                .thenComparingInt(l -> l.doorMin.method_10260()));
        for (int i = 0; i < found.size(); i++) {
            found.get(i).index = i + 1;
            found.get(i).name = (i + 1) + "号仓";
        }
        return found;
    }

    public static boolean hasOpenDoorway(class_3218 world, WarehouseLot lot) {
        if (world == null || lot == null) return false;
        for (int x = lot.doorMin.method_10263(); x <= lot.doorMax.method_10263(); x++) {
            for (int y = lot.doorMin.method_10264(); y <= lot.doorMax.method_10264(); y++) {
                for (int z = lot.doorMin.method_10260(); z <= lot.doorMax.method_10260(); z++) {
                    if (!isShutterBlock(world.method_8320(new class_2338(x, y, z)))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static WarehouseLot buildLot(
            class_3218 world, class_2338 dMin, class_2338 dMax, class_2350 intoInterior,
            int depth, boolean zPanel, int seqIndex, Random rng) {
        WarehouseLot lot = new WarehouseLot();
        lot.doorMin = dMin;
        lot.doorMax = dMax;
        lot.aisleFacing = intoInterior.method_10153();

        if (zPanel) {
            int z1 = dMin.method_10260() + intoInterior.method_10165();
            int z2 = dMin.method_10260() + intoInterior.method_10165() * depth;
            lot.interiorMin = new class_2338(dMin.method_10263(), dMin.method_10264(), Math.min(z1, z2));
            lot.interiorMax = new class_2338(dMax.method_10263(), dMax.method_10264(), Math.max(z1, z2));
        } else {
            int x1 = dMin.method_10263() + intoInterior.method_10148();
            int x2 = dMin.method_10263() + intoInterior.method_10148() * depth;
            lot.interiorMin = new class_2338(Math.min(x1, x2), dMin.method_10264(), dMin.method_10260());
            lot.interiorMax = new class_2338(Math.max(x1, x2), dMax.method_10264(), dMax.method_10260());
        }

        int doorCx = (dMin.method_10263() + dMax.method_10263()) / 2;
        int doorCz = (dMin.method_10260() + dMax.method_10260()) / 2;
        lot.signPos = new class_2338(
                doorCx + lot.aisleFacing.method_10148() * 2,
                dMin.method_10264() + 1,
                doorCz + lot.aisleFacing.method_10165() * 2
        );

        String matchedPersonaId = null;
        class_238 searchBox = new class_238(
                dMin.method_10263() - 2, dMin.method_10264() - 1, dMin.method_10260() - 2,
                dMax.method_10263() + 3, dMax.method_10264() + 3, dMax.method_10260() + 3);
        List<class_8113.class_8123> displays = world.method_18467(class_8113.class_8123.class, searchBox);
        for (class_8113.class_8123 td : displays) {
            class_2487 tag = new class_2487();
            td.method_5647(tag);
            String txt = tag.method_10558("text");
            if (txt != null && !txt.isBlank()) {
                OwnerPersonaRegistry.Persona mp = OwnerPersonaRegistry.matchFromLabel(txt, rng);
                matchedPersonaId = mp.id;
                lot.labelEntityUuid = td.method_5667();
                break;
            }
        }

        if (matchedPersonaId == null) {
            matchedPersonaId = OwnerPersonaRegistry.all().get(seqIndex % OwnerPersonaRegistry.all().size()).id;
        }
        OwnerPersonaRegistry.Persona pData = OwnerPersonaRegistry.byId(matchedPersonaId);
        lot.personaId = pData.id;
        lot.startPrice = pData.defaultStartBid;
        lot.index = seqIndex + 1;
        lot.name = lot.index + "号仓";
        return lot;
    }

    private static void recoverOpenDoorLots(
            class_3218 world, int cx, int cz, int radiusXZ, List<WarehouseLot> found, Random rng) {
        record RowKey(boolean zPanel, int planeCoord, int minY, int maxY, int width, int depth, class_2350 intoInterior) {}
        Map<String, RowKey> rows = new LinkedHashMap<>();
        for (WarehouseLot l : found) {
            boolean zPanel = l.doorMin.method_10260() == l.doorMax.method_10260();
            int plane = zPanel ? l.doorMin.method_10260() : l.doorMin.method_10263();
            int minY = l.doorMin.method_10264();
            int maxY = l.doorMax.method_10264();
            int width = zPanel
                    ? (l.doorMax.method_10263() - l.doorMin.method_10263() + 1)
                    : (l.doorMax.method_10260() - l.doorMin.method_10260() + 1);
            int depth = zPanel
                    ? (l.interiorMax.method_10260() - l.interiorMin.method_10260() + 1)
                    : (l.interiorMax.method_10263() - l.interiorMin.method_10263() + 1);
            class_2350 into = l.aisleFacing.method_10153();
            rows.putIfAbsent(zPanel + ":" + plane + ":" + into.name(),
                    new RowKey(zPanel, plane, minY, maxY, width, depth, into));
        }

        for (RowKey row : rows.values()) {
            int centerT = row.zPanel ? cx : cz;
            int height = row.maxY - row.minY + 1;
            for (int t = centerT - radiusXZ; t <= centerT + radiusXZ - row.width + 1; t++) {
                int candMin = t;
                int candMax = t + row.width - 1;
                boolean overlaps = false;
                for (WarehouseLot existing : found) {
                    boolean ez = existing.doorMin.method_10260() == existing.doorMax.method_10260();
                    if (ez != row.zPanel) continue;
                    int ePlane = ez ? existing.doorMin.method_10260() : existing.doorMin.method_10263();
                    if (ePlane != row.planeCoord) continue;
                    int eMin = ez ? existing.doorMin.method_10263() : existing.doorMin.method_10260();
                    int eMax = ez ? existing.doorMax.method_10263() : existing.doorMax.method_10260();
                    if (!(candMax < eMin || candMin > eMax)) {
                        overlaps = true;
                        break;
                    }
                }
                if (overlaps) continue;

                // Check left & right door frame pillars + overhead lintel
                int leftSolid = 0, rightSolid = 0;
                for (int y = row.minY; y <= row.maxY; y++) {
                    class_2338 lp = row.zPanel ? new class_2338(candMin - 1, y, row.planeCoord) : new class_2338(row.planeCoord, y, candMin - 1);
                    class_2338 rp = row.zPanel ? new class_2338(candMax + 1, y, row.planeCoord) : new class_2338(row.planeCoord, y, candMax + 1);
                    if (!world.method_8320(lp).method_26215()) leftSolid++;
                    if (!world.method_8320(rp).method_26215()) rightSolid++;
                }
                if (leftSolid < height - 1 || rightSolid < height - 1) continue;

                int lintelSolid = 0;
                int floorSolid = 0;
                int openingAir = 0;
                for (int dt = 0; dt < row.width; dt++) {
                    int coord = candMin + dt;
                    class_2338 top = row.zPanel ? new class_2338(coord, row.maxY + 1, row.planeCoord) : new class_2338(row.planeCoord, row.maxY + 1, coord);
                    class_2338 bot = row.zPanel ? new class_2338(coord, row.minY - 1, row.planeCoord) : new class_2338(row.planeCoord, row.minY - 1, coord);
                    if (!world.method_8320(top).method_26215()) lintelSolid++;
                    if (!world.method_8320(bot).method_26215()) floorSolid++;
                    for (int y = row.minY; y <= row.maxY; y++) {
                        class_2338 dp = row.zPanel ? new class_2338(coord, y, row.planeCoord) : new class_2338(row.planeCoord, y, coord);
                        if (world.method_8320(dp).method_26215()) openingAir++;
                    }
                }
                if (lintelSolid < row.width - 1 || floorSolid < row.width - 1) continue;
                if (openingAir < (row.width * height * 3) / 4) continue;

                class_2338 dMin = row.zPanel ? new class_2338(candMin, row.minY, row.planeCoord) : new class_2338(row.planeCoord, row.minY, candMin);
                class_2338 dMax = row.zPanel ? new class_2338(candMax, row.maxY, row.planeCoord) : new class_2338(row.planeCoord, row.maxY, candMax);
                if (measureEnclosureScore(world, dMin, dMax, row.intoInterior) < 15) continue;

                found.add(buildLot(world, dMin, dMax, row.intoInterior, row.depth, row.zPanel, found.size(), rng));
                t += row.width - 1;
            }
        }
    }

    private static int measureEnclosureScore(class_3218 world, class_2338 doorMin, class_2338 doorMax, class_2350 dir) {
        int midX = (doorMin.method_10263() + doorMax.method_10263()) / 2;
        int midZ = (doorMin.method_10260() + doorMax.method_10260()) / 2;
        int score = 0;

        for (int d = 1; d <= 5; d++) {
            int cx = midX + dir.method_10148() * d;
            int cz = midZ + dir.method_10165() * d;
            boolean hasRoofAbove = false;
            for (int ry = 1; ry <= 4; ry++) {
                class_2338 rp = new class_2338(cx, doorMax.method_10264() + ry, cz);
                if (!world.method_8320(rp).method_26215()) {
                    score += (ry <= 2 ? 12 : 6);
                    hasRoofAbove = true;
                }
            }
            if (!hasRoofAbove) {
                score -= 15; // Open sky = street aisle!
            }
        }

        int d = measureInteriorDepth(world, doorMin, doorMax, dir);
        if (d >= 2 && d <= 16) {
            score += 10;
        }
        return score;
    }

    private static int measureInteriorDepth(class_3218 world, class_2338 doorMin, class_2338 doorMax, class_2350 dir) {
        int midX = (doorMin.method_10263() + doorMax.method_10263()) / 2;
        int midZ = (doorMin.method_10260() + doorMax.method_10260()) / 2;
        int checkY = doorMin.method_10264() + 1; // 1 block above floor so floor wires/props don't block
        for (int d = 1; d <= 16; d++) {
            class_2338 p = new class_2338(midX + dir.method_10148() * d, checkY, midZ + dir.method_10165() * d);
            class_2680 st = world.method_8320(p);
            if (!st.method_26215() && st.method_50011()) {
                return Math.max(1, d - 1);
            }
        }
        return 99;
    }
}

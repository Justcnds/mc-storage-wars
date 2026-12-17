package com.storagewars.hot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.storagewars.shell.SwBotEntity;
import com.storagewars.shell.SwBridge;
import com.storagewars.shell.SwItems;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1299;
import net.minecraft.class_1304;
import net.minecraft.class_1308;
import net.minecraft.class_1309;
import net.minecraft.class_1542;
import net.minecraft.class_1738;
import net.minecraft.class_1743;
import net.minecraft.class_1799;
import net.minecraft.class_1829;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_2398;
import net.minecraft.class_2561;
import net.minecraft.class_2586;
import net.minecraft.class_2595;
import net.minecraft.class_2621;
import net.minecraft.class_2680;
import net.minecraft.class_2746;
import net.minecraft.class_2769;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3719;
import net.minecraft.server.MinecraftServer;

import java.util.*;

/**
 * Full Player-Model AI Contestant engine:
 *  - Uses SwBotEntity (real Steve/Alex/Ari/Kai/Noor/Sunny player models)
 *  - Walks & sprints physically into won warehouses to open chests & loot gear/cash
 *  - Actively fights both other AI players and human players in PVP_FIGHT
 */
public final class BotContestantEngine {
    public enum Personality {
        HIGH_ROLLER(1.45, 2.55, 100),
        BARGAIN_HUNTER(0.95, 1.65, 50),
        SNIPER(1.15, 2.15, 50);

        public final double minMult;
        public final double maxMult;
        public final int step;

        Personality(double minMult, double maxMult, int step) {
            this.minMult = minMult;
            this.maxMult = maxMult;
            this.step = step;
        }
    }

    public static final class BotProfile {
        public UUID uuid;
        public String name;
        public Personality personality;
        public int skinIndex = 0;
        public UUID entityUuid = null;
        public int gearScore = 0;
        public int lotCap = 0;
        public int lastLotSeen = -1;
        public int nextActionDelay = 30;
        public int lootingLotIndex = -1;
        public int lootingTicks = 0;
        public boolean lootedChestOnce = false;
        public int attackCooldown = 0;
        public boolean hasEatenSteak = false;
    }

    private static final String[] BOT_NAMES = {
            "阿强", "莉莉", "老六", "富哥", "小美", "狂徒"
    };

    private final Map<UUID, BotProfile> bots = new LinkedHashMap<>();

    public synchronized boolean isBot(UUID uuid) {
        return uuid != null && bots.containsKey(uuid);
    }

    public synchronized Collection<BotProfile> all() {
        return new ArrayList<>(bots.values());
    }

    public synchronized int count() {
        return bots.size();
    }

    public synchronized BotProfile findByEntityUuid(UUID entityUuid) {
        if (entityUuid == null) return null;
        for (BotProfile b : bots.values()) {
            if (entityUuid.equals(b.entityUuid)) return b;
        }
        return null;
    }

    public synchronized BotProfile getByUuid(UUID botUuid) {
        return botUuid != null ? bots.get(botUuid) : null;
    }

    public synchronized List<BotProfile> spawnBots(
            class_3218 world, class_2338 center, int addCount, int startMoney,
            Map<UUID, StorageWarsManager.PlayerState> playerMap, Random rng) {
        List<BotProfile> created = new ArrayList<>();
        int existing = bots.size();
        for (int i = 0; i < addCount; i++) {
            int nameIdx = existing + i;
            String name = nameIdx < BOT_NAMES.length ? BOT_NAMES[nameIdx] : ("选手" + (nameIdx + 1));
            BotProfile bp = new BotProfile();
            bp.uuid = UUID.randomUUID();
            bp.name = name;
            bp.skinIndex = nameIdx % 6;
            bp.personality = Personality.values()[nameIdx % Personality.values().length];
            bots.put(bp.uuid, bp);

            StorageWarsManager.PlayerState ps = new StorageWarsManager.PlayerState();
            ps.uuid = bp.uuid;
            ps.name = name;
            ps.balance = startMoney;
            ps.alive = true;
            playerMap.put(bp.uuid, ps);

            spawnPlayerAvatar(world, center, bp, nameIdx, false);
            created.add(bp);
        }
        return created;
    }

    public synchronized void clearAll(class_3218 world, Map<UUID, StorageWarsManager.PlayerState> playerMap) {
        for (BotProfile bp : bots.values()) {
            despawnEntity(world, bp);
            playerMap.remove(bp.uuid);
        }
        bots.clear();
        // Also sweep any orphaned SwBotEntity left behind before snapshot persistence
        if (world != null) {
            List<SwBotEntity> toRemove = new ArrayList<>();
            for (class_1297 ent : world.method_27909()) {
                if (ent instanceof SwBotEntity bot) {
                    toRemove.add(bot);
                }
            }
            for (SwBotEntity bot : toRemove) {
                bot.method_31472();
            }
        }
    }

    public synchronized JsonArray exportSnapshotJson() {
        JsonArray arr = new JsonArray();
        for (BotProfile bp : bots.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("uuid", bp.uuid.toString());
            o.addProperty("name", bp.name);
            o.addProperty("personality", bp.personality.name());
            o.addProperty("skinIndex", bp.skinIndex);
            if (bp.entityUuid != null) o.addProperty("entityUuid", bp.entityUuid.toString());
            o.addProperty("gearScore", bp.gearScore);
            o.addProperty("lotCap", bp.lotCap);
            o.addProperty("lastLotSeen", bp.lastLotSeen);
            o.addProperty("nextActionDelay", bp.nextActionDelay);
            o.addProperty("lootingLotIndex", bp.lootingLotIndex);
            o.addProperty("lootingTicks", bp.lootingTicks);
            o.addProperty("lootedChestOnce", bp.lootedChestOnce);
            o.addProperty("attackCooldown", bp.attackCooldown);
            o.addProperty("hasEatenSteak", bp.hasEatenSteak);
            arr.add(o);
        }
        return arr;
    }

    public synchronized void restoreSnapshotJson(JsonArray arr) {
        bots.clear();
        if (arr == null) return;
        for (JsonElement el : arr) {
            try {
                JsonObject o = el.getAsJsonObject();
                BotProfile bp = new BotProfile();
                bp.uuid = UUID.fromString(o.get("uuid").getAsString());
                bp.name = o.get("name").getAsString();
                bp.personality = Personality.valueOf(o.get("personality").getAsString());
                bp.skinIndex = o.get("skinIndex").getAsInt();
                if (o.has("entityUuid") && !o.get("entityUuid").getAsString().isBlank()) {
                    bp.entityUuid = UUID.fromString(o.get("entityUuid").getAsString());
                }
                bp.gearScore = o.get("gearScore").getAsInt();
                bp.lotCap = o.get("lotCap").getAsInt();
                bp.lastLotSeen = o.get("lastLotSeen").getAsInt();
                bp.nextActionDelay = o.get("nextActionDelay").getAsInt();
                bp.lootingLotIndex = o.get("lootingLotIndex").getAsInt();
                bp.lootingTicks = o.get("lootingTicks").getAsInt();
                bp.lootedChestOnce = o.get("lootedChestOnce").getAsBoolean();
                bp.attackCooldown = o.get("attackCooldown").getAsInt();
                bp.hasEatenSteak = o.get("hasEatenSteak").getAsBoolean();
                bots.put(bp.uuid, bp);
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Ensures every tracked BotProfile still points to a live SwBotEntity after hot-reload;
     * respawns missing ones or adopts orphaned SwBotEntities from pre-patch reloads.
     */
    public synchronized void rebindOrAdoptAfterReload(
            class_3218 world, class_2338 center, Map<UUID, StorageWarsManager.PlayerState> playerMap,
            int startMoney, boolean shouldEntitiesExist) {
        if (world == null) return;
        if (bots.isEmpty()) {
            int idx = 0;
            for (class_1297 ent : world.method_27909()) {
                if (!(ent instanceof SwBotEntity orphan) || !orphan.method_5805()) continue;
                String rawName = orphan.method_5477().getString()
                        .replace("§b", "").replace("§c⚔ ", "").replace("§c", "").trim();
                if (rawName.isBlank()) rawName = "选手" + (idx + 1);
                BotProfile bp = new BotProfile();
                bp.uuid = UUID.randomUUID();
                bp.name = rawName;
                bp.skinIndex = orphan.getSkinIndex();
                bp.personality = Personality.values()[idx % Personality.values().length];
                bp.entityUuid = orphan.method_5667();
                bots.put(bp.uuid, bp);

                StorageWarsManager.PlayerState ps = new StorageWarsManager.PlayerState();
                ps.uuid = bp.uuid;
                ps.name = bp.name;
                ps.balance = startMoney;
                ps.alive = true;
                playerMap.put(bp.uuid, ps);
                idx++;
            }
            return;
        }

        if (!shouldEntitiesExist || center == null) return;
        int i = 0;
        for (BotProfile bp : bots.values()) {
            StorageWarsManager.PlayerState ps = playerMap.get(bp.uuid);
            if (ps == null || !ps.alive) {
                i++;
                continue;
            }
            class_1297 ent = bp.entityUuid != null ? world.method_14190(bp.entityUuid) : null;
            if (ent == null || !ent.method_5805()) {
                spawnPlayerAvatar(world, center, bp, i, false);
            }
            i++;
        }
    }

    public synchronized List<String> removeLastBots(class_3218 world, Map<UUID, StorageWarsManager.PlayerState> playerMap, int removeCount) {
        List<String> removed = new ArrayList<>();
        if (removeCount <= 0 || bots.isEmpty()) return removed;
        List<UUID> keys = new ArrayList<>(bots.keySet());
        for (int i = keys.size() - 1; i >= 0 && removed.size() < removeCount; i--) {
            UUID id = keys.get(i);
            BotProfile bp = bots.remove(id);
            if (bp != null) {
                despawnEntity(world, bp);
                playerMap.remove(id);
                removed.add(bp.name);
            }
        }
        return removed;
    }

    public synchronized void resetForNewRound(class_3218 world, class_2338 center, int startMoney,
                                              Map<UUID, StorageWarsManager.PlayerState> playerMap, Random rng) {
        int i = 0;
        for (BotProfile bp : bots.values()) {
            bp.gearScore = 0;
            bp.lotCap = 0;
            bp.lastLotSeen = -1;
            bp.lootingLotIndex = -1;
            bp.lootingTicks = 0;
            bp.lootedChestOnce = false;
            bp.attackCooldown = 0;
            bp.hasEatenSteak = false;
            StorageWarsManager.PlayerState ps = playerMap.get(bp.uuid);
            if (ps == null) {
                ps = new StorageWarsManager.PlayerState();
                ps.uuid = bp.uuid;
                ps.name = bp.name;
                playerMap.put(bp.uuid, ps);
            }
            ps.balance = startMoney;
            ps.alive = true;
            ps.kills = 0;
            ps.lotsWon = 0;
            despawnEntity(world, bp);
            spawnPlayerAvatar(world, center, bp, i++, false);
        }
    }

    private class_1308 spawnPlayerAvatar(class_3218 world, class_2338 center, BotProfile bp, int idx, boolean pvpSpawn) {
        if (world == null || center == null) return null;
        class_1308 npc = null;
        if (SwBridge.BOT_PLAYER_TYPE != null) {
            SwBotEntity playerNpc = SwBridge.BOT_PLAYER_TYPE.method_5883(world);
            if (playerNpc != null) {
                playerNpc.setSkinIndex(bp.skinIndex);
                npc = playerNpc;
            }
        }
        if (npc == null) {
            npc = class_1299.field_6051.method_5883(world); // fallback if pre-restart
        }
        if (npc == null) return null;

        double radius = pvpSpawn ? 12.0 : 2.8;
        double ang = (idx * 2.0 * Math.PI) / Math.max(1, bots.size());
        npc.method_5814(center.method_10263() + 0.5 + Math.cos(ang) * radius,
                center.method_10264() + 0.3,
                center.method_10260() + 0.5 + Math.sin(ang) * radius);
        npc.method_5665(class_2561.method_43470((pvpSpawn ? "§c⚔ " : "§b") + bp.name));
        npc.method_5880(true);
        npc.method_5684(!pvpSpawn);
        npc.method_5977(false);

        if (pvpSpawn) {
            String weapon = bp.gearScore >= 3 ? "minecraft:diamond_sword"
                    : (bp.gearScore >= 1 ? "minecraft:iron_sword" : "minecraft:stone_sword");
            if (npc.method_6118(class_1304.field_6173).method_7960()) {
                npc.method_5673(class_1304.field_6173, LotInteriorGenerator.item(weapon, 1));
            }
            if (npc.method_6118(class_1304.field_6169).method_7960()) {
                npc.method_5673(class_1304.field_6169, LotInteriorGenerator.item(
                        bp.gearScore >= 2 ? "minecraft:iron_helmet" : "minecraft:leather_helmet", 1));
            }
            if (npc.method_6118(class_1304.field_6174).method_7960()) {
                npc.method_5673(class_1304.field_6174, LotInteriorGenerator.item(
                        bp.gearScore >= 2 ? "minecraft:diamond_chestplate" : "minecraft:iron_chestplate", 1));
            }
        } else {
            npc.method_5673(class_1304.field_6173, LotInteriorGenerator.item("minecraft:emerald", 1));
        }
        world.method_8649(npc);
        bp.entityUuid = npc.method_5667();
        return npc;
    }

    public synchronized void startBotLooting(UUID botUuid, int lotIndex) {
        BotProfile bp = bots.get(botUuid);
        if (bp != null) {
            bp.lootingLotIndex = lotIndex;
            bp.lootingTicks = 120; // 6s physical warehouse inspection + looting
            bp.lootedChestOnce = false;
        }
    }

    public synchronized void enterPvpMode(class_3218 world, class_2338 center,
                                          Map<UUID, StorageWarsManager.PlayerState> playerMap, Random rng) {
        if (world == null || center == null) return;
        int i = 0;
        for (BotProfile bp : bots.values()) {
            // Preserve any actual armor/weapon looted from chests before respawning as combat-ready player!
            class_1799 main = class_1799.field_8037;
            class_1799 helm = class_1799.field_8037;
            class_1799 chest = class_1799.field_8037;
            class_1799 legs = class_1799.field_8037;
            class_1799 boots = class_1799.field_8037;
            if (bp.entityUuid != null) {
                class_1297 prev = world.method_14190(bp.entityUuid);
                if (prev instanceof class_1308 oldMob) {
                    main = oldMob.method_6118(class_1304.field_6173).method_7972();
                    helm = oldMob.method_6118(class_1304.field_6169).method_7972();
                    chest = oldMob.method_6118(class_1304.field_6174).method_7972();
                    legs = oldMob.method_6118(class_1304.field_6171).method_7972();
                    boots = oldMob.method_6118(class_1304.field_6172).method_7972();
                }
            }
            despawnEntity(world, bp);
            StorageWarsManager.PlayerState ps = playerMap.get(bp.uuid);
            if (ps == null || !ps.alive) continue;

            class_1308 fighter = spawnPlayerAvatar(world, center, bp, i++, true);
            if (fighter != null) {
                if (!main.method_7960() && main.method_7909() != LotInteriorGenerator.item("minecraft:emerald", 1).method_7909()) {
                    fighter.method_5673(class_1304.field_6173, main);
                }
                if (!helm.method_7960()) fighter.method_5673(class_1304.field_6169, helm);
                if (!chest.method_7960()) fighter.method_5673(class_1304.field_6174, chest);
                if (!legs.method_7960()) fighter.method_5673(class_1304.field_6171, legs);
                if (!boots.method_7960()) fighter.method_5673(class_1304.field_6172, boots);
            }
        }
    }

    public synchronized void despawnAllEntities(class_3218 world) {
        for (BotProfile bp : bots.values()) {
            despawnEntity(world, bp);
        }
    }

    private void despawnEntity(class_3218 world, BotProfile bp) {
        if (world != null && bp.entityUuid != null) {
            class_1297 e = world.method_14190(bp.entityUuid);
            if (e != null) e.method_31472();
        }
        bp.entityUuid = null;
    }

    public synchronized void tickBotLooting(
            class_3218 world, List<WarehouseLot> lots, Map<UUID, StorageWarsManager.PlayerState> playerMap,
            Random rng, LootBroadcastCallback onBroadcast) {
        if (world == null || bots.isEmpty()) return;
        for (BotProfile bp : bots.values()) {
            if (bp.lootingLotIndex <= 0 || bp.lootingTicks <= 0) continue;
            WarehouseLot targetLot = null;
            for (WarehouseLot l : lots) {
                if (l.index == bp.lootingLotIndex) {
                    targetLot = l;
                    break;
                }
            }
            if (targetLot == null) {
                bp.lootingLotIndex = -1;
                bp.lootingTicks = 0;
                continue;
            }
            bp.lootingTicks--;
            class_1297 ent = bp.entityUuid != null ? world.method_14190(bp.entityUuid) : null;
            if (!(ent instanceof class_1308 mob)) continue;

            if (bp.lootingTicks > 25) {
                // Sprint into the opened warehouse interior!
                class_2338 inside = targetLot.getInteriorCenterFloor();
                mob.method_5942().method_6337(inside.method_10263() + 0.5, inside.method_10264(), inside.method_10260() + 0.5, 1.15);

                double dSq = mob.method_5649(inside.method_10263() + 0.5, inside.method_10264(), inside.method_10260() + 0.5);
                if (!bp.lootedChestOnce && (dSq <= 16.0 || bp.lootingTicks <= 55)) {
                    bp.lootedChestOnce = true;
                    mob.method_6104(class_1268.field_5808);
                    String msg = actuallyLootWarehouseInterior(world, mob, targetLot, bp, playerMap.get(bp.uuid), rng);
                    if (msg != null && !msg.isEmpty()) {
                        onBroadcast.announce(msg);
                    }
                }
            } else {
                if (bp.lootingTicks == 25) {
                    closeOpenedContainersInLot(world, targetLot);
                }
                // Walk back out onto the promenade
                class_2338 front = targetLot.getFrontStandPos();
                mob.method_5942().method_6337(front.method_10263() + 0.5, front.method_10264(), front.method_10260() + 0.5, 1.0);
                if (bp.lootingTicks <= 1) {
                    bp.lootingLotIndex = -1;
                }
            }
        }
    }

    private String actuallyLootWarehouseInterior(
            class_3218 world, class_1308 mob, WarehouseLot lot, BotProfile bp,
            StorageWarsManager.PlayerState ps, Random rng) {
        int lootedItems = 0;
        int cashGained = 0;
        int pawnGained = 0;

        // 1. Physically open BOTH chests AND barrels inside the warehouse and loot real gear/cash!
        for (int x = lot.interiorMin.method_10263(); x <= lot.interiorMax.method_10263(); x++) {
            for (int y = lot.interiorMin.method_10264(); y <= lot.interiorMax.method_10264(); y++) {
                for (int z = lot.interiorMin.method_10260(); z <= lot.interiorMax.method_10260(); z++) {
                    class_2338 p = new class_2338(x, y, z);
                    class_2586 be = world.method_8321(p);
                    if (!(be instanceof class_2621 container)) continue;

                    class_2680 bs = world.method_8320(p);
                    if (be instanceof class_3719) {
                        LotInteriorGenerator.playSound(world, p, "block.barrel.open", 0.85f, 1.0f);
                        class_2769<?> prop = bs.method_26204().method_9595().method_11663("open");
                        if (prop instanceof class_2746 boolProp) {
                            world.method_8652(p, bs.method_11657(boolProp, true), 3);
                        }
                    } else if (be instanceof class_2595) {
                        LotInteriorGenerator.playSound(world, p, "block.chest.open", 0.85f, 1.05f);
                        world.method_8427(p, bs.method_26204(), 1, 1);
                    }
                    world.method_14199(class_2398.field_11205, x + 0.5, y + 1.0, z + 0.5, 10, 0.35, 0.35, 0.35, 0.04);

                    for (int s = 0; s < container.method_5439(); s++) {
                        class_1799 st = container.method_5438(s);
                        if (st.method_7960()) continue;
                        int cash = SwItems.getCashValue(st.method_7909());
                        if (cash > 0) {
                            cashGained += cash * st.method_7947();
                            container.method_5447(s, class_1799.field_8037);
                            lootedItems += st.method_7947();
                        } else if (st.method_7909() instanceof class_1738 armor) {
                            mob.method_5673(armor.method_7685(), st.method_7972());
                            bp.gearScore += 2;
                            container.method_5447(s, class_1799.field_8037);
                            lootedItems++;
                        } else if (st.method_7909() instanceof class_1829 || st.method_7909() instanceof class_1743) {
                            mob.method_5673(class_1304.field_6173, st.method_7972());
                            bp.gearScore += 2;
                            container.method_5447(s, class_1799.field_8037);
                            lootedItems++;
                        } else {
                            int val = ItemValuationRegistry.getStackPawnValue(st);
                            if (val > 0) {
                                pawnGained += val;
                                container.method_5447(s, class_1799.field_8037);
                                lootedItems += st.method_7947();
                            }
                        }
                    }
                    container.method_5431();
                }
            }
        }

        // 2. Also pick up any dropped item entities in the warehouse
        class_238 box = new class_238(
                lot.interiorMin.method_10263(), lot.interiorMin.method_10264(), lot.interiorMin.method_10260(),
                lot.interiorMax.method_10263() + 1, lot.interiorMax.method_10264() + 1, lot.interiorMax.method_10260() + 1
        );
        for (class_1542 drop : world.method_18467(class_1542.class, box)) {
            class_1799 st = drop.method_6983();
            int val = SwItems.getCashValue(st.method_7909());
            if (val > 0) cashGained += val * st.method_7947();
            else pawnGained += ItemValuationRegistry.getStackPawnValue(st);
            lootedItems++;
            drop.method_31472();
        }

        if (ps != null) {
            ps.balance += cashGained + pawnGained;
        }
        if (lootedItems == 0) {
            return resolveBotLotReward(bp, ps, lot.rolledOutcome, LotInteriorGenerator.computeMaxLotValueCap(lot), rng);
        }
        StringBuilder sb = new StringBuilder("§b").append(bp.name).append(" §f进仓搜刮了 §e").append(lootedItems).append(" §f件物资");
        if (cashGained + pawnGained > 0) {
            sb.append(" §7(入账+典当 §a+$").append(cashGained + pawnGained).append("§7)");
        }
        if (bp.gearScore > 0) {
            sb.append(" §6[武装强化]");
        }
        return sb.toString();
    }

    private void closeOpenedContainersInLot(class_3218 world, WarehouseLot lot) {
        if (world == null || lot == null) return;
        for (int x = lot.interiorMin.method_10263(); x <= lot.interiorMax.method_10263(); x++) {
            for (int y = lot.interiorMin.method_10264(); y <= lot.interiorMax.method_10264(); y++) {
                for (int z = lot.interiorMin.method_10260(); z <= lot.interiorMax.method_10260(); z++) {
                    class_2338 p = new class_2338(x, y, z);
                    class_2586 be = world.method_8321(p);
                    class_2680 bs = world.method_8320(p);
                    if (be instanceof class_3719) {
                        class_2769<?> prop = bs.method_26204().method_9595().method_11663("open");
                        if (prop instanceof class_2746 boolProp && Boolean.TRUE.equals(bs.method_11654(boolProp))) {
                            world.method_8652(p, bs.method_11657(boolProp, false), 3);
                            LotInteriorGenerator.playSound(world, p, "block.barrel.close", 0.7f, 1.0f);
                        }
                    } else if (be instanceof class_2595) {
                        world.method_8427(p, bs.method_26204(), 1, 0);
                    }
                }
            }
        }
    }

    public synchronized void tickPvpCombat(
            MinecraftServer server, class_3218 world,
            Map<UUID, StorageWarsManager.PlayerState> playerMap,
            UUID hostUuid, boolean hostCanAlsoPlay) {
        if (world == null || bots.isEmpty()) return;

        // Collect all living combat participants (other alive AI bots + alive survival/adventure human players)
        List<class_1309> combatants = new ArrayList<>();
        for (BotProfile other : bots.values()) {
            StorageWarsManager.PlayerState ops = playerMap.get(other.uuid);
            if (ops == null || !ops.alive || other.entityUuid == null) continue;
            class_1297 e = world.method_14190(other.entityUuid);
            if (e instanceof class_1309 living && living.method_5805()) {
                combatants.add(living);
            }
        }
        for (class_3222 sp : server.method_3760().method_14571()) {
            if (sp.method_5667().equals(hostUuid) && !hostCanAlsoPlay) continue;
            if (sp.method_7325() || sp.method_7337() || !sp.method_5805()) continue;
            StorageWarsManager.PlayerState hps = playerMap.get(sp.method_5667());
            if (hps != null && hps.alive) {
                combatants.add(sp);
            }
        }

        for (BotProfile bp : bots.values()) {
            StorageWarsManager.PlayerState ps = playerMap.get(bp.uuid);
            if (ps == null || !ps.alive || bp.entityUuid == null) continue;
            class_1297 e = world.method_14190(bp.entityUuid);
            if (!(e instanceof class_1308 mob) || !mob.method_5805()) continue;

            if (bp.attackCooldown > 0) bp.attackCooldown--;

            // Eat steak once when low HP
            if (mob.method_6032() <= 8.5f && !bp.hasEatenSteak) {
                bp.hasEatenSteak = true;
                mob.method_6025(6.0f);
                LotInteriorGenerator.playSound(world, mob.method_24515(), "entity.generic.eat", 0.9f, 1.0f);
                world.method_14199(class_2398.field_11201, mob.method_23317(), mob.method_23320(), mob.method_23321(), 6, 0.25, 0.25, 0.25, 0.02);
            }

            // Pick nearest enemy
            class_1309 nearest = null;
            double bestDistSq = 64.0 * 64.0;
            for (class_1309 cand : combatants) {
                if (cand == mob || !cand.method_5805()) continue;
                double dSq = mob.method_5858(cand);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    nearest = cand;
                }
            }

            if (nearest != null) {
                mob.method_5980(nearest);
                mob.method_5988().method_6226(nearest, 35f, 35f);
                mob.method_5942().method_6337(nearest.method_23317(), nearest.method_23318(), nearest.method_23321(), 1.28);

                if (bestDistSq <= 7.2 && bp.attackCooldown <= 0) {
                    mob.method_6104(class_1268.field_5808);
                    mob.method_6121(nearest);
                    bp.attackCooldown = 14;
                }
            }
        }
    }

    /**
     * AI Bidding Brain & Promenade Movement. Returns winning BotProfile + bid amount when a bot decides to bid.
     */
    public synchronized void tickAuctionAndPawning(
            class_3218 world, WarehouseLot activeLot, int currentBid, UUID leaderUuid,
            int bidTicksRemaining, Map<UUID, StorageWarsManager.PlayerState> playerMap,
            Random rng, BiBidCallback onBid) {
        if (bots.isEmpty() || activeLot == null) return;

        class_2338 stand = activeLot.getFrontStandPos();
        int minNext = (leaderUuid == null) ? activeLot.startPrice : (currentBid + 50);

        for (BotProfile bp : bots.values()) {
            StorageWarsManager.PlayerState ps = playerMap.get(bp.uuid);
            if (ps == null || !ps.alive) continue;

            // Only move idle bots who aren't currently busy looting another warehouse
            if (bp.lootingLotIndex <= 0 && world != null && bp.entityUuid != null && rng.nextInt(40) == 0) {
                class_1297 ent = world.method_14190(bp.entityUuid);
                if (ent instanceof class_1308 mob) {
                    mob.method_5942().method_6337(
                            stand.method_10263() + (rng.nextDouble() - 0.5) * 4.5,
                            stand.method_10264(),
                            stand.method_10260() + (rng.nextDouble() - 0.5) * 4.5,
                            0.85);
                }
            }

            if (bp.lastLotSeen != activeLot.index) {
                bp.lastLotSeen = activeLot.index;
                double m = bp.personality.minMult + rng.nextDouble() * (bp.personality.maxMult - bp.personality.minMult);
                bp.lotCap = Math.min(ps.balance, (int) Math.round(activeLot.startPrice * m / 50.0) * 50);
                bp.nextActionDelay = 18 + rng.nextInt(32);
            }

            if (bp.uuid.equals(leaderUuid)) continue;
            if (ps.balance < minNext || minNext > bp.lotCap) continue;

            if (bp.personality == Personality.SNIPER && bidTicksRemaining > 110) continue;

            bp.nextActionDelay--;
            if (bp.nextActionDelay <= 0) {
                bp.nextActionDelay = 24 + rng.nextInt(36);
                int step = (bp.personality == Personality.HIGH_ROLLER && ps.balance >= currentBid + 100 && bp.lotCap >= currentBid + 100) ? 100 : 50;
                int offer = (leaderUuid == null) ? activeLot.startPrice : Math.min(ps.balance, currentBid + step);
                if (offer <= bp.lotCap && offer >= minNext) {
                    onBid.bid(bp, ps, offer);
                    break;
                }
            }
        }
    }

    /**
     * Fallback reward calculation when chest contains no countable vanilla stacks, strictly capped by warehouse budget.
     */
    public synchronized String resolveBotLotReward(BotProfile bp, StorageWarsManager.PlayerState ps, String outcome, int maxCap, Random rng) {
        if (bp == null || ps == null) return "";
        int cap = Math.max(30, maxCap);
        return switch (outcome) {
            case "JACKPOT_CASH" -> {
                int cashFound = Math.min(cap, 200 + rng.nextInt(3) * 100);
                ps.balance += cashFound;
                yield "§b" + bp.name + " §f翻出了现金支票 §a+$" + cashFound + " §7(当前 $" + ps.balance + ")！";
            }
            case "COMBAT_GEAR" -> {
                bp.gearScore += 2;
                int pawn = (ps.balance < 250) ? Math.min(cap / 2, 100 + rng.nextInt(80)) : 0;
                if (pawn > 0) {
                    ps.balance += pawn;
                    yield "§b" + bp.name + " §f留了一套主战装备，把多余武器典当了 §a+$" + pawn + " §7(当前 $" + ps.balance + ")！";
                }
                yield "§b" + bp.name + " §f穿上了一身精良甲胄准备迎战！";
            }
            case "SURPRISE_EVENT" -> {
                int bonus = rng.nextBoolean() ? Math.min(cap, 250) : 0;
                ps.balance += bonus;
                bp.gearScore += 1;
                yield bonus > 0
                        ? "§b" + bp.name + " §f触发隐藏暗格捡走 §a+$" + bonus + " §f并强化了装备！"
                        : "§b" + bp.name + " §f拆开了秘密礼盒，全副武装！";
            }
            default -> {
                int junk = Math.min(cap, 45);
                ps.balance += junk;
                yield "§7" + bp.name + " 翻遍了废品堆，只卖出 $" + junk + " 破烂费。";
            }
        };
    }

    @FunctionalInterface
    public interface BiBidCallback {
        void bid(BotProfile bot, StorageWarsManager.PlayerState ps, int offer);
    }

    @FunctionalInterface
    public interface LootBroadcastCallback {
        void announce(String msg);
    }
}

package com.storagewars.hot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.storagewars.shell.SwBridge;
import com.storagewars.shell.SwItems;
import net.minecraft.class_1282;
import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1493;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1934;
import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2398;
import net.minecraft.class_2561;
import net.minecraft.class_2784;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_5218;
import net.minecraft.class_5889;
import net.minecraft.server.MinecraftServer;

import java.nio.file.Path;
import java.util.*;

/**
 * Authoritative game state machine with Host controls, AI bidding/PvP contestants,
 * solo self-play test mode, item pawning, and Broke-to-PvP Battle Royale showdown.
 */
public final class StorageWarsManager {
    private static final StorageWarsManager INSTANCE = new StorageWarsManager();

    public static StorageWarsManager get() {
        return INSTANCE;
    }

    public enum MatchPhase {
        IDLE,
        HOST_PREVIEW,
        BIDDING,
        LOOT_GRACE,
        SELL_GRACE,
        PVP_PREP,
        PVP_FIGHT,
        FINISHED
    }

    public static final class PlayerState {
        public UUID uuid;
        public String name;
        public int balance = 1000;
        public boolean alive = true;
        public int kills = 0;
        public int lotsWon = 0;
    }

    private final List<WarehouseLot> lots = new ArrayList<>();
    private final Map<UUID, PlayerState> players = new LinkedHashMap<>();
    private final Map<UUID, class_2338> wandPos1 = new HashMap<>();
    private final Map<UUID, class_2338> wandPos2 = new HashMap<>();
    private final BotContestantEngine botEngine = new BotContestantEngine();
    private final Random rng = new Random();

    private MatchPhase phase = MatchPhase.IDLE;
    private UUID hostUuid = null;
    private String hostName = "";
    private boolean hostCanAlsoPlay = false; // Solo test toggle: allows Host to also bid/pawn/fight!
    private int startingMoney = 1000;
    private boolean initializedFromDisk = false;

    private int selectedLotIndex = -1;
    private int currentBid = 0;
    private UUID leaderUuid = null;
    private String leaderName = "";
    private int bidTicksRemaining = 0;
    private int lootGraceTicksRemaining = 0;
    private int sellGraceTicksRemaining = 0;
    private int pvpPrepTicksRemaining = 0;
    private int pvpElapsedTicks = 0;
    private String winnerName = "";

    private int activePeekLotIndex = -1;
    private int peekTicksRemaining = 0;

    private long serverTicks = 0L;
    private int syncCounter = 0;
    private class_2338 arenaCenter = null;
    private boolean runtimeRestoreAttempted = false;
    private final Map<UUID, Long> lastRescueWarnTick = new HashMap<>();
    private long lastDamageDebugTick = 0L;

    private static final String HOT_SNAPSHOT_PROP = "storagewars.runtime_snapshot_v1";

    private StorageWarsManager() {}

    public synchronized boolean isHost(UUID uuid) {
        return uuid != null && uuid.equals(hostUuid);
    }

    public synchronized boolean isHostPlayingEnabled() {
        return hostCanAlsoPlay;
    }

    public synchronized boolean canParticipantAct(UUID uuid) {
        return !isHost(uuid) || hostCanAlsoPlay;
    }

    public synchronized boolean canSellRightNow() {
        return phase != MatchPhase.PVP_PREP && phase != MatchPhase.PVP_FIGHT;
    }

    private class_3218 overworld(MinecraftServer server) {
        return server.method_3847(class_1937.field_25179);
    }

    private Path worldDir(MinecraftServer server) {
        return server.method_27050(class_5218.field_24188);
    }

    private synchronized void ensureLoaded(MinecraftServer server) {
        if (initializedFromDisk || server == null) return;
        initializedFromDisk = true;
        List<WarehouseLot> loaded = WarehouseSnapshot.loadLots(worldDir(server));
        if (!loaded.isEmpty()) {
            lots.clear();
            lots.addAll(loaded);
            recomputeArenaCenter();
            if (selectedLotIndex < 0 && !lots.isEmpty()) {
                selectedLotIndex = lots.get(0).index;
            }
        }
    }

    private void recomputeArenaCenter() {
        if (lots.isEmpty()) {
            arenaCenter = null;
            return;
        }
        long sx = 0, sy = 0, sz = 0;
        for (WarehouseLot lot : lots) {
            class_2338 f = lot.getFrontStandPos();
            sx += f.method_10263();
            sy += f.method_10264();
            sz += f.method_10260();
        }
        int n = lots.size();
        arenaCenter = new class_2338((int) (sx / n), (int) (sy / n), (int) (sz / n));
    }

    private WarehouseLot findLot(int idx) {
        for (WarehouseLot l : lots) {
            if (l.index == idx) return l;
        }
        return null;
    }

    private WarehouseLot firstUnopenedLot() {
        for (WarehouseLot l : lots) {
            if (l.status == WarehouseLot.LotStatus.UNOPENED) return l;
        }
        return null;
    }

    private int countRemainingLots() {
        int c = 0;
        for (WarehouseLot l : lots) {
            if (l.status == WarehouseLot.LotStatus.UNOPENED || l.status == WarehouseLot.LotStatus.BIDDING) c++;
        }
        return c;
    }

    private int getMinRemainingStartBid() {
        int min = Integer.MAX_VALUE;
        for (WarehouseLot l : lots) {
            if (l.status == WarehouseLot.LotStatus.UNOPENED) {
                min = Math.min(min, l.startPrice);
            }
        }
        return min == Integer.MAX_VALUE ? 0 : min;
    }

    private void broadcast(MinecraftServer server, String msg) {
        class_2561 txt = class_2561.method_43470(msg);
        for (class_3222 p : server.method_3760().method_14571()) {
            p.method_43496(txt);
        }
    }

    private void broadcastSound(MinecraftServer server, String soundId, float pitch) {
        class_3218 w = overworld(server);
        if (w == null) return;
        for (class_3222 p : server.method_3760().method_14571()) {
            LotInteriorGenerator.playSound(w, p.method_24515(), soundId, 0.8f, pitch);
        }
    }

    public synchronized void onPlayerJoin(class_3222 player) {
        ensureLoaded(player.method_5682());
        ensureRestoredAfterReload(player.method_5682());
        if (hostUuid == null && player.method_5687(2)) {
            this.hostUuid = player.method_5667();
            this.hostName = player.method_5477().getString();
        }
        if (phase != MatchPhase.IDLE) {
            if (canParticipantAct(player.method_5667()) && !players.containsKey(player.method_5667())) {
                PlayerState ps = new PlayerState();
                ps.uuid = player.method_5667();
                ps.name = player.method_5477().getString();
                ps.balance = startingMoney;
                ps.alive = (phase != MatchPhase.PVP_FIGHT && phase != MatchPhase.FINISHED);
                players.put(ps.uuid, ps);
            }
        }
        syncOne(player);
        if (isHost(player.method_5667()) || player.method_5687(2)) {
            syncHostDossierTo(player);
        }
        if (phase != MatchPhase.PVP_FIGHT) {
            resetWorldBorder(overworld(player.method_5682()));
        }
    }

    public synchronized void setHost(class_3222 target, class_3222 feedback) {
        ensureLoaded(target.method_5682());
        this.hostUuid = target.method_5667();
        this.hostName = target.method_5477().getString();
        if (!hostCanAlsoPlay) {
            players.remove(hostUuid);
        }
        giveHostTabletIfMissing(target);
        syncHostDossierTo(target);
        syncAll(target.method_5682());
        if (feedback != null) {
            feedback.method_43496(class_2561.method_43470("§e[仓库拍卖] §a已任命 §f" + hostName + " §a为主持人并发放手持控制台！"));
        }
    }

    public synchronized void clearHost(MinecraftServer server, class_3222 feedback) {
        this.hostUuid = null;
        this.hostName = "";
        syncAll(server);
        if (feedback != null) {
            feedback.method_43496(class_2561.method_43470("§e[仓库拍卖] §a已取消主持人身份，你现在是纯参拍玩家。"));
        }
    }

    public synchronized void toggleTestMode(class_3222 actor) {
        MinecraftServer server = actor.method_5682();
        hostCanAlsoPlay = !hostCanAlsoPlay;
        if (hostCanAlsoPlay && isHost(actor.method_5667())) {
            actor.method_6033(20f);
            actor.field_6017 = 0f;
            actor.method_5730();
            if (!players.containsKey(actor.method_5667())) {
                PlayerState ps = new PlayerState();
                ps.uuid = actor.method_5667();
                ps.name = actor.method_5477().getString();
                ps.balance = startingMoney;
                ps.alive = true;
                players.put(ps.uuid, ps);
            }
        } else if (!hostCanAlsoPlay && hostUuid != null) {
            players.remove(hostUuid);
        }
        broadcast(server, "§d[测试模式] §f主持人兼任参拍玩家已" + (hostCanAlsoPlay ? "§a开启 (可按[B]/[Z][X][C]竞价当铺与参战!)" : "§c关闭"));
        syncAll(server);
    }

    public synchronized void addAiBots(class_3222 actor, int count) {
        MinecraftServer server = actor.method_5682();
        ensureLoaded(server);
        class_3218 world = overworld(server);
        class_2338 center = arenaCenter != null ? arenaCenter : actor.method_24515();
        int clamped = Math.max(1, Math.min(6 - botEngine.count(), count));
        if (clamped <= 0) {
            actor.method_43496(class_2561.method_43470("§e最多添加 6 名 AI 陪拍玩家！可用 /sw bot clear 清空。"));
            return;
        }
        List<BotContestantEngine.BotProfile> added = botEngine.spawnBots(world, center, clamped, startingMoney, players, rng);
        StringBuilder sb = new StringBuilder();
        for (BotContestantEngine.BotProfile b : added) sb.append(b.name).append(" ");
        broadcast(server, "§b[AI 陪拍] §a已加入 " + added.size() + " 位智能对手：§f" + sb);
        syncAll(server);
    }

    public synchronized void clearAiBots(class_3222 actor) {
        MinecraftServer server = actor != null ? actor.method_5682() : null;
        if (server == null) return;
        botEngine.clearAll(overworld(server), players);
        broadcast(server, "§e[AI 陪拍] §7已清除所有 AI 玩家。");
        syncAll(server);
    }

    public synchronized void removeAiBots(class_3222 actor, int count) {
        if (actor == null) return;
        MinecraftServer server = actor.method_5682();
        ensureLoaded(server);
        List<String> removed = botEngine.removeLastBots(overworld(server), players, Math.max(1, count));
        if (removed.isEmpty()) {
            actor.method_43496(class_2561.method_43470("§e[AI 陪拍] 当前已没有 AI 玩家可减少。"));
            return;
        }
        broadcast(server, "§e[AI 陪拍] §7已移除 §f" + String.join(" ", removed) + " §7(当前剩余 §e" + botEngine.count() + " §7名 AI)");
        syncAll(server);
    }

    private void giveHostTabletIfMissing(class_3222 host) {
        var inv = host.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            if (inv.method_5438(i).method_7909() == SwBridge.HOST_TABLET) return;
        }
        inv.method_7394(new class_1799(SwBridge.HOST_TABLET, 1));
    }

    public synchronized int autoDetectStreet(class_3222 actor, int radius) {
        MinecraftServer server = actor.method_5682();
        class_3218 world = actor.method_51469();
        List<WarehouseLot> detected = StreetAutoDetector.autoDetectStreet(world, actor.method_24515(), radius, 12);
        if (detected.isEmpty()) {
            actor.method_43496(class_2561.method_43470("§c[仓库拍卖] 周围 " + radius + " 格内未扫描到卷帘门仓库！可用 /sw wand 手动圈选。"));
            return 0;
        }
        lots.clear();
        lots.addAll(detected);
        for (WarehouseLot lot : lots) {
            if (StreetAutoDetector.hasOpenDoorway(world, lot)) {
                LotInteriorGenerator.closeDoorAndClearInterior(world, lot);
            }
            LotInteriorGenerator.updateStreetDisplay(world, lot);
        }
        recomputeArenaCenter();
        selectedLotIndex = lots.get(0).index;
        if (hostUuid == null && actor != null) {
            hostUuid = actor.method_5667();
            hostName = actor.method_5477().getString();
        }
        WarehouseSnapshot.saveLotsAndBackup(world, lots, worldDir(server));
        WarehouseSnapshot.forceRecaptureBackup(world, lots, worldDir(server));
        actor.method_43496(class_2561.method_43470("§a[仓库拍卖] 成功识别、复位关门并备份 §e" + lots.size() + " §a间仓库！"));
        syncAll(server);
        syncHostToOnline(server);
        return lots.size();
    }

    public synchronized void recaptureBackup(class_3222 actor) {
        if (lots.isEmpty()) {
            actor.method_43496(class_2561.method_43470("§c[仓库拍卖] 当前没有已登记仓库，请先运行 /sw autodetect。"));
            return;
        }
        WarehouseSnapshot.forceRecaptureBackup(actor.method_51469(), lots, worldDir(actor.method_5682()));
        actor.method_43496(class_2561.method_43470("§a[仓库拍卖] 已强制重新抓取所有仓库原貌快照！"));
    }

    public synchronized void restoreStreet(class_3222 actor, int lotIdxFilter) {
        MinecraftServer server = actor.method_5682();
        class_3218 world = overworld(server);
        boolean ok = WarehouseSnapshot.restoreFromBackup(world, worldDir(server), lotIdxFilter);
        if (ok) {
            for (WarehouseLot lot : lots) {
                if (lotIdxFilter < 0 || lot.index == lotIdxFilter) {
                    lot.status = WarehouseLot.LotStatus.UNOPENED;
                    lot.buyerUuid = null;
                    lot.buyerName = "";
                    lot.soldPrice = 0;
                    lot.rolledOutcome = "";
                    lot.doorOpenLayer = 0;
                    LotInteriorGenerator.updateStreetDisplay(world, lot);
                }
            }
            phase = MatchPhase.IDLE;
            botEngine.clearAll(world, players);
            resetWorldBorder(world);
            restoreAllPlayerModesAfterMatch(server);
            checkpointRuntimeSnapshot();
            broadcast(server, "§a[仓库拍卖] §f已将仓库街道方块与装饰无损还原为原始备份！");
            syncAll(server);
            syncHostToOnline(server);
        } else {
            actor.method_43496(class_2561.method_43470("§c[仓库拍卖] 找不到 original_backup.nbt 备份文件！"));
        }
    }

    public synchronized boolean handleWandAttackOrUse(class_3222 player, class_2338 pos, boolean isRightClick) {
        if (player.method_6047().method_7909() != SwBridge.LOT_WAND) return false;
        if (!isRightClick) {
            wandPos1.put(player.method_5667(), pos.method_10062());
            player.method_43496(class_2561.method_43470("§b[圈门魔杖] §f已设点1: §e" + pos.method_23854()));
        } else {
            wandPos2.put(player.method_5667(), pos.method_10062());
            player.method_43496(class_2561.method_43470("§b[圈门魔杖] §f已设点2: §e" + pos.method_23854() + " §7(输入 /sw addlot [深度] 添加)"));
        }
        return true;
    }

    public synchronized void addManualLot(class_3222 player, int depth, String personaKeyword) {
        class_2338 p1 = wandPos1.get(player.method_5667());
        class_2338 p2 = wandPos2.get(player.method_5667());
        if (p1 == null || p2 == null) {
            player.method_43496(class_2561.method_43470("§c请先用 /sw wand 左右键点击卷帘门对角两个端点！"));
            return;
        }
        int minX = Math.min(p1.method_10263(), p2.method_10263());
        int minY = Math.min(p1.method_10264(), p2.method_10264());
        int minZ = Math.min(p1.method_10260(), p2.method_10260());
        int maxX = Math.max(p1.method_10263(), p2.method_10263());
        int maxY = Math.max(p1.method_10264(), p2.method_10264());
        int maxZ = Math.max(p1.method_10260(), p2.method_10260());

        class_2350 look = player.method_5735();
        class_2350 intoInterior = look;
        class_2350 aisle = look.method_10153();
        int clampedDepth = Math.max(2, Math.min(16, depth));

        WarehouseLot lot = new WarehouseLot();
        lot.doorMin = new class_2338(minX, minY, minZ);
        lot.doorMax = new class_2338(maxX, maxY, maxZ);
        lot.aisleFacing = aisle;

        if (minZ == maxZ) {
            int z1 = minZ + intoInterior.method_10165();
            int z2 = minZ + intoInterior.method_10165() * clampedDepth;
            lot.interiorMin = new class_2338(minX, minY, Math.min(z1, z2));
            lot.interiorMax = new class_2338(maxX, maxY, Math.max(z1, z2));
        } else {
            int x1 = minX + intoInterior.method_10148();
            int x2 = minX + intoInterior.method_10148() * clampedDepth;
            lot.interiorMin = new class_2338(Math.min(x1, x2), minY, minZ);
            lot.interiorMax = new class_2338(Math.max(x1, x2), maxY, maxZ);
        }
        lot.signPos = new class_2338(
                (minX + maxX) / 2 + aisle.method_10148() * 2,
                minY + 1,
                (minZ + maxZ) / 2 + aisle.method_10165() * 2
        );
        OwnerPersonaRegistry.Persona persona = personaKeyword != null && !personaKeyword.isBlank()
                ? OwnerPersonaRegistry.matchFromLabel(personaKeyword, rng)
                : OwnerPersonaRegistry.pickRandom(Set.of(), rng);
        lot.personaId = persona.id;
        lot.startPrice = persona.defaultStartBid;
        lot.index = lots.size() + 1;
        lot.name = lot.index + "号仓";
        lots.add(lot);
        selectedLotIndex = lot.index;
        recomputeArenaCenter();

        class_3218 world = player.method_51469();
        LotInteriorGenerator.updateStreetDisplay(world, lot);
        WarehouseSnapshot.forceRecaptureBackup(world, lots, worldDir(player.method_5682()));
        player.method_43496(class_2561.method_43470("§a[仓库拍卖] 已手动添加 " + lot.name + " §7(" + persona.displayName + ") §a并更新备份！"));
        syncAll(player.method_5682());
    }

    public synchronized void startRound(class_3222 starter, int customStartMoney) {
        MinecraftServer server = starter.method_5682();
        ensureLoaded(server);
        if (lots.isEmpty()) {
            autoDetectStreet(starter, 60);
            if (lots.isEmpty()) return;
        }
        if (hostUuid == null) {
            setHost(starter, null);
        }
        if (customStartMoney >= 100) {
            this.startingMoney = customStartMoney;
        }

        class_3218 world = overworld(server);
        resetWorldBorder(world);
        activePeekLotIndex = -1;
        peekTicksRemaining = 0;
        winnerName = "";

        Set<String> used = new HashSet<>();
        for (WarehouseLot lot : lots) {
            OwnerPersonaRegistry.Persona p = OwnerPersonaRegistry.pickRandom(used, rng);
            used.add(p.id);
            lot.personaId = p.id;
            lot.startPrice = p.defaultStartBid;
            lot.status = WarehouseLot.LotStatus.UNOPENED;
            lot.buyerUuid = null;
            lot.buyerName = "";
            lot.soldPrice = 0;
            lot.rolledOutcome = "";
            LotInteriorGenerator.closeDoorAndClearInterior(world, lot);
        }

        // Preserve registered bots across reset while resetting human players
        players.clear();
        for (class_3222 sp : server.method_3760().method_14571()) {
            sp.method_6033(20f);
            sp.method_7344().method_7580(20);
            sp.method_7344().method_7581(5f);
            sp.method_6012();
            if (isHost(sp.method_5667())) {
                giveHostTabletIfMissing(sp);
                if ("spectator".equals(sp.field_13974.method_14257().method_8381())) {
                    sp.method_7336(sp.method_5687(2) ? class_1934.method_8385("creative") : class_1934.method_8385("survival"));
                }
                if (!hostCanAlsoPlay) continue;
            }
            if (!isHost(sp.method_5667())) {
                var inv = sp.method_31548();
                inv.method_5448();
                inv.method_7394(LotInteriorGenerator.item("minecraft:cooked_beef", 6));
                sp.method_7336(class_1934.field_9216);
            }
            PlayerState ps = new PlayerState();
            ps.uuid = sp.method_5667();
            ps.name = sp.method_5477().getString();
            ps.balance = startingMoney;
            ps.alive = true;
            players.put(ps.uuid, ps);
        }

        // Auto-populate 3 AI contestants when starting solo so bidding & PvP always work!
        class_2338 center = arenaCenter != null ? arenaCenter : starter.method_24515();
        if (players.isEmpty() && botEngine.count() == 0) {
            botEngine.spawnBots(world, center, 3, startingMoney, players, rng);
            broadcast(server, "§b[单人测试自动陪拍] §f当前无其他真人玩家，已自动派遣 §e3 名 AI 对手 §f上场竞价与PK！(可 /sw bot clear 清除)");
        } else if (botEngine.count() > 0) {
            botEngine.resetForNewRound(world, center, startingMoney, players, rng);
        }

        phase = MatchPhase.HOST_PREVIEW;
        selectedLotIndex = lots.get(0).index;
        currentBid = 0;
        leaderUuid = null;
        leaderName = "";

        broadcast(server, "§6§l========================================");
        broadcast(server, "§e§l[仓库盲盒拍卖会] §f新一局正式开场！主持人: §b" + hostName + " §7(参拍人数: §e" + players.size() + "§7)");
        broadcast(server, "§f每人初始资金 §a$" + startingMoney + "§f，共 §e" + lots.size() + " §f间未知仓库待拍！");
        broadcast(server, "§7按 §e[B] §7随时加价或典当换钱，全员花光后进入圆环大逃杀！");
        broadcast(server, "§6§l========================================");
        broadcastSound(server, "entity.player.levelup", 1.0f);

        syncAll(server);
        syncHostToOnline(server);
    }

    public synchronized void stopRound(MinecraftServer server) {
        class_3218 world = overworld(server);
        phase = MatchPhase.IDLE;
        activePeekLotIndex = -1;
        peekTicksRemaining = 0;
        botEngine.clearAll(world, players);
        resetWorldBorder(world);
        restoreAllPlayerModesAfterMatch(server);
        for (class_3222 sp : server.method_3760().method_14571()) {
            sp.method_6012();
        }
        checkpointRuntimeSnapshot();
        broadcast(server, "§e[仓库拍卖] §7当前对局已手动终止，回到空闲阶段。");
        syncAll(server);
    }

    private void syncHostToOnline(MinecraftServer server) {
        if (hostUuid == null) return;
        for (class_3222 p : server.method_3760().method_14571()) {
            if (p.method_5667().equals(hostUuid)) {
                syncHostDossierTo(p);
                break;
            }
        }
    }

    public synchronized void syncHostDossierTo(class_3222 host) {
        if (host == null) return;
        if (hostUuid == null && host.method_5687(2)) {
            hostUuid = host.method_5667();
            hostName = host.method_5477().getString();
        }
        if (!isHost(host.method_5667()) && !host.method_5687(2)) return;
        JsonObject root = new JsonObject();
        root.addProperty("selectedLotIndex", selectedLotIndex);
        JsonArray arr = new JsonArray();
        for (WarehouseLot lot : lots) {
            OwnerPersonaRegistry.Persona p = OwnerPersonaRegistry.byId(lot.personaId);
            JsonObject o = new JsonObject();
            o.addProperty("index", lot.index);
            o.addProperty("name", lot.name);
            o.addProperty("status", lot.status.name());
            o.addProperty("personaId", p.id);
            o.addProperty("ownerName", p.displayName);
            o.addProperty("subtitle", p.subtitle);
            o.addProperty("accentColor", p.accentColor);
            o.addProperty("startPrice", lot.startPrice);
            JsonArray lines = new JsonArray();
            for (String s : p.storyLines) lines.add(s);
            o.add("storyLines", lines);
            o.addProperty("rumorHint", p.rumorHint);
            o.addProperty("revealedOutcome", lot.status == WarehouseLot.LotStatus.SOLD_OPEN ? lot.rolledOutcome : "");
            arr.add(o);
        }
        root.add("lots", arr);
        SwBridge.sendHostDossier(host, root.toString());
    }

    public synchronized boolean redeemCashStack(class_3222 player, class_1799 stack) {
        int per = SwItems.getCashValue(stack.method_7909());
        if (per <= 0 || stack.method_7960()) return false;
        if (!canParticipantAct(player.method_5667())) {
            player.method_43496(class_2561.method_43470("§7你是主持人，不参与玩家资金结算。(开启 /sw testmode 可自己测试出价与拾宝)"));
            return false;
        }
        PlayerState ps = players.computeIfAbsent(player.method_5667(), k -> {
            PlayerState n = new PlayerState();
            n.uuid = k;
            n.name = player.method_5477().getString();
            n.balance = 0;
            return n;
        });
        int total = per * stack.method_7947();
        ps.balance += total;
        stack.method_7939(0);
        player.method_43496(class_2561.method_43470("§6§l[现金入账] §a+$" + total + " §7(当前余额: §e$" + ps.balance + "§7)"));
        LotInteriorGenerator.playSound(player.method_51469(), player.method_24515(), "entity.experience_orb.pickup", 0.9f, 1.35f);
        if (phase == MatchPhase.SELL_GRACE && ps.balance >= getMinRemainingStartBid() && getMinRemainingStartBid() > 0) {
            phase = MatchPhase.HOST_PREVIEW;
            broadcast(player.method_5682(), "§a[现金回笼] §f" + ps.name + " 兑换支票凑够竞拍资金，继续拍卖！");
        }
        syncAll(player.method_5682());
        return true;
    }

    public synchronized void handlePlayerAction(class_3222 player, String action, int arg) {
        MinecraftServer server = player.method_5682();
        ensureLoaded(server);
        ensureRestoredAfterReload(server);
        boolean isPawnAction = "pawn_slot".equals(action) || "pawn_junk".equals(action)
                || (action != null && action.startsWith("pawn_batch:"));
        if (!canParticipantAct(player.method_5667())
                && !(isPawnAction && (phase == MatchPhase.IDLE || phase == MatchPhase.FINISHED))) {
            player.method_7353(class_2561.method_43470("§e纯主持模式不参与竞拍！输入 §b/sw testmode §e即可开启「主持兼参拍」自测！"), true);
            return;
        }
        PlayerState ps = players.computeIfAbsent(player.method_5667(), k -> {
            PlayerState n = new PlayerState();
            n.uuid = k;
            n.name = player.method_5477().getString();
            n.balance = startingMoney;
            return n;
        });

        if (action != null && action.startsWith("pawn_batch:")) {
            sellBatchSlots(server, player, ps, action.substring("pawn_batch:".length()));
            return;
        }

        switch (action) {
            case "bid_add" -> placeHumanOrBotBid(server, ps, Math.max(10, arg), false, 0);
            case "bid_allin" -> placeHumanOrBotBid(server, ps, 0, true, 0);
            case "pawn_slot" -> sellInventorySlot(server, player, ps, arg);
            case "pawn_junk" -> sellJunkItems(server, player, ps);
            case "open_pawn_ui" -> syncOne(player);
        }
    }

    private void placeHumanOrBotBid(MinecraftServer server, PlayerState ps, int addAmount, boolean allIn, int exactBotOffer) {
        if (phase != MatchPhase.BIDDING) return;
        WarehouseLot lot = findLot(selectedLotIndex);
        if (lot == null || lot.status != WarehouseLot.LotStatus.BIDDING) return;

        int nextBid;
        if (exactBotOffer > 0) {
            nextBid = exactBotOffer;
        } else if (allIn) {
            nextBid = ps.balance;
        } else {
            nextBid = (leaderUuid == null) ? lot.startPrice : (currentBid + addAmount);
        }

        int minReq = (leaderUuid == null) ? lot.startPrice : (currentBid + 10);
        if (nextBid < minReq || nextBid > ps.balance) return;
        if (ps.uuid.equals(leaderUuid) && !allIn) return;

        currentBid = nextBid;
        leaderUuid = ps.uuid;
        leaderName = ps.name;
        if (bidTicksRemaining < 100) {
            bidTicksRemaining = 100;
        }

        broadcast(server, "§6[竞拍出价] §f" + ps.name + (allIn ? " §c§l全压! " : " 出价 ") + "§e$" + currentBid + " §7(" + lot.name + " · 倒计时 " + (bidTicksRemaining / 20) + "s)");
        broadcastSound(server, "block.note_block.pling", 1.4f);
        syncAll(server);
    }

    private void sellInventorySlot(MinecraftServer server, class_3222 player, PlayerState ps, int slotIdx) {
        if (!canSellRightNow()) {
            player.method_43496(class_2561.method_43470("§c[当铺锁定] PK阶段已开始，禁止再典当变卖物品！"));
            return;
        }
        var inv = player.method_31548();
        if (slotIdx < 0 || slotIdx >= inv.method_5439()) return;
        class_1799 stack = inv.method_5438(slotIdx);
        int earn = ItemValuationRegistry.getStackPawnValue(stack);
        if (earn <= 0) return;

        String itemName = stack.method_7964().getString();
        int count = stack.method_7947();
        inv.method_5447(slotIdx, class_1799.field_8037);
        ps.balance += earn;
        player.method_43496(class_2561.method_43470("§e[典当成交] §f卖出 " + itemName + " x" + count + " §a+$" + earn + " §7(余额: §6$" + ps.balance + "§7)"));
        LotInteriorGenerator.playSound(player.method_51469(), player.method_24515(), "entity.villager.yes", 0.9f, 1.15f);

        if (phase == MatchPhase.SELL_GRACE && ps.balance >= getMinRemainingStartBid() && getMinRemainingStartBid() > 0) {
            phase = MatchPhase.HOST_PREVIEW;
            broadcast(server, "§a[变卖翻盘] §f" + ps.name + " 卖出闲置装备凑够起拍款！继续拍卖！");
        }
        syncAll(server);
    }

    private void sellBatchSlots(MinecraftServer server, class_3222 player, PlayerState ps, String csv) {
        if (!canSellRightNow()) {
            player.method_43496(class_2561.method_43470("§c[当铺锁定] PK阶段已开始，禁止再典当变卖物品！"));
            return;
        }
        if (csv == null || csv.isBlank()) return;
        var inv = player.method_31548();
        Set<Integer> uniqueSlots = new LinkedHashSet<>();
        for (String tok : csv.split(",")) {
            try {
                int s = Integer.parseInt(tok.trim());
                if (s >= 0 && s < inv.method_5439()) uniqueSlots.add(s);
            } catch (NumberFormatException ignored) {}
        }

        int totalEarned = 0;
        int slotsSold = 0;
        int itemsSold = 0;
        for (int s : uniqueSlots) {
            class_1799 stack = inv.method_5438(s);
            int earn = ItemValuationRegistry.getStackPawnValue(stack);
            if (stack.method_7960() || earn <= 0) continue;
            itemsSold += stack.method_7947();
            slotsSold++;
            totalEarned += earn;
            inv.method_5447(s, class_1799.field_8037);
        }

        if (totalEarned <= 0 || slotsSold == 0) {
            player.method_43496(class_2561.method_43470("§7[背包当铺] 所选标记物品当前均不可售卖或已移走。"));
            return;
        }

        ps.balance += totalEarned;
        player.method_43496(class_2561.method_43470(
                "§e[背包一键售卖] §f卖出 §b" + slotsSold + " 格 / " + itemsSold + " 件物品 §a+$" + totalEarned + " §7(余额: §6$" + ps.balance + "§7)"));
        LotInteriorGenerator.playSound(player.method_51469(), player.method_24515(), "entity.villager.yes", 1.0f, 1.15f);

        if (phase == MatchPhase.SELL_GRACE && ps.balance >= getMinRemainingStartBid() && getMinRemainingStartBid() > 0) {
            phase = MatchPhase.HOST_PREVIEW;
            broadcast(server, "§a[变卖翻盘] §f" + ps.name + " 卖出闲置装备凑够起拍款！继续拍卖！");
        }
        syncAll(server);
    }

    private void sellJunkItems(MinecraftServer server, class_3222 player, PlayerState ps) {
        if (!canSellRightNow()) {
            player.method_43496(class_2561.method_43470("§c[当铺锁定] PK阶段已开始，禁止再典当变卖物品！"));
            return;
        }
        var inv = player.method_31548();
        int totalEarned = 0;
        int itemsSold = 0;
        for (int i = 0; i < inv.method_5439(); i++) {
            class_1799 st = inv.method_5438(i);
            if (st.method_7960()) continue;
            int singleVal = ItemValuationRegistry.getSinglePawnValue(st);
            if (singleVal > 0 && singleVal <= 35 && !st.method_7942()) {
                totalEarned += singleVal * st.method_7947();
                itemsSold += st.method_7947();
                inv.method_5447(i, class_1799.field_8037);
            }
        }
        if (totalEarned <= 0) {
            player.method_7353(class_2561.method_43470("§7背包里没有低价杂物 (<= $35) 可清空。"), true);
            return;
        }
        ps.balance += totalEarned;
        player.method_43496(class_2561.method_43470("§e[一键清仓] §f卖出了 " + itemsSold + " 件杂物 §a+$" + totalEarned + " §7(余额: §6$" + ps.balance + "§7)"));
        LotInteriorGenerator.playSound(player.method_51469(), player.method_24515(), "entity.experience_orb.pickup", 0.9f, 1.2f);
        syncAll(server);
    }

    public synchronized void handleHostAction(class_3222 actor, String action, int lotIndex, int arg) {
        MinecraftServer server = actor.method_5682();
        ensureLoaded(server);
        if (!isHost(actor.method_5667()) && !actor.method_5687(2)) {
            actor.method_43496(class_2561.method_43470("§c只有主持人或管理员可以操作主持控制台！"));
            return;
        }
        class_3218 world = overworld(server);
        WarehouseLot targetLot = findLot(lotIndex > 0 ? lotIndex : selectedLotIndex);

        switch (action) {
            case "select_lot" -> {
                if (targetLot != null && phase != MatchPhase.BIDDING) {
                    selectedLotIndex = targetLot.index;
                    syncAll(server);
                    syncHostDossierTo(actor);
                }
            }
            case "tp_lot" -> {
                if (targetLot != null) {
                    class_2338 stand = targetLot.getFrontStandPos();
                    actor.method_14251(world, stand.method_10263() + 0.5, stand.method_10264(), stand.method_10260() + 0.5, actor.method_36454(), actor.method_36455());
                    actor.method_7353(class_2561.method_43470("§a已传送至 " + targetLot.name + " 门前"), true);
                }
            }
            case "set_price" -> {
                if (targetLot != null && targetLot.status == WarehouseLot.LotStatus.UNOPENED) {
                    targetLot.startPrice = Math.max(50, targetLot.startPrice + arg);
                    LotInteriorGenerator.updateStreetDisplay(world, targetLot);
                    syncAll(server);
                    syncHostDossierTo(actor);
                }
            }
            case "cycle_persona" -> {
                if (targetLot != null && targetLot.status == WarehouseLot.LotStatus.UNOPENED) {
                    List<OwnerPersonaRegistry.Persona> allP = OwnerPersonaRegistry.all();
                    int curIdx = 0;
                    for (int i = 0; i < allP.size(); i++) {
                        if (allP.get(i).id.equals(targetLot.personaId)) { curIdx = i; break; }
                    }
                    OwnerPersonaRegistry.Persona next = allP.get((curIdx + 1) % allP.size());
                    targetLot.personaId = next.id;
                    targetLot.startPrice = next.defaultStartBid;
                    LotInteriorGenerator.updateStreetDisplay(world, targetLot);
                    syncAll(server);
                    syncHostDossierTo(actor);
                }
            }
            case "peek_5s" -> {
                if (targetLot != null && (targetLot.status == WarehouseLot.LotStatus.UNOPENED || targetLot.status == WarehouseLot.LotStatus.BIDDING)) {
                    if (activePeekLotIndex > 0 && activePeekLotIndex != targetLot.index) {
                        WarehouseLot prev = findLot(activePeekLotIndex);
                        if (prev != null) LotInteriorGenerator.setPeekCrack(world, prev, false);
                    }
                    activePeekLotIndex = targetLot.index;
                    peekTicksRemaining = 100;
                    LotInteriorGenerator.setPeekCrack(world, targetLot, true);
                    double cx = (targetLot.doorMin.method_10263() + targetLot.doorMax.method_10263()) * 0.5 + 0.5;
                    double cz = (targetLot.doorMin.method_10260() + targetLot.doorMax.method_10260()) * 0.5 + 0.5;
                    world.method_14199(class_2398.field_11237, cx, targetLot.doorMin.method_10264() + 0.4, cz, 20, 2.0, 0.2, 0.3, 0.02);
                    broadcast(server, "§e[掀门缝5秒] §f主持人掀起了 §6" + targetLot.name + " §f底部卷帘门！");
                    syncAll(server);
                }
            }
            case "start_bid" -> {
                if (phase == MatchPhase.BIDDING) {
                    actor.method_7353(class_2561.method_43470("§e[提示] 当前正在竞拍中，请先「落槌」或「流拍」当前仓库再拍下一间！"), true);
                    return;
                }
                if (phase == MatchPhase.IDLE) startRound(actor, startingMoney);
                if (targetLot == null || targetLot.status != WarehouseLot.LotStatus.UNOPENED) {
                    targetLot = firstUnopenedLot();
                }
                if (targetLot == null) {
                    checkBrokeOrFinishedTransition(server);
                    return;
                }
                selectedLotIndex = targetLot.index;
                targetLot.status = WarehouseLot.LotStatus.BIDDING;
                phase = MatchPhase.BIDDING;
                currentBid = targetLot.startPrice;
                leaderUuid = null;
                leaderName = "";
                bidTicksRemaining = 200;
                LotInteriorGenerator.updateStreetDisplay(world, targetLot);

                OwnerPersonaRegistry.Persona persona = OwnerPersonaRegistry.byId(targetLot.personaId);
                broadcast(server, "§6§l[正式开拍!] §f" + targetLot.name + " §7(前主人: §e" + persona.displayName + "§7) §a起拍价: $" + targetLot.startPrice);
                broadcastSound(server, "block.bell.use", 1.1f);
                syncAll(server);
                syncHostToOnline(server);
            }
            case "force_hammer" -> { if (phase == MatchPhase.BIDDING) resolveBiddingHammer(server); }
            case "pass_lot" -> {
                if (targetLot != null && (targetLot.status == WarehouseLot.LotStatus.UNOPENED || targetLot.status == WarehouseLot.LotStatus.BIDDING)) {
                    leaderUuid = null;
                    selectedLotIndex = targetLot.index;
                    passLot(server, targetLot);
                }
            }
            case "force_pvp" -> enterPvpPrep(server, "主持人宣布提前进入全员大乱斗决战！");
            case "reset_round" -> startRound(actor, startingMoney);
            case "restore_street" -> restoreStreet(actor, -1);
            case "autodetect" -> autoDetectStreet(actor, 60);
            case "add_bots" -> addAiBots(actor, arg > 0 ? arg : 3);
            case "remove_bots" -> removeAiBots(actor, arg > 0 ? arg : 1);
            case "clear_bots" -> clearAiBots(actor);
            case "toggle_testmode" -> toggleTestMode(actor);
            case "sync_dossiers" -> syncHostDossierTo(actor);
        }
    }

    public synchronized void tick(MinecraftServer server) {
        serverTicks++;
        if (phase == MatchPhase.IDLE && !initializedFromDisk && !server.method_3760().method_14571().isEmpty()) {
            ensureLoaded(server);
        }
        ensureRestoredAfterReload(server);
        class_3218 world = overworld(server);
        if (world == null) return;

        // 1. Auto-redeem cash checks picked up by human players
        if (phase != MatchPhase.IDLE) {
            for (class_3222 sp : server.method_3760().method_14571()) {
                if (canParticipantAct(sp.method_5667())) {
                    var inv = sp.method_31548();
                    for (int i = 0; i < inv.method_5439(); i++) {
                        class_1799 st = inv.method_5438(i);
                        if (!st.method_7960() && SwItems.getCashValue(st.method_7909()) > 0) {
                            redeemCashStack(sp, st);
                        }
                    }
                }
            }
        }

        // 2. Peek crack 5s timer
        if (activePeekLotIndex > 0) {
            peekTicksRemaining--;
            if (peekTicksRemaining <= 0) {
                WarehouseLot peekLot = findLot(activePeekLotIndex);
                if (peekLot != null && (peekLot.status == WarehouseLot.LotStatus.UNOPENED || peekLot.status == WarehouseLot.LotStatus.BIDDING)) {
                    LotInteriorGenerator.setPeekCrack(world, peekLot, false);
                    broadcast(server, "§7[门缝关闭] " + peekLot.name + " 的门缝展示已结束。");
                }
                activePeekLotIndex = -1;
            }
        }

        // 3. Roller-shutter opening animation
        if (serverTicks % 6 == 0) {
            for (WarehouseLot lot : lots) {
                if (lot.status == WarehouseLot.LotStatus.OPENING) {
                    if (lot.doorOpenLayer < lot.getDoorHeight()) {
                        LotInteriorGenerator.animateDoorStep(world, lot);
                    } else {
                        lot.status = WarehouseLot.LotStatus.SOLD_OPEN;
                        LotInteriorGenerator.updateStreetDisplay(world, lot);
                        broadcastOutcomeReveal(server, lot);

                        if (botEngine.isBot(lot.buyerUuid)) {
                            botEngine.startBotLooting(lot.buyerUuid, lot.index);
                        }

                        syncAll(server);
                        syncHostToOnline(server);
                    }
                }
            }
        }

        // 4. AI Warehouse Looting + Phase timers + AI Bidding/PK Brains
        if (phase != MatchPhase.IDLE && phase != MatchPhase.PVP_FIGHT && phase != MatchPhase.FINISHED) {
            botEngine.tickBotLooting(world, lots, players, rng, msg -> broadcast(server, msg));
        }

        switch (phase) {
            case BIDDING -> {
                WarehouseLot active = findLot(selectedLotIndex);
                botEngine.tickAuctionAndPawning(world, active, currentBid, leaderUuid, bidTicksRemaining, players, rng,
                        (bot, ps, offer) -> placeHumanOrBotBid(server, ps, 0, false, offer));
                if (bidTicksRemaining > 0) {
                    bidTicksRemaining--;
                    if (bidTicksRemaining == 60 || bidTicksRemaining == 40 || bidTicksRemaining == 20) {
                        broadcastSound(server, "block.note_block.hat", 1.2f);
                    }
                    if (bidTicksRemaining <= 0) {
                        resolveBiddingHammer(server);
                    }
                }
            }
            case LOOT_GRACE -> {
                if (lootGraceTicksRemaining > 0) {
                    lootGraceTicksRemaining--;
                    if (lootGraceTicksRemaining <= 0) {
                        phase = MatchPhase.HOST_PREVIEW;
                        advanceSelectedToNextUnopened();
                        checkBrokeOrFinishedTransition(server);
                        syncAll(server);
                    }
                }
            }
            case SELL_GRACE -> {
                if (sellGraceTicksRemaining > 0) {
                    sellGraceTicksRemaining--;
                    if (sellGraceTicksRemaining <= 0) {
                        enterPvpPrep(server, "全员资金不足且无人变卖翻盘，转入终极大乱斗！");
                    }
                }
            }
            case PVP_PREP -> {
                if (pvpPrepTicksRemaining > 0) {
                    pvpPrepTicksRemaining--;
                    if (pvpPrepTicksRemaining % 20 == 0 && pvpPrepTicksRemaining > 0) {
                        int s = pvpPrepTicksRemaining / 20;
                        if (s <= 5) {
                            broadcast(server, "§c§l[PK倒计时] §f还有 §e" + s + " 秒 §f解除保护！");
                            broadcastSound(server, "block.note_block.bass", 1.0f);
                        }
                    }
                    if (pvpPrepTicksRemaining <= 0) {
                        startPvpFight(server);
                    }
                }
            }
            case PVP_FIGHT -> {
                pvpElapsedTicks++;
                botEngine.tickPvpCombat(server, world, players, hostUuid, hostCanAlsoPlay);
                if (pvpElapsedTicks % 500 == 0) {
                    for (class_3222 sp : server.method_3760().method_14571()) {
                        PlayerState ps = players.get(sp.method_5667());
                        if (ps != null && ps.alive) {
                            sp.method_6092(new class_1293(class_1294.field_5912, 40, 0, false, false));
                        }
                    }
                    broadcast(server, "§e[反蹲点雷达] §f所有存活选手已短暂高亮 2 秒！");
                }
                checkPvpWinner(server);
            }
            default -> {}
        }

        // 5. Sync HUD every 0.5s & keep hot-reload runtime snapshot warm every 1s
        syncCounter++;
        if (syncCounter >= 10) {
            syncCounter = 0;
            syncAll(server);
        }
        if (serverTicks % 20 == 0) {
            checkpointRuntimeSnapshot();
        }
    }

    public synchronized void checkpointRuntimeSnapshot() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("phase", phase.name());
            if (hostUuid != null) root.addProperty("hostUuid", hostUuid.toString());
            root.addProperty("hostName", hostName != null ? hostName : "");
            root.addProperty("hostCanPlay", hostCanAlsoPlay);
            root.addProperty("startingMoney", startingMoney);
            root.addProperty("selectedLotIndex", selectedLotIndex);
            root.addProperty("currentBid", currentBid);
            if (leaderUuid != null) root.addProperty("leaderUuid", leaderUuid.toString());
            root.addProperty("leaderName", leaderName != null ? leaderName : "");
            root.addProperty("bidTicks", bidTicksRemaining);
            root.addProperty("lootTicks", lootGraceTicksRemaining);
            root.addProperty("sellTicks", sellGraceTicksRemaining);
            root.addProperty("pvpPrepTicks", pvpPrepTicksRemaining);
            root.addProperty("pvpElapsedTicks", pvpElapsedTicks);
            root.addProperty("winnerName", winnerName != null ? winnerName : "");
            root.addProperty("peekLot", activePeekLotIndex);
            root.addProperty("peekTicks", peekTicksRemaining);
            root.addProperty("serverTicks", serverTicks);

            JsonArray lotArr = new JsonArray();
            for (WarehouseLot l : lots) {
                JsonObject lo = new JsonObject();
                lo.addProperty("index", l.index);
                lo.addProperty("personaId", l.personaId);
                lo.addProperty("startPrice", l.startPrice);
                lo.addProperty("status", l.status.name());
                if (l.buyerUuid != null) lo.addProperty("buyerUuid", l.buyerUuid.toString());
                lo.addProperty("buyerName", l.buyerName != null ? l.buyerName : "");
                lo.addProperty("soldPrice", l.soldPrice);
                lo.addProperty("soldTick", l.soldTick);
                lo.addProperty("rolledOutcome", l.rolledOutcome != null ? l.rolledOutcome : "");
                lo.addProperty("doorOpenLayer", l.doorOpenLayer);
                lo.addProperty("hiddenTrapTriggered", l.hiddenTrapTriggered);
                lotArr.add(lo);
            }
            root.add("lots", lotArr);

            JsonArray pArr = new JsonArray();
            for (PlayerState ps : players.values()) {
                JsonObject po = new JsonObject();
                po.addProperty("uuid", ps.uuid.toString());
                po.addProperty("name", ps.name != null ? ps.name : "");
                po.addProperty("balance", ps.balance);
                po.addProperty("alive", ps.alive);
                po.addProperty("kills", ps.kills);
                po.addProperty("lotsWon", ps.lotsWon);
                pArr.add(po);
            }
            root.add("players", pArr);
            root.add("bots", botEngine.exportSnapshotJson());

            System.setProperty(HOT_SNAPSHOT_PROP, root.toString());
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
    }

    private void ensureRestoredAfterReload(MinecraftServer server) {
        if (runtimeRestoreAttempted || server == null) return;
        runtimeRestoreAttempted = true;
        class_3218 world = overworld(server);
        if (world != null && phase != MatchPhase.PVP_FIGHT) {
            resetWorldBorder(world);
        }
        String raw = System.getProperty(HOT_SNAPSHOT_PROP);
        if (raw == null || raw.isBlank()) {
            // First load or pre-patch reload: still adopt any living orphan SwBotEntities so they never freeze!
            botEngine.rebindOrAdoptAfterReload(world, arenaCenter, players, startingMoney, false);
            if (world != null && arenaCenter != null && lots.size() > 0 && lots.size() < 8
                    && !Boolean.getBoolean("storagewars.repaired_8_lots_v1")) {
                System.setProperty("storagewars.repaired_8_lots_v1", "true");
                repairAndResetAllLots(server, world);
                syncAll(server);
                syncHostToOnline(server);
            }
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            if (root.has("phase")) phase = MatchPhase.valueOf(root.get("phase").getAsString());
            if (root.has("hostUuid")) hostUuid = UUID.fromString(root.get("hostUuid").getAsString());
            if (root.has("hostName")) hostName = root.get("hostName").getAsString();
            if (root.has("hostCanPlay")) hostCanAlsoPlay = root.get("hostCanPlay").getAsBoolean();
            if (root.has("startingMoney")) startingMoney = root.get("startingMoney").getAsInt();
            if (root.has("selectedLotIndex")) selectedLotIndex = root.get("selectedLotIndex").getAsInt();
            if (root.has("currentBid")) currentBid = root.get("currentBid").getAsInt();
            if (root.has("leaderUuid")) leaderUuid = UUID.fromString(root.get("leaderUuid").getAsString());
            if (root.has("leaderName")) leaderName = root.get("leaderName").getAsString();
            if (root.has("bidTicks")) bidTicksRemaining = root.get("bidTicks").getAsInt();
            if (root.has("lootTicks")) lootGraceTicksRemaining = root.get("lootTicks").getAsInt();
            if (root.has("sellTicks")) sellGraceTicksRemaining = root.get("sellTicks").getAsInt();
            if (root.has("pvpPrepTicks")) pvpPrepTicksRemaining = root.get("pvpPrepTicks").getAsInt();
            if (root.has("pvpElapsedTicks")) pvpElapsedTicks = root.get("pvpElapsedTicks").getAsInt();
            if (root.has("winnerName")) winnerName = root.get("winnerName").getAsString();
            if (root.has("peekLot")) activePeekLotIndex = root.get("peekLot").getAsInt();
            if (root.has("peekTicks")) peekTicksRemaining = root.get("peekTicks").getAsInt();
            if (root.has("serverTicks")) serverTicks = root.get("serverTicks").getAsLong();

            if (root.has("lots") && root.get("lots").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("lots")) {
                    JsonObject lo = el.getAsJsonObject();
                    WarehouseLot lot = findLot(lo.get("index").getAsInt());
                    if (lot == null) continue;
                    if (lo.has("personaId")) lot.personaId = lo.get("personaId").getAsString();
                    if (lo.has("startPrice")) lot.startPrice = lo.get("startPrice").getAsInt();
                    if (lo.has("status")) lot.status = WarehouseLot.LotStatus.valueOf(lo.get("status").getAsString());
                    lot.buyerUuid = lo.has("buyerUuid") ? UUID.fromString(lo.get("buyerUuid").getAsString()) : null;
                    lot.buyerName = lo.has("buyerName") ? lo.get("buyerName").getAsString() : "";
                    if (lo.has("soldPrice")) lot.soldPrice = lo.get("soldPrice").getAsInt();
                    if (lo.has("soldTick")) lot.soldTick = lo.get("soldTick").getAsLong();
                    if (lo.has("rolledOutcome")) lot.rolledOutcome = lo.get("rolledOutcome").getAsString();
                    if (lo.has("doorOpenLayer")) lot.doorOpenLayer = lo.get("doorOpenLayer").getAsInt();
                    if (lo.has("hiddenTrapTriggered")) lot.hiddenTrapTriggered = lo.get("hiddenTrapTriggered").getAsBoolean();
                }
            }

            if (root.has("players") && root.get("players").isJsonArray()) {
                players.clear();
                for (JsonElement el : root.getAsJsonArray("players")) {
                    JsonObject po = el.getAsJsonObject();
                    PlayerState ps = new PlayerState();
                    ps.uuid = UUID.fromString(po.get("uuid").getAsString());
                    ps.name = po.get("name").getAsString();
                    ps.balance = po.get("balance").getAsInt();
                    ps.alive = po.get("alive").getAsBoolean();
                    ps.kills = po.get("kills").getAsInt();
                    ps.lotsWon = po.get("lotsWon").getAsInt();
                    players.put(ps.uuid, ps);
                }
            }

            if (root.has("bots") && root.get("bots").isJsonArray()) {
                botEngine.restoreSnapshotJson(root.getAsJsonArray("bots"));
            }
            boolean botsShouldBeAlive = phase != MatchPhase.IDLE && phase != MatchPhase.FINISHED;
            botEngine.rebindOrAdoptAfterReload(world, arenaCenter, players, startingMoney, botsShouldBeAlive);
            if (world != null && arenaCenter != null && lots.size() > 0 && lots.size() < 8
                    && !Boolean.getBoolean("storagewars.repaired_8_lots_v1")) {
                System.setProperty("storagewars.repaired_8_lots_v1", "true");
                repairAndResetAllLots(server, world);
            }
            syncAll(server);
            syncHostToOnline(server);
            System.out.println("[StorageWars] Hot-reload seamlessly restored runtime state (phase=" + phase + ", bots=" + botEngine.count() + ")");
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
    }

    private void repairAndResetAllLots(MinecraftServer server, class_3218 world) {
        List<WarehouseLot> rescanned = StreetAutoDetector.autoDetectStreet(world, arenaCenter, 75, 12);
        if (rescanned.size() <= lots.size()) return;
        lots.clear();
        lots.addAll(rescanned);
        Set<String> used = new HashSet<>();
        for (WarehouseLot lot : lots) {
            OwnerPersonaRegistry.Persona p = OwnerPersonaRegistry.pickRandom(used, rng);
            used.add(p.id);
            lot.personaId = p.id;
            lot.startPrice = p.defaultStartBid;
            lot.status = WarehouseLot.LotStatus.UNOPENED;
            lot.buyerUuid = null;
            lot.buyerName = "";
            lot.soldPrice = 0;
            lot.rolledOutcome = "";
            LotInteriorGenerator.closeDoorAndClearInterior(world, lot);
            LotInteriorGenerator.updateStreetDisplay(world, lot);
        }
        recomputeArenaCenter();
        selectedLotIndex = lots.get(0).index;
        WarehouseSnapshot.saveLotsAndBackup(world, lots, worldDir(server));
        WarehouseSnapshot.forceRecaptureBackup(world, lots, worldDir(server));
        if (phase != MatchPhase.IDLE && phase != MatchPhase.FINISHED) {
            phase = MatchPhase.HOST_PREVIEW;
            currentBid = 0;
            leaderUuid = null;
            leaderName = "";
            bidTicksRemaining = 0;
            lootGraceTicksRemaining = 0;
            sellGraceTicksRemaining = 0;
        }
        checkpointRuntimeSnapshot();
        broadcast(server, "§a[仓库自动修复] §f已补全识别、清仓关门并重置全部 §e" + lots.size() + " §f间仓库！");
    }

    private void resolveBiddingHammer(MinecraftServer server) {
        WarehouseLot lot = findLot(selectedLotIndex);
        if (lot == null) {
            phase = MatchPhase.HOST_PREVIEW;
            syncAll(server);
            return;
        }
        class_3218 world = overworld(server);
        if (activePeekLotIndex == lot.index) {
            activePeekLotIndex = -1;
            peekTicksRemaining = 0;
        }

        if (leaderUuid == null) {
            passLot(server, lot);
            return;
        }

        PlayerState buyerPs = players.get(leaderUuid);
        class_3222 buyerSp = server.method_3760().method_14571().stream()
                .filter(p -> p.method_5667().equals(leaderUuid)).findFirst().orElse(null);

        if (buyerPs == null || buyerPs.balance < currentBid) {
            passLot(server, lot);
            return;
        }

        buyerPs.balance -= currentBid;
        buyerPs.lotsWon++;
        lot.buyerUuid = buyerPs.uuid;
        lot.buyerName = buyerPs.name;
        lot.soldPrice = currentBid;
        lot.soldTick = serverTicks;
        lot.status = WarehouseLot.LotStatus.OPENING;
        lot.doorOpenLayer = 0;

        LotInteriorGenerator.rollAndPopulate(world, lot, buyerSp, rng);
        LotInteriorGenerator.updateStreetDisplay(world, lot);

        broadcast(server, "§a§l[落槌成交!] §f" + buyerPs.name + " 以 §6$" + currentBid + " §f拍下 §e" + lot.name + "§f！");
        broadcastSound(server, "block.anvil.use", 1.15f);

        phase = MatchPhase.LOOT_GRACE;
        lootGraceTicksRemaining = 240;
        syncAll(server);
    }

    private void passLot(MinecraftServer server, WarehouseLot lot) {
        lot.status = WarehouseLot.LotStatus.PASSED;
        lot.buyerUuid = null;
        lot.buyerName = "";
        lot.soldPrice = 0;
        LotInteriorGenerator.updateStreetDisplay(overworld(server), lot);
        broadcast(server, "§7[流拍] " + lot.name + " 无人出价，跳过本仓。");
        broadcastSound(server, "entity.villager.no", 0.9f);
        phase = MatchPhase.HOST_PREVIEW;
        advanceSelectedToNextUnopened();
        checkBrokeOrFinishedTransition(server);
        syncAll(server);
        syncHostToOnline(server);
    }

    private void broadcastOutcomeReveal(MinecraftServer server, WarehouseLot lot) {
        String label = switch (lot.rolledOutcome) {
            case "JACKPOT_CASH" -> "§6§l【暴富回本仓】§e满仓支票与金条财宝！";
            case "COMBAT_GEAR" -> "§a§l【纯军备发育仓】§f没有钱但塞满神兵利甲！";
            case "BROKE_JUNK" -> "§7§l【血亏穷鬼仓】§7空荡荡只有几件破烂……";
            default -> "§d§l【突发奇遇仓】§f仓内传出不寻常的动静！";
        };
        broadcast(server, "§e[" + lot.name + " 揭晓] " + label + " §7(15秒内仅买家 §f" + lot.buyerName + " §7可优先拾取)");
    }

    private void advanceSelectedToNextUnopened() {
        WarehouseLot next = firstUnopenedLot();
        if (next != null) selectedLotIndex = next.index;
    }

    private void checkBrokeOrFinishedTransition(MinecraftServer server) {
        if (phase != MatchPhase.HOST_PREVIEW && phase != MatchPhase.LOOT_GRACE) return;
        int remaining = countRemainingLots();
        if (remaining <= 0) {
            enterPvpPrep(server, "全部仓库拍卖完成！全员进入最终大乱斗！");
            return;
        }
        int minBid = getMinRemainingStartBid();
        boolean anyoneCanAfford = false;
        boolean anyoneHasSellableGear = false;
        for (PlayerState ps : players.values()) {
            if (!ps.alive) continue;
            if (ps.balance >= minBid) {
                anyoneCanAfford = true;
                break;
            }
            class_3222 sp = server.method_3760().method_14571().stream().filter(p -> p.method_5667().equals(ps.uuid)).findFirst().orElse(null);
            if (sp != null && ItemValuationRegistry.getTotalInventoryPawnValue(sp) > 0) {
                anyoneHasSellableGear = true;
            }
        }
        if (!anyoneCanAfford) {
            if (anyoneHasSellableGear) {
                phase = MatchPhase.SELL_GRACE;
                sellGraceTicksRemaining = 240;
                broadcast(server, "§e§l[全员余额不足!] §f最后 §c12 秒 §f按 §e[B] §f卖出多余装备回血，否则开启大乱斗！");
            } else {
                enterPvpPrep(server, "全员弹尽粮绝！自动进入终极PK大乱斗！");
            }
        }
    }

    private void enterPvpPrep(MinecraftServer server, String reason) {
        if (phase == MatchPhase.PVP_PREP || phase == MatchPhase.PVP_FIGHT || phase == MatchPhase.FINISHED) return;
        class_3218 world = overworld(server);
        phase = MatchPhase.PVP_PREP;
        pvpPrepTicksRemaining = 200;
        activePeekLotIndex = -1;

        for (WarehouseLot lot : lots) {
            if (lot.status == WarehouseLot.LotStatus.UNOPENED || lot.status == WarehouseLot.LotStatus.BIDDING) {
                lot.status = WarehouseLot.LotStatus.PASSED;
                LotInteriorGenerator.closeDoorAndClearInterior(world, lot);
            }
        }

        for (class_3222 sp : server.method_3760().method_14571()) {
            if (isHost(sp.method_5667()) && !hostCanAlsoPlay) {
                sp.method_7336(class_1934.field_9219);
                continue;
            }
            PlayerState ps = players.get(sp.method_5667());
            if (ps != null && ps.alive) {
                sp.method_7336(class_1934.field_9215);
                sp.method_6033(20f);
                sp.method_7344().method_7580(20);
                sp.method_7344().method_7581(5f);
            } else {
                sp.method_7336(class_1934.field_9219);
            }
        }

        broadcast(server, "§c§l========================================");
        broadcast(server, "§c§l[终极PK阶段开启!] §f" + reason);
        broadcast(server, "§e当铺已锁定！§f你有 §a10 秒 §f整备迎战，随后开始缩圈！");
        broadcast(server, "§c§l========================================");
        broadcastSound(server, "entity.wither.spawn", 0.9f);
        syncAll(server);
    }

    private void startPvpFight(MinecraftServer server) {
        phase = MatchPhase.PVP_FIGHT;
        pvpElapsedTicks = 0;
        class_3218 world = overworld(server);
        class_2338 center = arenaCenter != null ? arenaCenter : new class_2338(320, -60, -335);

        botEngine.enterPvpMode(world, center, players, rng);

        class_2784 border = world.method_8621();
        border.method_11973(29_999_984); // ensure vanilla maxRadius is never clamped
        border.method_11978(center.method_10263() + 0.5, center.method_10260() + 0.5);
        border.method_11969(140.0);
        border.method_11957(140.0, 26.0, 90_000L);
        border.method_11967(8); // warningBlocks = 8
        broadcastWorldBorderInit(world, border);

        broadcast(server, "§4§l[自由交火!] §c§lPK正式开始！AI与真人混战缩圈，活到最后就是赢家！");
        broadcastSound(server, "entity.ender_dragon.growl", 1.0f);
        syncAll(server);
    }

    private void resetWorldBorder(class_3218 world) {
        if (world == null) return;
        class_2784 border = world.method_8621();
        border.method_11973(29_999_984); // restore vanilla maxRadius BEFORE widening size!
        border.method_11978(0.0, 0.0);
        border.method_11969(59_999_968.0);
        border.method_11967(5);
        border.method_11975(15);
        border.method_11955(0.2);
        border.method_11981(5.0);
        broadcastWorldBorderInit(world, border);
    }

    private void broadcastWorldBorderInit(class_3218 world, class_2784 border) {
        MinecraftServer srv = world != null ? world.method_8503() : null;
        if (srv == null || srv.method_3760() == null) return;
        class_5889 pkt = new class_5889(border);
        for (class_3222 sp : srv.method_3760().method_14571()) {
            if (sp != null && sp.field_13987 != null) {
                sp.field_13987.method_14364(pkt);
            }
        }
    }

    public synchronized boolean shouldAllowDamage(class_1309 entity, class_1282 source) {
        if (entity instanceof class_3222 victim) {
            String srcId = source.method_5525();
            if (("outOfWorld".equals(srcId) || "genericKill".equals(srcId))
                    && serverTicks - lastDamageDebugTick >= 40) {
                lastDamageDebugTick = serverTicks;
                StackTraceElement[] st = Thread.currentThread().getStackTrace();
                StringBuilder sb = new StringBuilder();
                for (int i = 2; i < Math.min(st.length, 10); i++) {
                    sb.append(st[i].getClassName()).append(".").append(st[i].getMethodName())
                            .append(":").append(st[i].getLineNumber()).append(" <- ");
                }
                System.out.println("[StorageWars-DamageDiag] src=" + srcId
                        + " player=" + victim.method_5477().getString()
                        + " pos=(" + String.format(Locale.ROOT, "%.1f,%.1f,%.1f", victim.method_23317(), victim.method_23318(), victim.method_23321()) + ")"
                        + " phase=" + phase + " trace=" + sb);
            }

            if (isHost(victim.method_5667()) && !hostCanAlsoPlay) return false;

            // Prevent creative/plaza glitch or void-trigger loops outside real void depth
            if ("outOfWorld".equals(srcId) && victim.method_23318() > -120.0 && phase != MatchPhase.IDLE) {
                return false;
            }

            if (phase == MatchPhase.IDLE || phase == MatchPhase.FINISHED) return true;
            if (phase != MatchPhase.PVP_FIGHT) {
                class_1297 att = source.method_5529();
                if (att instanceof class_1657) return false;
                if (att instanceof class_1493 wolf && wolf.method_6181()) return false;
                if (phase == MatchPhase.PVP_PREP) return false;
                // Auction/loot phases: protect participants from environmental/door/fall hazard deaths
                if ("inWall".equals(srcId) || "cramming".equals(srcId) || "fall".equals(srcId)) {
                    return false;
                }
            }
        }
        return true;
    }

    public synchronized boolean handleAllowDeath(class_1309 entity, class_1282 source) {
        // Track AI Raider elimination during PVP_FIGHT!
        BotContestantEngine.BotProfile botVictim = botEngine.findByEntityUuid(entity.method_5667());
        if (botVictim != null) {
            PlayerState bps = players.get(botVictim.uuid);
            if (bps != null) bps.alive = false;
            if (entity.method_5682() != null) {
                String kName = source.method_5529() != null ? source.method_5529().method_5477().getString() : "缩圈机关";
                if (source.method_5529() instanceof class_3222 ksp && players.containsKey(ksp.method_5667())) {
                    players.get(ksp.method_5667()).kills++;
                } else if (source.method_5529() != null) {
                    BotContestantEngine.BotProfile killerBot = botEngine.findByEntityUuid(source.method_5529().method_5667());
                    if (killerBot != null) {
                        kName = killerBot.name;
                        PlayerState kps = players.get(killerBot.uuid);
                        if (kps != null) kps.kills++;
                    }
                }
                broadcast(entity.method_5682(), "§c⚔ [淘汰出局] §f" + kName + " §7击败了 §b" + botVictim.name + "§7！");
                checkPvpWinner(entity.method_5682());
                syncAll(entity.method_5682());
            }
            return true;
        }

        if (!(entity instanceof class_3222 victim)) return true;
        if (phase == MatchPhase.IDLE || phase == MatchPhase.FINISHED) return true;
        if (isHost(victim.method_5667()) && !hostCanAlsoPlay) {
            victim.method_6033(20f);
            return false;
        }
        if (phase != MatchPhase.PVP_FIGHT) {
            victim.method_6033(20f);
            victim.field_6017 = 0f;
            victim.method_5730();
            victim.method_18800(0, 0, 0);
            if (arenaCenter != null) {
                double distSq = victim.method_5649(arenaCenter.method_10263() + 0.5, arenaCenter.method_10264(), arenaCenter.method_10260() + 0.5);
                if (distSq > 64.0 || victim.method_23318() < arenaCenter.method_10264() - 8.0) {
                    victim.method_14251(victim.method_51469(), arenaCenter.method_10263() + 0.5, arenaCenter.method_10264() + 0.2, arenaCenter.method_10260() + 0.5, 0f, 0f);
                }
            }
            long prevWarn = lastRescueWarnTick.getOrDefault(victim.method_5667(), -1000L);
            if (serverTicks - prevWarn >= 60) {
                lastRescueWarnTick.put(victim.method_5667(), serverTicks);
                String cause = source.method_5525();
                victim.method_43496(class_2561.method_43470("§e[紧急撤离] 拍卖期间触发致死保护 (" + cause + ")，已稳住血量！"));
            }
            return false;
        }

        victim.method_6033(20f);
        victim.method_6012();
        victim.method_7336(class_1934.field_9219);
        PlayerState vps = players.get(victim.method_5667());
        if (vps != null) vps.alive = false;

        var inv = victim.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            class_1799 st = inv.method_5438(i);
            if (!st.method_7960()) {
                victim.method_7328(st.method_7972(), true);
                inv.method_5447(i, class_1799.field_8037);
            }
        }

        String killerStr = source.method_5529() != null ? source.method_5529().method_5477().getString() : "毒圈";
        if (source.method_5529() instanceof class_3222 ksp && players.containsKey(ksp.method_5667())) {
            players.get(ksp.method_5667()).kills++;
        }
        MinecraftServer server = victim.method_5682();
        broadcast(server, "§c⚔ [淘汰出局] §f" + killerStr + " §7击败了 §e" + victim.method_5477().getString() + "§7！");
        broadcastSound(server, "entity.lightning_bolt.thunder", 1.1f);
        checkPvpWinner(server);
        syncAll(server);
        return false;
    }

    private void checkPvpWinner(MinecraftServer server) {
        if (phase != MatchPhase.PVP_FIGHT) return;
        List<PlayerState> aliveList = new ArrayList<>();
        for (PlayerState ps : players.values()) {
            if (ps.alive) aliveList.add(ps);
        }
        if (aliveList.size() <= 1 && !players.isEmpty()) {
            phase = MatchPhase.FINISHED;
            resetWorldBorder(overworld(server));
            botEngine.despawnAllEntities(overworld(server));
            restoreAllPlayerModesAfterMatch(server);
            winnerName = aliveList.isEmpty() ? "无人幸存" : aliveList.get(0).name;
            broadcast(server, "§6§l========================================");
            broadcast(server, "§6§l🏆 [最终冠军诞生!] §e§l" + winnerName + " §f赢得本局大乱斗胜利！");
            broadcast(server, "§6§l========================================");
            broadcastSound(server, "ui.toast.challenge_complete", 1.0f);
            syncAll(server);
            syncHostToOnline(server);
        }
    }

    private void restoreAllPlayerModesAfterMatch(MinecraftServer server) {
        if (server == null || server.method_3760() == null) return;
        class_1934 survival = class_1934.method_8385("survival");
        class_1934 creative = class_1934.method_8385("creative");
        for (class_3222 sp : server.method_3760().method_14571()) {
            try {
                class_1934 cur = sp.field_13974.method_14257();
                if (cur != null && ("spectator".equals(cur.method_8381()) || "adventure".equals(cur.method_8381()))) {
                    boolean shouldBeCreative = isHost(sp.method_5667()) || sp.method_5687(2);
                    sp.method_7336(shouldBeCreative ? creative : survival);
                }
            } catch (Throwable ignored) {}
        }
    }

    public synchronized boolean shouldAllowContainerOrBreak(class_3222 player, class_2338 pos, boolean isBlockBreak) {
        if (phase == MatchPhase.IDLE || (isHost(player.method_5667()) && !hostCanAlsoPlay)) return true;
        if (isBlockBreak && phase != MatchPhase.PVP_FIGHT) {
            return player.method_5687(2) && player.method_7337();
        }
        for (WarehouseLot lot : lots) {
            if (lot.containsInterior(pos)) {
                if (lot.buyerUuid != null && !lot.buyerUuid.equals(player.method_5667())) {
                    if (serverTicks - lot.soldTick < 300) {
                        long sec = Math.max(1, (300 - (serverTicks - lot.soldTick) + 19) / 20);
                        player.method_7353(class_2561.method_43470("§c该仓库归买家 §f" + lot.buyerName + " §c独家保护中 (" + sec + "s)"), true);
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public synchronized void syncOne(class_3222 player) {
        if (player == null) return;
        SwBridge.sendState(player, buildStateJsonFor(player));
    }

    public synchronized void syncAll(MinecraftServer server) {
        if (server == null) return;
        for (class_3222 p : server.method_3760().method_14571()) {
            SwBridge.sendState(p, buildStateJsonFor(p));
        }
    }

    private String buildStateJsonFor(class_3222 viewer) {
        JsonObject root = new JsonObject();
        boolean viewerIsHost = isHost(viewer.method_5667());
        PlayerState ps = players.get(viewer.method_5667());

        root.addProperty("phase", phase.name());
        root.addProperty("hostName", hostName);
        root.addProperty("isHost", viewerIsHost);
        root.addProperty("hostCanPlay", hostCanAlsoPlay);
        root.addProperty("myBalance", ps != null ? ps.balance : 0);
        root.addProperty("myAlive", ps != null ? ps.alive : viewerIsHost);
        boolean allowHostSellIdle = (phase == MatchPhase.IDLE || phase == MatchPhase.FINISHED);
        root.addProperty("myPawnTotal", ((!viewerIsHost || hostCanAlsoPlay) || allowHostSellIdle) ? ItemValuationRegistry.getTotalInventoryPawnValue(viewer) : 0);
        root.addProperty("canSellNow", ((!viewerIsHost || hostCanAlsoPlay) || allowHostSellIdle) && canSellRightNow());
        root.addProperty("totalLots", lots.size());
        root.addProperty("remainingLots", countRemainingLots());
        root.addProperty("minNextStartBid", getMinRemainingStartBid());
        root.addProperty("winnerName", winnerName);

        WarehouseLot activeLot = findLot(selectedLotIndex);
        if (activeLot != null) {
            OwnerPersonaRegistry.Persona persona = OwnerPersonaRegistry.byId(activeLot.personaId);
            root.addProperty("activeLotIndex", activeLot.index);
            root.addProperty("activeLotName", activeLot.name);
            root.addProperty("activePersonaId", persona.id);
            root.addProperty("activeOwnerName", persona.displayName);
            root.addProperty("activeOwnerSubtitle", persona.subtitle);
            root.addProperty("activeStartPrice", activeLot.startPrice);
            root.addProperty("currentBid", phase == MatchPhase.BIDDING ? currentBid : activeLot.startPrice);
            root.addProperty("leaderName", leaderName);
        } else {
            root.addProperty("activeLotIndex", -1);
            root.addProperty("activeLotName", "未选择");
            root.addProperty("activePersonaId", "butcher");
            root.addProperty("activeOwnerName", "-");
            root.addProperty("activeOwnerSubtitle", "");
            root.addProperty("activeStartPrice", 0);
            root.addProperty("currentBid", 0);
            root.addProperty("leaderName", "");
        }

        int timerSec = switch (phase) {
            case BIDDING -> (bidTicksRemaining + 19) / 20;
            case LOOT_GRACE -> (lootGraceTicksRemaining + 19) / 20;
            case SELL_GRACE -> (sellGraceTicksRemaining + 19) / 20;
            case PVP_PREP -> (pvpPrepTicksRemaining + 19) / 20;
            case PVP_FIGHT -> pvpElapsedTicks / 20;
            default -> 0;
        };
        root.addProperty("timerSec", timerSec);
        root.addProperty("peekSecondsLeft", activePeekLotIndex > 0 ? (peekTicksRemaining + 19) / 20 : 0);
        root.addProperty("peekLotIndex", activePeekLotIndex);

        JsonArray lotArr = new JsonArray();
        for (WarehouseLot lot : lots) {
            OwnerPersonaRegistry.Persona p = OwnerPersonaRegistry.byId(lot.personaId);
            JsonObject o = new JsonObject();
            o.addProperty("index", lot.index);
            o.addProperty("name", lot.name);
            o.addProperty("ownerName", p.displayName);
            o.addProperty("status", lot.status.name());
            o.addProperty("startPrice", lot.startPrice);
            o.addProperty("soldPrice", lot.soldPrice);
            o.addProperty("buyerName", lot.buyerName);
            o.addProperty("outcome", lot.status == WarehouseLot.LotStatus.SOLD_OPEN ? lot.rolledOutcome : "");
            lotArr.add(o);
        }
        root.add("lots", lotArr);

        JsonArray pArr = new JsonArray();
        for (PlayerState entry : players.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", entry.name);
            o.addProperty("balance", entry.balance);
            o.addProperty("alive", entry.alive);
            o.addProperty("kills", entry.kills);
            o.addProperty("lotsWon", entry.lotsWon);
            pArr.add(o);
        }
        root.add("players", pArr);
        return root.toString();
    }
}

package com.storagewars.hot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure data cache for client UI with change-detection timestamps for smooth animations.
 */
public final class ClientState {
    public static final class LotSummary {
        public int index;
        public String name;
        public String ownerName;
        public String status;
        public int startPrice;
        public int soldPrice;
        public String buyerName;
        public String outcome;
    }

    public static final class PlayerSummary {
        public String name;
        public int balance;
        public boolean alive;
        public int kills;
        public int lotsWon;
    }

    public static final class HostLotDossier {
        public int index;
        public String name;
        public String status;
        public String personaId;
        public String ownerName;
        public String subtitle;
        public int accentColor;
        public int startPrice;
        public final List<String> storyLines = new ArrayList<>();
        public String rumorHint;
        public String revealedOutcome;
    }

    public static String phase = "IDLE";
    public static String hostName = "";
    public static boolean isHost = false;
    public static int myBalance = 0;
    public static boolean myAlive = true;
    public static int myPawnTotal = 0;
    public static boolean canSellNow = false;
    public static int totalLots = 0;
    public static int remainingLots = 0;
    public static int minNextStartBid = 0;
    public static String winnerName = "";

    public static int activeLotIndex = -1;
    public static String activeLotName = "-";
    public static String activePersonaId = "butcher";
    public static String activeOwnerName = "-";
    public static String activeOwnerSubtitle = "";
    public static int activeStartPrice = 0;
    public static int currentBid = 0;
    public static String leaderName = "";
    public static int timerSec = 0;
    public static int peekSecondsLeft = 0;
    public static int peekLotIndex = -1;

    // Animation triggers (client local wall time ms)
    public static long bidPulseTimeMs = 0L;
    public static long balancePulseTimeMs = 0L;
    public static int lastBalanceDelta = 0;
    public static double smoothBalance = 0.0;
    public static double smoothTimerSec = 0.0;

    public static final List<LotSummary> lots = new ArrayList<>();
    public static final List<PlayerSummary> players = new ArrayList<>();

    public static int hostSelectedLotIndex = -1;
    public static final List<HostLotDossier> hostDossiers = new ArrayList<>();

    private static volatile boolean pendingOpenHostScreen = false;

    private ClientState() {}

    public static void openHostScreenRequested() {
        pendingOpenHostScreen = true;
    }

    public static boolean consumeOpenHostScreenRequested() {
        if (pendingOpenHostScreen) {
            pendingOpenHostScreen = false;
            return true;
        }
        return false;
    }

    public static HostLotDossier getHostDossier(int index) {
        for (HostLotDossier d : hostDossiers) {
            if (d.index == index) return d;
        }
        return hostDossiers.isEmpty() ? null : hostDossiers.get(0);
    }

    public static void applyStateJson(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            long now = System.currentTimeMillis();

            String nextPhase = str(o, "phase", "IDLE");
            int nextBal = num(o, "myBalance", 0);
            int nextBid = num(o, "currentBid", 0);
            String nextLeader = str(o, "leaderName", "");
            int nextTimer = num(o, "timerSec", 0);

            if (nextBal != myBalance && !"IDLE".equals(nextPhase)) {
                lastBalanceDelta = nextBal - myBalance;
                balancePulseTimeMs = now;
            }
            if ((nextBid != currentBid || !nextLeader.equals(leaderName)) && "BIDDING".equals(nextPhase)) {
                bidPulseTimeMs = now;
            }
            if (!nextPhase.equals(phase) && ("LOOT_GRACE".equals(nextPhase) || "BIDDING".equals(nextPhase))) {
                bidPulseTimeMs = now;
            }
            if ("IDLE".equals(phase) && !"IDLE".equals(nextPhase)) {
                smoothBalance = nextBal;
            }
            if (Math.abs(nextTimer - smoothTimerSec) > 1.8) {
                smoothTimerSec = nextTimer;
            }

            phase = nextPhase;
            hostName = str(o, "hostName", "");
            isHost = o.has("isHost") && o.get("isHost").getAsBoolean();
            myBalance = nextBal;
            myAlive = !o.has("myAlive") || o.get("myAlive").getAsBoolean();
            myPawnTotal = num(o, "myPawnTotal", 0);
            canSellNow = o.has("canSellNow") && o.get("canSellNow").getAsBoolean();
            totalLots = num(o, "totalLots", 0);
            remainingLots = num(o, "remainingLots", 0);
            minNextStartBid = num(o, "minNextStartBid", 0);
            winnerName = str(o, "winnerName", "");

            activeLotIndex = num(o, "activeLotIndex", -1);
            activeLotName = str(o, "activeLotName", "-");
            activePersonaId = str(o, "activePersonaId", "butcher");
            activeOwnerName = str(o, "activeOwnerName", "-");
            activeOwnerSubtitle = str(o, "activeOwnerSubtitle", "");
            activeStartPrice = num(o, "activeStartPrice", 0);
            currentBid = nextBid;
            leaderName = nextLeader;
            timerSec = nextTimer;
            peekSecondsLeft = num(o, "peekSecondsLeft", 0);
            peekLotIndex = num(o, "peekLotIndex", -1);

            lots.clear();
            if (o.has("lots") && o.get("lots").isJsonArray()) {
                for (JsonElement el : o.getAsJsonArray("lots")) {
                    JsonObject lo = el.getAsJsonObject();
                    LotSummary ls = new LotSummary();
                    ls.index = num(lo, "index", 0);
                    ls.name = str(lo, "name", "");
                    ls.ownerName = str(lo, "ownerName", "");
                    ls.status = str(lo, "status", "UNOPENED");
                    ls.startPrice = num(lo, "startPrice", 0);
                    ls.soldPrice = num(lo, "soldPrice", 0);
                    ls.buyerName = str(lo, "buyerName", "");
                    ls.outcome = str(lo, "outcome", "");
                    lots.add(ls);
                }
            }

            players.clear();
            if (o.has("players") && o.get("players").isJsonArray()) {
                for (JsonElement el : o.getAsJsonArray("players")) {
                    JsonObject po = el.getAsJsonObject();
                    PlayerSummary ps = new PlayerSummary();
                    ps.name = str(po, "name", "");
                    ps.balance = num(po, "balance", 0);
                    ps.alive = !po.has("alive") || po.get("alive").getAsBoolean();
                    ps.kills = num(po, "kills", 0);
                    ps.lotsWon = num(po, "lotsWon", 0);
                    players.add(ps);
                }
            }
        } catch (Throwable ignored) {}
    }

    public static void applyHostDossierJson(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            hostSelectedLotIndex = num(o, "selectedLotIndex", -1);
            hostDossiers.clear();
            if (o.has("lots") && o.get("lots").isJsonArray()) {
                for (JsonElement el : o.getAsJsonArray("lots")) {
                    JsonObject dObj = el.getAsJsonObject();
                    HostLotDossier d = new HostLotDossier();
                    d.index = num(dObj, "index", 0);
                    d.name = str(dObj, "name", "");
                    d.status = str(dObj, "status", "UNOPENED");
                    d.personaId = str(dObj, "personaId", "butcher");
                    d.ownerName = str(dObj, "ownerName", "");
                    d.subtitle = str(dObj, "subtitle", "");
                    d.accentColor = num(dObj, "accentColor", 0xFFFFD147);
                    d.startPrice = num(dObj, "startPrice", 200);
                    if (dObj.has("storyLines") && dObj.get("storyLines").isJsonArray()) {
                        JsonArray arr = dObj.getAsJsonArray("storyLines");
                        for (JsonElement s : arr) d.storyLines.add(s.getAsString());
                    }
                    d.rumorHint = str(dObj, "rumorHint", "");
                    d.revealedOutcome = str(dObj, "revealedOutcome", "");
                    hostDossiers.add(d);
                }
            }
            net.minecraft.class_310 mc = net.minecraft.class_310.method_1551();
            if (mc != null && mc.field_1755 instanceof HostConsoleScreen screen) {
                screen.refreshFromServerSync();
            }
        } catch (Throwable ignored) {}
    }

    private static String str(JsonObject o, String k, String def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : def;
    }

    private static int num(JsonObject o, String k, int def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : def;
    }
}

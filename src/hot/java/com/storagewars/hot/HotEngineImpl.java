package com.storagewars.hot;

import com.mojang.brigadier.context.CommandContext;
import com.storagewars.shell.SwBridge;
import com.storagewars.shell.SwHotEngine;
import com.storagewars.shell.SwItems;
import net.minecraft.class_1282;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Locale;

/**
 * Hot-swappable entrypoint bridging SwShellMod/SwBridge to StorageWarsManager and Client UIs.
 */
public class HotEngineImpl implements SwHotEngine {
    @Override
    public void onInit() {
        // Reload textures & register Inventory right-click pawn hook seamlessly without restarting MC
        try {
            class_310 mc = class_310.method_1551();
            if (mc != null) {
                mc.execute(() -> {
                    PixelUiHelper.reloadTexturesFromDisk();
                    InventoryPawnOverlay.ensureRegistered();
                });
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void shutdown() {
        StorageWarsManager.get().checkpointRuntimeSnapshot();
    }

    @Override
    public void onPlayerJoin(class_3222 player) {
        StorageWarsManager.get().onPlayerJoin(player);
    }

    @Override
    public void onServerTick(MinecraftServer server) {
        StorageWarsManager.get().tick(server);
    }

    @Override
    public boolean shouldAllowDamage(class_1309 entity, class_1282 source) {
        return StorageWarsManager.get().shouldAllowDamage(entity, source);
    }

    @Override
    public boolean handleAllowDeath(class_1309 entity, class_1282 source) {
        return StorageWarsManager.get().handleAllowDeath(entity, source);
    }

    @Override
    public boolean handleWandAttackOrUse(class_3222 player, class_2338 pos, boolean isRightClick) {
        return StorageWarsManager.get().handleWandAttackOrUse(player, pos, isRightClick);
    }

    @Override
    public boolean shouldAllowContainerOrBreak(class_3222 player, class_2338 pos, boolean isBlockBreak) {
        return StorageWarsManager.get().shouldAllowContainerOrBreak(player, pos, isBlockBreak);
    }

    @Override
    public boolean redeemCashStack(class_3222 player, class_1799 stack) {
        return StorageWarsManager.get().redeemCashStack(player, stack);
    }

    @Override
    public void syncHostDossierTo(class_3222 player) {
        StorageWarsManager.get().syncHostDossierTo(player);
    }

    @Override
    public void onPlayerAction(class_3222 player, String action, int arg) {
        StorageWarsManager.get().handlePlayerAction(player, action, arg);
    }

    @Override
    public void onHostAction(class_3222 player, String action, int lotIdx, int arg) {
        StorageWarsManager.get().handleHostAction(player, action, lotIdx, arg);
    }

    @Override
    public int onCommand(CommandContext<class_2168> ctx, String rawArgs) {
        // Special client UI open dispatch sent via S2C_OPEN_UI
        if (ctx == null && rawArgs != null && rawArgs.startsWith("client_open_")) {
            class_310 mc = class_310.method_1551();
            if (mc != null) {
                if ("client_open_host".equals(rawArgs)) {
                    mc.method_1507(new HostConsoleScreen());
                } else if ("client_open_pawn".equals(rawArgs)) {
                    mc.method_1507(new AuctionPawnScreen());
                }
            }
            return 1;
        }
        if (ctx == null) return 0;

        String trimmed = rawArgs == null ? "" : rawArgs.trim();
        if (trimmed.isEmpty()) {
            ctx.getSource().method_9226(() -> class_2561.method_43470(
                    "§6[仓库盲盒拍卖] 常用指令:\n" +
                            " §e/sw autodetect [半径] §7- 扫描沿街卷帘门仓库并保存原貌备份\n" +
                            " §e/sw host [玩家|none] §7- 任命/取消主持人并发放「主持平板」\n" +
                            " §e/sw start [初始资金] §7- 封门开新局 (单人无友时自动配3名AI陪拍!)\n" +
                            " §e/sw bot add [数量] §7/ §e/sw bot clear §7- 增减 AI 智能竞拍与PK对手\n" +
                            " §e/sw testmode §7- 切换「主持兼参拍」自测开关 (可自己竞价/卖货/参战)\n" +
                            " §e/sw menu §7/ §e/sw pawn §7- 直接打开主持档案台 / 竞价当铺界面\n" +
                            " §e/sw reload §7- 代码与UI像素贴图秒级热更新 (无需重启游戏!)\n" +
                            " §e/sw restore [号] §7- 无损还原街道原貌"
            ), false);
            return 1;
        }

        String[] parts = trimmed.split("\\s+");
        String sub = parts[0].toLowerCase(Locale.ROOT);
        class_2168 src = ctx.getSource();

        try {
            switch (sub) {
                case "autodetect" -> {
                    class_3222 p = src.method_44023();
                    int r = parts.length >= 2 ? Integer.parseInt(parts[1]) : 60;
                    return StorageWarsManager.get().autoDetectStreet(p, r) > 0 ? 1 : 0;
                }
                case "host" -> {
                    class_3222 sender = src.method_44023();
                    if (parts.length >= 2 && "none".equalsIgnoreCase(parts[1])) {
                        StorageWarsManager.get().clearHost(src.method_9211(), sender);
                        return 1;
                    }
                    class_3222 target = sender;
                    if (parts.length >= 2) {
                        class_3222 found = src.method_9211().method_3760().method_14571().stream()
                                .filter(sp -> sp.method_5477().getString().equalsIgnoreCase(parts[1])).findFirst().orElse(null);
                        if (found != null) target = found;
                    }
                    StorageWarsManager.get().setHost(target, sender);
                    return 1;
                }
                case "start" -> {
                    class_3222 p = src.method_44023();
                    int money = parts.length >= 2 ? Integer.parseInt(parts[1]) : 1000;
                    StorageWarsManager.get().startRound(p, money);
                    return 1;
                }
                case "stop" -> {
                    StorageWarsManager.get().stopRound(src.method_9211());
                    return 1;
                }
                case "bot", "bots" -> {
                    class_3222 p = src.method_44023();
                    String op = parts.length >= 2 ? parts[1].toLowerCase(Locale.ROOT) : "add";
                    if ("clear".equals(op)) {
                        StorageWarsManager.get().clearAiBots(p);
                    } else if ("remove".equals(op) || "del".equals(op) || "sub".equals(op) || "-".equals(op)) {
                        int cnt = parts.length >= 3 ? Integer.parseInt(parts[2]) : 1;
                        StorageWarsManager.get().removeAiBots(p, cnt);
                    } else {
                        int cnt = parts.length >= 3 ? Integer.parseInt(parts[2]) : 3;
                        StorageWarsManager.get().addAiBots(p, cnt);
                    }
                    return 1;
                }
                case "testmode", "solo" -> {
                    StorageWarsManager.get().toggleTestMode(src.method_44023());
                    return 1;
                }
                case "menu", "hostui" -> {
                    class_3222 p = src.method_44023();
                    StorageWarsManager.get().syncHostDossierTo(p);
                    SwBridge.sendOpenUi(p, "host");
                    return 1;
                }
                case "pawn", "bid" -> {
                    SwBridge.sendOpenUi(src.method_44023(), "pawn");
                    return 1;
                }
                case "wand" -> {
                    class_3222 p = src.method_44023();
                    p.method_31548().method_7394(new class_1799(SwBridge.LOT_WAND, 1));
                    p.method_43496(class_2561.method_43470("§b已发放圈门魔杖！左键点门角1，右键点门角2，再执行 /sw addlot 5"));
                    return 1;
                }
                case "addlot" -> {
                    class_3222 p = src.method_44023();
                    int d = parts.length >= 2 ? Integer.parseInt(parts[1]) : 5;
                    String kw = parts.length >= 3 ? parts[2] : "";
                    StorageWarsManager.get().addManualLot(p, d, kw);
                    return 1;
                }
                case "recapture" -> {
                    StorageWarsManager.get().recaptureBackup(src.method_44023());
                    return 1;
                }
                case "restore" -> {
                    class_3222 p = src.method_44023();
                    int idx = parts.length >= 2 ? Integer.parseInt(parts[1]) : -1;
                    StorageWarsManager.get().restoreStreet(p, idx);
                    return 1;
                }
                case "selljunk" -> {
                    StorageWarsManager.get().handlePlayerAction(src.method_44023(), "pawn_junk", 0);
                    return 1;
                }
                default -> {
                    src.method_9213(class_2561.method_43470("§c未知子命令: " + sub + "，输入 /sw 查看帮助"));
                    return 0;
                }
            }
        } catch (Throwable t) {
            src.method_9213(class_2561.method_43470("§c命令执行出错: " + t.getMessage()));
            return 0;
        }
    }

    @Override
    public void onClientReceiveState(String json) {
        ClientState.applyStateJson(json);
    }

    @Override
    public void onClientReceiveHostDossier(String json) {
        ClientState.applyHostDossierJson(json);
    }

    @Override
    public void onClientReload() {
        PixelUiHelper.reloadTexturesFromDisk();
        InventoryPawnOverlay.ensureRegistered();
        class_310 mc = class_310.method_1551();
        if (mc != null && mc.field_1687 != null && !"PVP_FIGHT".equals(ClientState.phase)) {
            var border = mc.field_1687.method_8621();
            border.method_11973(29_999_984);
            border.method_11978(0.0, 0.0);
            border.method_11969(59_999_968.0);
        }
        if (mc != null && mc.field_1755 != null) {
            String cname = mc.field_1755.getClass().getSimpleName();
            if ("HostConsoleScreen".equals(cname)) {
                mc.method_1507(new HostConsoleScreen());
            } else if ("AuctionPawnScreen".equals(cname)) {
                mc.method_1507(new AuctionPawnScreen());
            }
        }
    }

    @Override
    public void onHudRender(class_332 ctx, float tickDelta) {
        AuctionHudOverlay.render(ctx, tickDelta);
    }

    @Override
    public void onItemTooltip(class_1799 stack, List<class_2561> lines) {
        int val = ItemValuationRegistry.getStackPawnValue(stack);
        if (val > 0) {
            int single = ItemValuationRegistry.getSinglePawnValue(stack);
            boolean pvpLocked = "PVP_PREP".equals(ClientState.phase) || "PVP_FIGHT".equals(ClientState.phase);
            if (!pvpLocked && (ClientState.canSellNow || "IDLE".equals(ClientState.phase) || "FINISHED".equals(ClientState.phase))) {
                lines.add(class_2561.method_43470("§6[当铺估值] §e可典当 $" + val + (stack.method_7947() > 1 ? (" §7(单件 $" + single + ")") : "")));
                lines.add(class_2561.method_43470("§7背包右键标红 → 点下方 §a一键售卖 §7换钱"));
            } else {
                lines.add(class_2561.method_43470("§c[当铺已锁] PK期间禁止变卖 (参考价 $" + val + ")"));
            }
        }
    }

    @Override
    public void onClientTick() {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null) return;
        if (ClientState.consumeOpenHostScreenRequested()) {
            client.method_1507(new HostConsoleScreen());
        }
        while (SwBridge.KEY_HOST_CONSOLE.method_1436()) {
            if (client.field_1755 == null) {
                SwBridge.sendHostAction("sync_dossiers", 0, 0);
                client.method_1507(new HostConsoleScreen());
            }
        }
        while (SwBridge.KEY_PAWN_BID.method_1436()) {
            if (client.field_1755 == null) client.method_1507(new AuctionPawnScreen());
        }
        while (SwBridge.KEY_BID_50.method_1436()) SwBridge.sendPlayerAction("bid_add", 50);
        while (SwBridge.KEY_BID_100.method_1436()) SwBridge.sendPlayerAction("bid_add", 100);
        while (SwBridge.KEY_BID_200.method_1436()) SwBridge.sendPlayerAction("bid_add", 200);
    }

    @Override
    public void requestOpenHostScreen() {
        ClientState.openHostScreenRequested();
    }

    @Override
    public net.minecraft.class_437 createConfigScreen(net.minecraft.class_437 parent) {
        SwBridge.sendHostAction("sync_dossiers", 0, 0);
        return new HostConsoleScreen();
    }

    @Override
    public void forceCleanupOnDisable(MinecraftServer server) {
        StorageWarsManager.get().clearAiBots(null);
        StorageWarsManager.get().stopRound(server);
    }
}

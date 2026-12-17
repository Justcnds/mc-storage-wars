package com.storagewars.hot;

import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;

/**
 * Pixel-art animated HUD overlay: Brass Auction Ticker with Owner Portrait,
 * swinging gavel, smooth countdown progress bar, rolling cash odometer, and scoreboard.
 */
public final class AuctionHudOverlay {
    private static long lastFrameMs = System.currentTimeMillis();

    private AuctionHudOverlay() {}

    public static void render(class_332 ctx, float tickDelta) {
        if ("IDLE".equals(ClientState.phase) && ClientState.totalLots == 0) return;
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.field_1772 == null || mc.field_1755 != null) return;

        long now = System.currentTimeMillis();
        float dtSec = Math.min(0.1f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;

        ClientState.smoothBalance += (ClientState.myBalance - ClientState.smoothBalance) * Math.min(1f, dtSec * 10f);
        ClientState.smoothTimerSec += (ClientState.timerSec - ClientState.smoothTimerSec) * Math.min(1f, dtSec * 8f);

        class_327 tr = mc.field_1772;
        int w = ctx.method_51421();
        int h = ctx.method_51443();

        if ("IDLE".equals(ClientState.phase)) {
            String idleBanner = "§6[仓库盲盒] §f已登记 §e" + ClientState.totalLots + " §f间仓库 §7| 输入 §e/sw start §7开始拍卖";
            int bw = tr.method_1727(idleBanner) + 28;
            int bx = (w - bw) / 2;
            PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_BRASS, bx, 6, bw, 22);
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GAVEL, bx + 7, 11, 12);
            ctx.method_25303(tr, idleBanner, bx + 22, 13, 0xFFFFFF);
            return;
        }

        // Top-Center Pixel Brass/Crimson Auction Ticker
        boolean isPvp = "PVP_PREP".equals(ClientState.phase) || "PVP_FIGHT".equals(ClientState.phase);
        boolean isBidding = "BIDDING".equals(ClientState.phase);
        int barW = Math.min(392, w - 16);
        int barX = (w - barW) / 2;
        int barH = ClientState.peekSecondsLeft > 0 ? 50 : 40;
        int frameTheme = isPvp ? PixelUiHelper.PANEL_CRIMSON
                : (isBidding ? PixelUiHelper.PANEL_BRASS : PixelUiHelper.PANEL_SLATE);

        PixelUiHelper.drawPanel(ctx, frameTheme, barX, 6, barW, barH);
        if (isBidding) {
            PixelUiHelper.drawShimmerBar(ctx, barX, 6, barW, barH, now, 3400L, 0x1AFFE27A);
        }

        // Left Portrait or PvP Crown/Sword Icon
        if (isPvp) {
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_SWORD, barX + 10, 15, 22);
        } else if ("FINISHED".equals(ClientState.phase)) {
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_CROWN, barX + 10, 15, 22);
        } else {
            PixelUiHelper.drawFramedPortrait(ctx, ClientState.activePersonaId, barX + 10, 13, 24, 0xFFF7D372, now);
        }

        String phaseTag = switch (ClientState.phase) {
            case "HOST_PREVIEW" -> "§6主持解说";
            case "BIDDING" -> "§e§l正在竞拍";
            case "LOOT_GRACE" -> "§a开仓拾宝";
            case "SELL_GRACE" -> "§c变卖救命";
            case "PVP_PREP" -> "§cPK整备";
            case "PVP_FIGHT" -> "§4§l缩圈决战";
            case "FINISHED" -> "§6§l冠军诞生";
            default -> ClientState.phase;
        };

        int tx = barX + 42;
        String line1;
        if (isPvp) {
            line1 = phaseTag + " §7| §f倒计时/已战: §e" + ClientState.timerSec + "s";
        } else if ("FINISHED".equals(ClientState.phase)) {
            line1 = phaseTag + " §7| §6大赢家: §e" + ClientState.winnerName;
        } else {
            line1 = phaseTag + " §7| §e" + ClientState.activeLotName + " §7(" + ClientState.activeOwnerName + ") · 余仓 §f" + ClientState.remainingLots;
        }
        ctx.method_25303(tr, line1, tx, 12, 0xFFFFFF);

        int dispBal = (int) Math.round(ClientState.smoothBalance);
        String line2;
        if (isBidding) {
            String ldr = ClientState.leaderName.isEmpty() ? "暂无(起拍)" : ("§a" + ClientState.leaderName);
            line2 = "§6现价 §e$" + ClientState.currentBid + " §7领先: " + ldr + " §7| §c" + ClientState.timerSec + "s";
        } else if ("SELL_GRACE".equals(ClientState.phase)) {
            line2 = "§c余额不足最低起拍 ($" + ClientState.minNextStartBid + ") · §e按[B]卖装备 (" + ClientState.timerSec + "s)";
        } else if (ClientState.isHost) {
            line2 = "§b主持视角: §f" + ClientState.hostName + " §7| §e按 [H] 打开复古档案室";
        } else {
            line2 = "§a现金 §e$" + dispBal + " §7| §b可当估值 §f$" + ClientState.myPawnTotal + " §7| §e[B]当铺";
        }
        ctx.method_25303(tr, line2, tx, 24, 0xFFFFFF);

        if (ClientState.peekSecondsLeft > 0) {
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_EYE, tx, 35, 10);
            ctx.method_25303(tr, "§d门缝展示中！请看 #" + ClientState.peekLotIndex + "号仓底部 (§f" + ClientState.peekSecondsLeft + "s§d)", tx + 13, 36, 0xFFFFFF);
        }

        // Right Animated Auction Gavel in Top Ticker
        PixelUiHelper.drawAnimatedGavel(ctx, barX + barW - 30, 12, 22, now);

        // Smooth Timer Progress Bar along bottom edge of top ticker
        if (isBidding || "LOOT_GRACE".equals(ClientState.phase) || "SELL_GRACE".equals(ClientState.phase) || "PVP_PREP".equals(ClientState.phase)) {
            float maxT = "LOOT_GRACE".equals(ClientState.phase) ? 12f : ("SELL_GRACE".equals(ClientState.phase) ? 12f : 10f);
            float frac = Math.max(0f, Math.min(1f, (float) ClientState.smoothTimerSec / maxT));
            int progW = barW - 16;
            int fillW = Math.round(progW * frac);
            int progY = 6 + barH - 6;
            ctx.method_25294(barX + 8, progY, barX + 8 + progW, progY + 2, 0xFF10131D);
            boolean urgent = ClientState.timerSec <= 4;
            int barCol = urgent
                    ? ((now / 180L) % 2 == 0 ? 0xFFFF4D5A : 0xFFFFAA33)
                    : (isBidding ? 0xFFF7D372 : 0xFF4ADE80);
            if (fillW > 0) {
                ctx.method_25294(barX + 8, progY, barX + 8 + fillW, progY + 2, barCol);
                ctx.method_25294(barX + 8 + fillW - 2, progY - 1, barX + 8 + fillW, progY + 3, 0xFFFFFFFF);
            }
        }

        // Floating cash delta popup above player balance
        long balDt = now - ClientState.balancePulseTimeMs;
        if (balDt >= 0 && balDt < 1400L && ClientState.lastBalanceDelta != 0) {
            float p = balDt / 1400f;
            int alpha = Math.max(16, (int) ((1f - p) * 255));
            int dy = (int) (p * 16f);
            String dTxt = (ClientState.lastBalanceDelta > 0 ? "+" : "") + "$" + ClientState.lastBalanceDelta;
            int col = (ClientState.lastBalanceDelta > 0 ? 0x4ADE80 : 0xFF5C6B) | (alpha << 24);
            ctx.method_25303(tr, dTxt, barX + barW - 58, 48 - dy, col);
        }

        // Right-side Pixel Scoreboard Card
        if (!ClientState.players.isEmpty()) {
            int rowCount = Math.min(8, ClientState.players.size());
            int panelW = 148;
            int panelH = 26 + rowCount * 12;
            int px = w - panelW - 8;
            int py = 54;
            PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, px, py, panelW, panelH);
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_COIN, px + 8, py + 7, 10);
            ctx.method_25303(tr, "§6§l玩家资金榜", px + 21, py + 8, 0xFFFFFF);
            int y = py + 22;
            for (int i = 0; i < rowCount; i++) {
                ClientState.PlayerSummary ps = ClientState.players.get(i);
                String statusIcon = ps.alive ? "§a●" : "§c✖";
                String nameStr = statusIcon + " §f" + trimName(ps.name, 8);
                String moneyStr = "§e$" + ps.balance;
                ctx.method_25303(tr, nameStr, px + 8, y, 0xFFFFFF);
                ctx.method_25303(tr, moneyStr, px + panelW - 8 - tr.method_1727(moneyStr), y, 0xFFFFFF);
                y += 12;
            }
        }

        // Bottom Keybind Plaque
        String hint = ClientState.isHost
                ? "§e[H] §f打开复古主持档案台   §7|   右键「主持平板」也可随时打开"
                : "§e[B] §f竞价与当铺   §a[Z] §f+$50   §a[X] §f+$100   §a[C] §f+$200";
        int hw = tr.method_1727(hint) + 20;
        int hx = (w - hw) / 2;
        int hy = h - 44;
        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, hx, hy, hw, 18);
        ctx.method_25303(tr, hint, hx + 10, hy + 5, 0xF1F5F9);
    }

    private static String trimName(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}

package com.storagewars.hot;

import com.storagewars.shell.SwBridge;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/**
 * Steel & Emerald Vault Contestant Quick-Bid Console ([B] key).
 * Item pawning now lives directly inside the player's Vanilla Inventory ([E]):
 * right-click items to mark them red, then click the bottom "一键售卖" button!
 */
public class AuctionPawnScreen extends class_437 {
    private long openedAtMs = System.currentTimeMillis();
    private long lastFrameMs = System.currentTimeMillis();

    public AuctionPawnScreen() {
        super(class_2561.method_43470("仓库竞价台"));
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        SwBridge.sendPlayerAction("open_pawn_ui", 0);

        int panelW = Math.min(360, this.field_22789 - 16);
        int panelH = 178;
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        boolean isBidding = "BIDDING".equals(ClientState.phase);
        int bw = (panelW - 44) / 4;
        int by = top + 62;

        PixelButton b50 = new PixelButton(left + 12, by, bw, 22, "+$50", PixelButton.THEME_EMERALD, PixelUiHelper.ICON_COIN, false,
                () -> SwBridge.sendPlayerAction("bid_add", 50));
        PixelButton b100 = new PixelButton(left + 18 + bw, by, bw, 22, "+$100", PixelButton.THEME_EMERALD, PixelUiHelper.ICON_COIN, false,
                () -> SwBridge.sendPlayerAction("bid_add", 100));
        PixelButton b200 = new PixelButton(left + 24 + bw * 2, by, bw, 22, "+$200", PixelButton.THEME_AMETHYST, PixelUiHelper.ICON_COIN, false,
                () -> SwBridge.sendPlayerAction("bid_add", 200));
        PixelButton bAll = new PixelButton(left + 30 + bw * 3, by, bw, 22, "全压梭哈", PixelButton.THEME_GOLD, PixelUiHelper.ICON_CROWN, isBidding,
                () -> SwBridge.sendPlayerAction("bid_allin", 0));

        b50.field_22763 = isBidding;
        b100.field_22763 = isBidding;
        b200.field_22763 = isBidding;
        bAll.field_22763 = isBidding;
        this.method_37063(b50);
        this.method_37063(b100);
        this.method_37063(b200);
        this.method_37063(bAll);

        int footY = top + panelH - 30;
        this.method_37063(new PixelButton(left + 12, footY, 168, 20, "打开背包卖装备 [E]",
                PixelButton.THEME_GOLD, PixelUiHelper.ICON_SCALE, false, () -> {
            if (this.field_22787 != null && this.field_22787.field_1724 != null) {
                this.field_22787.method_1507(new net.minecraft.class_490(this.field_22787.field_1724));
            }
        }));
        this.method_37063(new PixelButton(left + panelW - 84, footY, 72, 20, "关闭",
                PixelButton.THEME_SLATE, -1, false, this::method_25419));
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dtSec = Math.min(0.1f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        ClientState.smoothBalance += (ClientState.myBalance - ClientState.smoothBalance) * Math.min(1f, dtSec * 12f);

        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        int panelW = Math.min(360, this.field_22789 - 16);
        int panelH = 178;
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, "BIDDING".equals(ClientState.phase) ? PixelUiHelper.PANEL_EMERALD : PixelUiHelper.PANEL_SLATE,
                left, top, panelW, panelH);

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, left + 10, top + 8, panelW - 20, 44);
        PixelUiHelper.drawFramedPortrait(ctx, ClientState.activePersonaId, left + 16, top + 14, 30, 0xFF4ADE80, now);

        int tx = left + 53;
        int dispBal = (int) Math.round(ClientState.smoothBalance);
        ctx.method_25303(this.field_22793, "§a§l仓库竞价台 §7(快捷加价 [Z/X/C])", tx, top + 13, 0xFFFFFF);
        String lotLine = "BIDDING".equals(ClientState.phase)
                ? ("§e" + ClientState.activeLotName + " §7| 现价 §6$" + ClientState.currentBid + " §7(" + (ClientState.leaderName.isEmpty() ? "起拍" : ClientState.leaderName) + ") §c" + ClientState.timerSec + "s")
                : ("§7当前阶段: " + ClientState.phase + " · 等待主持人开拍下一间");
        ctx.method_25303(this.field_22793, lotLine, tx, top + 26, 0xE2E8F0);

        String balStr = "§6现金: §e$" + dispBal;
        int balW = this.field_22793.method_1727(balStr);
        ctx.method_25303(this.field_22793, balStr, left + panelW - 44 - balW, top + 13, 0xFFFFFF);
        PixelUiHelper.drawAnimatedGavel(ctx, left + panelW - 38, top + 14, 24, now);

        // Clean tip card guiding players to the new Inventory right-click selling flow
        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_SLATE, left + 12, top + 92, panelW - 24, 46);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_SCALE, left + 18, top + 100, 10);
        ctx.method_25303(this.field_22793, "§e出售物品请直接按 §b[E] §e打开背包！", left + 32, top + 101, 0xFFFFFF);
        ctx.method_25303(this.field_22793, "§7右键物品标红选择，点下方 §a一键售卖 §7即可 (关背包自动清空标记)", left + 18, top + 116, 0xCBD5E1);

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}

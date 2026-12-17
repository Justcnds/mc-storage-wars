package com.storagewars.hot;

import com.storagewars.shell.SwHubCompat;
import com.storagewars.shell.SwBridge;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_5481;

import java.util.List;

/**
 * Vintage Brass & Parchment Host Dossier & Control Console ([H] or Host Tablet).
 * Includes 1-click AI Bot spawner and Solo Test-Mode toggle for testing alone.
 */
public class HostConsoleScreen extends class_437 {
    private static final int LOTS_PER_PAGE = 7;

    private int selectedLotIdx;
    private int lotPage = 0;
    private long openedAtMs;
    private long lastDossierSwitchMs;
    private float smoothSelRowY = -1f;
    private long lastFrameMs = System.currentTimeMillis();

    public HostConsoleScreen() {
        this(ClientState.hostSelectedLotIndex > 0
                ? ClientState.hostSelectedLotIndex
                : (ClientState.activeLotIndex > 0 ? ClientState.activeLotIndex : 1));
        if (ClientState.hostDossiers.isEmpty()) {
            SwBridge.sendHostAction("sync_dossiers", 0, 0);
        }
    }

    public HostConsoleScreen(int initialLotIdx) {
        this(initialLotIdx, System.currentTimeMillis());
    }

    private HostConsoleScreen(int initialLotIdx, long openedAtMs) {
        super(class_2561.method_43470("主持人档案室 · 前生今世"));
        this.selectedLotIdx = initialLotIdx;
        this.openedAtMs = openedAtMs;
        this.lastDossierSwitchMs = System.currentTimeMillis();
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        int panelW = Math.min(476, this.field_22789 - 14);
        int panelH = Math.min(262, this.field_22790 - 14);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        // Left column: Lot buttons
        int maxPage = Math.max(0, (ClientState.hostDossiers.size() - 1) / LOTS_PER_PAGE);
        if (lotPage > maxPage) lotPage = maxPage;
        int listX = left + 10;
        int listY = top + 30;
        int start = lotPage * LOTS_PER_PAGE;
        for (int i = 0; i < LOTS_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= ClientState.hostDossiers.size()) break;
            ClientState.HostLotDossier d = ClientState.hostDossiers.get(idx);
            String stTag = switch (d.status) {
                case "BIDDING" -> "在拍";
                case "SOLD_OPEN", "OPENING" -> "已售";
                case "PASSED" -> "流拍";
                default -> "待拍";
            };
            String label = "#" + d.index + " " + trim(d.ownerName, 5) + " · " + stTag;
            int btnTheme = (d.index == selectedLotIdx) ? PixelButton.THEME_GOLD
                    : ("BIDDING".equals(d.status) ? PixelButton.THEME_AMETHYST
                    : ("SOLD_OPEN".equals(d.status) ? PixelButton.THEME_EMERALD : PixelButton.THEME_SLATE));
            final int lotId = d.index;
            this.method_37063(new PixelButton(listX, listY + i * 24, 114, 21, label, btnTheme, -1, d.index == selectedLotIdx, () -> {
                selectedLotIdx = lotId;
                lastDossierSwitchMs = System.currentTimeMillis();
                SwBridge.sendHostAction("select_lot", lotId, 0);
                rebuild();
            }));
        }

        int pFootY = top + panelH - 30;
        PixelButton prevBtn = new PixelButton(listX, pFootY, 55, 19, "< 上页", PixelButton.THEME_SLATE, -1, false, () -> {
            if (lotPage > 0) { lotPage--; rebuild(); }
        });
        prevBtn.field_22763 = lotPage > 0;
        this.method_37063(prevBtn);

        PixelButton nextBtn = new PixelButton(listX + 59, pFootY, 55, 19, "下页 >", PixelButton.THEME_SLATE, -1, false, () -> {
            if (lotPage < maxPage) { lotPage++; rebuild(); }
        });
        nextBtn.field_22763 = lotPage < maxPage;
        this.method_37063(nextBtn);

        // Right column: Host Command Deck
        int rx = left + panelW - 126;
        int ry = top + 30;
        boolean isBiddingNow = "BIDDING".equals(ClientState.phase);
        final PixelButton[] startRef = new PixelButton[1];
        startRef[0] = new PixelButton(rx, ry, 116, 18,
                isBiddingNow ? "本仓正在竞拍中..." : "开始竞拍本仓",
                PixelButton.THEME_GOLD, PixelUiHelper.ICON_GAVEL, !isBiddingNow,
                () -> {
                    if (startRef[0] != null) startRef[0].field_22763 = false;
                    SwBridge.sendHostAction("start_bid", selectedLotIdx, 0);
                });
        startRef[0].field_22763 = !isBiddingNow;
        this.method_37063(startRef[0]);
        this.method_37063(new PixelButton(rx, ry + 20, 116, 18, "掀门缝 5 秒", PixelButton.THEME_AMETHYST, PixelUiHelper.ICON_EYE, false,
                () -> SwBridge.sendHostAction("peek_5s", selectedLotIdx, 0)));

        this.method_37063(new PixelButton(rx, ry + 40, 56, 18, "价 -50", PixelButton.THEME_SLATE, -1, false,
                () -> SwBridge.sendHostAction("set_price", selectedLotIdx, -50)));
        this.method_37063(new PixelButton(rx + 60, ry + 40, 56, 18, "价 +50", PixelButton.THEME_EMERALD, -1, false,
                () -> SwBridge.sendHostAction("set_price", selectedLotIdx, 50)));

        this.method_37063(new PixelButton(rx, ry + 60, 56, 18, "传送", PixelButton.THEME_SLATE, PixelUiHelper.ICON_COMPASS, false, () -> {
            SwBridge.sendHostAction("tp_lot", selectedLotIdx, 0);
            this.method_25419();
        }));
        this.method_37063(new PixelButton(rx + 60, ry + 60, 56, 18, "换人设", PixelButton.THEME_AMETHYST, -1, false,
                () -> SwBridge.sendHostAction("cycle_persona", selectedLotIdx, 0)));

        this.method_37063(new PixelButton(rx, ry + 80, 56, 18, "落槌", PixelButton.THEME_GOLD, PixelUiHelper.ICON_GAVEL, false,
                () -> SwBridge.sendHostAction("force_hammer", selectedLotIdx, 0)));
        this.method_37063(new PixelButton(rx + 60, ry + 80, 56, 18, "流拍", PixelButton.THEME_CRIMSON, -1, false,
                () -> SwBridge.sendHostAction("pass_lot", selectedLotIdx, 0)));

        this.method_37063(new PixelButton(rx, ry + 101, 116, 18, "提前进入PK决战", PixelButton.THEME_CRIMSON, PixelUiHelper.ICON_SWORD, false, () -> {
            SwBridge.sendHostAction("force_pvp", selectedLotIdx, 0);
            this.method_25419();
        }));
        this.method_37063(new PixelButton(rx, ry + 121, 116, 18, "重置开新一局", PixelButton.THEME_GOLD, PixelUiHelper.ICON_CROWN, false,
                () -> SwBridge.sendHostAction("reset_round", 0, 0)));

        // Fine-grained AI Bot add/subtract/clear controls + Solo Test Mode
        this.method_37063(new PixelButton(rx, ry + 141, 36, 18, "+1 AI", PixelButton.THEME_EMERALD, -1, false,
                () -> SwBridge.sendHostAction("add_bots", 0, 1)));
        this.method_37063(new PixelButton(rx + 40, ry + 141, 36, 18, "-1 AI", PixelButton.THEME_CRIMSON, -1, false,
                () -> SwBridge.sendHostAction("remove_bots", 0, 1)));
        this.method_37063(new PixelButton(rx + 80, ry + 141, 36, 18, "清AI", PixelButton.THEME_SLATE, -1, false,
                () -> SwBridge.sendHostAction("clear_bots", 0, 0)));

        this.method_37063(new PixelButton(rx, ry + 161, 56, 18, "+3 AI", PixelButton.THEME_EMERALD, -1, false,
                () -> SwBridge.sendHostAction("add_bots", 0, 3)));
        this.method_37063(new PixelButton(rx + 60, ry + 161, 56, 18, "自拍开关", PixelButton.THEME_AMETHYST, -1, false,
                () -> SwBridge.sendHostAction("toggle_testmode", 0, 0)));

        this.method_37063(new PixelButton(rx, ry + 181, 56, 18, "扫描街", PixelButton.THEME_SLATE, PixelUiHelper.ICON_RADAR, false,
                () -> SwBridge.sendHostAction("autodetect", 0, 0)));
        this.method_37063(new PixelButton(rx + 60, ry + 181, 56, 18, "还原街", PixelButton.THEME_SLATE, -1, false,
                () -> SwBridge.sendHostAction("restore_street", 0, 0)));

        boolean hubOn = SwHubCompat.isEnabled("storagewars");
        this.method_37063(new PixelButton(rx, pFootY, 68, 19,
                hubOn ? "总开关: 开" : "总开关: 关",
                hubOn ? PixelButton.THEME_EMERALD : PixelButton.THEME_CRIMSON,
                -1, false,
                () -> {
                    boolean next = !SwHubCompat.isEnabled("storagewars");
                    class_310 mc = class_310.method_1551();
                    if (mc != null && mc.method_1562() != null) {
                        if (SwHubCompat.isHubLoaded()) {
                            class_2540 buf = PacketByteBufs.create();
                            buf.method_10814("toggle");
                            buf.method_10814("storagewars");
                            buf.writeBoolean(next);
                            class_2960 ch = new class_2960("cnhub", "c2s_action");
                            if (ClientPlayNetworking.canSend(ch)) ClientPlayNetworking.send(ch, buf);
                        }
                        SwHubCompat.setEnabled("storagewars", next, mc.method_1576(), true);
                    } else {
                        SwHubCompat.setEnabled("storagewars", next, null, true);
                    }
                    rebuild();
                }));
        this.method_37063(new PixelButton(rx + 72, pFootY, 44, 19, "关闭", PixelButton.THEME_SLATE, -1, false,
                this::method_25419));
    }

    private void rebuild() {
        if (this.field_22787 != null) {
            HostConsoleScreen next = new HostConsoleScreen(this.selectedLotIdx, this.openedAtMs);
            next.lotPage = this.lotPage;
            next.smoothSelRowY = this.smoothSelRowY;
            this.field_22787.method_1507(next);
        }
    }

    public void refreshFromServerSync() {
        if (ClientState.getHostDossier(this.selectedLotIdx) == null && !ClientState.hostDossiers.isEmpty()) {
            this.selectedLotIdx = ClientState.hostDossiers.get(0).index;
        }
        this.method_37067();
        this.method_25426();
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dtSec = Math.min(0.1f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;

        this.method_25420(ctx, mouseX, mouseY, delta);
        PixelUiHelper.pushOpenTransform(ctx, openedAtMs, this.field_22789, this.field_22790);

        int panelW = Math.min(476, this.field_22789 - 14);
        int panelH = Math.min(262, this.field_22790 - 14);
        int left = (this.field_22789 - panelW) / 2;
        int top = (this.field_22790 - panelH) / 2;

        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_BRASS, left, top, panelW, panelH);

        ctx.method_25294(left + 10, top + 8, left + panelW - 10, top + 24, 0xCC1E1824);
        ctx.method_49601(left + 10, top + 8, panelW - 20, 16, 0xFF8C662C);
        PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_GAVEL, left + 14, top + 10, 12);
        ctx.method_25303(this.field_22793, "§6§l主持人档案室 · 前主人「前生今世」", left + 30, top + 12, 0xFFF7D372);
        String badge = "§7保密无剧透 · 第 " + (lotPage + 1) + " 页";
        ctx.method_25303(this.field_22793, badge, left + panelW - 18 - this.field_22793.method_1727(badge), top + 12, 0xCBD5E1);

        int cx = left + 130;
        int cy = top + 30;
        int cw = panelW - 262;
        int ch = panelH - 40;
        PixelUiHelper.drawPanel(ctx, PixelUiHelper.PANEL_PARCHMENT, cx, cy, cw, ch);

        ClientState.HostLotDossier d = ClientState.getHostDossier(selectedLotIdx);
        if (d == null) {
            List<class_5481> emptyLines = this.field_22793.method_1728(
                    class_2561.method_43470("§7暂无已登记仓库，请点击右侧「扫描街」或执行 /sw autodetect"),
                    cw - 24
            );
            int ey = cy + 18;
            for (class_5481 line : emptyLines) {
                ctx.method_35720(this.field_22793, line, cx + 12, ey, 0xCCCCCC);
                ey += 11;
            }
        } else {
            long swDt = Math.max(0L, now - lastDossierSwitchMs);
            float swT = Math.min(1f, swDt / 160f);
            int slideY = (int) ((1f - swT) * 5f);

            int portSize = 40;
            PixelUiHelper.drawFramedPortrait(ctx, d.personaId, cx + 10, cy + 10 + slideY, portSize, d.accentColor, now);

            int tx = cx + 58;
            ctx.method_25303(this.field_22793, "§6§l#" + d.index + "号仓 · " + d.ownerName, tx, cy + 12 + slideY, 0xFFFFFF);
            ctx.method_25303(this.field_22793, "§7" + d.subtitle, tx, cy + 24 + slideY, 0xE2D5C1);
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_COIN, tx, cy + 37 + slideY, 10);
            ctx.method_25303(this.field_22793, "§a起拍价: §e$" + d.startPrice, tx + 13, cy + 38 + slideY, 0xFFFFFF);

            ctx.method_25294(cx + 10, cy + 56, cx + cw - 10, cy + 57, 0xAA8C662C);

            int textY = cy + 63 + slideY;
            int innerW = cw - 20;
            for (String p : d.storyLines) {
                List<class_5481> wrapped = this.field_22793.method_1728(class_2561.method_43470("§f" + p), innerW);
                for (class_5481 line : wrapped) {
                    if (textY > cy + ch - 48) break;
                    ctx.method_35720(this.field_22793, line, cx + 10, textY, 0xF3EAD8);
                    textY += 10;
                }
                textY += 3;
            }

            int hintY = cy + ch - 40;
            ctx.method_25294(cx + 8, hintY, cx + cw - 8, cy + ch - 8, 0xCC211430);
            ctx.method_49601(cx + 8, hintY, cw - 16, 32, 0xFF7B42A8);
            PixelUiHelper.drawIcon(ctx, PixelUiHelper.ICON_EYE, cx + 12, hintY + 4, 10);
            List<class_5481> rumorLines = this.field_22793.method_1728(class_2561.method_43470("§d" + d.rumorHint), innerW - 14);
            int ry = hintY + 4;
            for (class_5481 line : rumorLines) {
                if (ry > cy + ch - 15) break;
                ctx.method_35720(this.field_22793, line, cx + 25, ry, 0xE9D5FF);
                ry += 10;
            }
        }

        int start = lotPage * LOTS_PER_PAGE;
        int selPosInPage = -1;
        for (int i = 0; i < LOTS_PER_PAGE && start + i < ClientState.hostDossiers.size(); i++) {
            if (ClientState.hostDossiers.get(start + i).index == selectedLotIdx) {
                selPosInPage = i;
                break;
            }
        }
        if (selPosInPage >= 0) {
            float targetY = top + 30 + selPosInPage * 24 + 6;
            if (smoothSelRowY < 0) smoothSelRowY = targetY;
            smoothSelRowY += (targetY - smoothSelRowY) * Math.min(1f, dtSec * 16f);
            ctx.method_25294(left + 6, (int) smoothSelRowY, left + 9, (int) smoothSelRowY + 9, 0xFFF7D372);
        }

        super.method_25394(ctx, mouseX, mouseY, delta);
        PixelUiHelper.popTransform(ctx);
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    @Override
    public boolean method_25421() {
        return false;
    }
}

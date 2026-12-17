package com.storagewars.hot;

import com.storagewars.shell.SwBridge;
import net.minecraft.class_1011;
import net.minecraft.class_1043;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4587;
import net.minecraft.class_7833;

import java.io.File;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Pixel-art UI rendering engine with live disk PNG hot-reload support.
 */
public final class PixelUiHelper {
    public static final class_2960 ATLAS = new class_2960(SwBridge.MOD_ID, "textures/gui/ui_atlas.png");
    public static final int ATLAS_SIZE = 256;

    public static final int PANEL_BRASS = 0;
    public static final int PANEL_EMERALD = 48;
    public static final int PANEL_PARCHMENT = 96;
    public static final int PANEL_SLATE = 144;
    public static final int PANEL_CRIMSON = 192;

    public static final int ICON_GAVEL = 0;
    public static final int ICON_COIN = 1;
    public static final int ICON_EYE = 2;
    public static final int ICON_SCALE = 3;
    public static final int ICON_SWORD = 4;
    public static final int ICON_LOCK = 5;
    public static final int ICON_COMPASS = 6;
    public static final int ICON_RADAR = 7;
    public static final int ICON_CROWN = 8;

    private static final Map<String, class_2960> PORTRAIT_CACHE = new HashMap<>();
    private static boolean diskReloadAttempted = false;

    private PixelUiHelper() {}

    public static class_2960 getPortrait(String personaId) {
        String id = (personaId == null || personaId.isBlank()) ? "butcher" : personaId;
        return PORTRAIT_CACHE.computeIfAbsent(id,
                k -> new class_2960(SwBridge.MOD_ID, "textures/gui/portraits/" + k + ".png"));
    }

    /**
     * Hot-reloads ui_atlas.png and all 12 portraits directly from disk into Minecraft's TextureManager
     * so visual pixel-art edits appear immediately on /sw reload without restarting the client!
     */
    public static void reloadTexturesFromDisk() {
        diskReloadAttempted = true;
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.method_1531() == null) return;

        String[] roots = {
                "E:\\cursorProject\\mc-storage-wars\\src\\shell\\resources\\assets\\storagewars\\textures\\gui",
                "config\\mc-storage-wars\\textures\\gui"
        };
        File guiRoot = null;
        for (String r : roots) {
            File f = new File(r);
            if (f.isDirectory()) {
                guiRoot = f;
                break;
            }
        }
        if (guiRoot == null) return;

        registerDiskPng(mc, ATLAS, new File(guiRoot, "ui_atlas.png"));
        File portraitsDir = new File(guiRoot, "portraits");
        File[] files = portraitsDir.listFiles((d, name) -> name.endsWith(".png"));
        if (files != null) {
            for (File f : files) {
                String id = f.getName().substring(0, f.getName().length() - 4);
                registerDiskPng(mc, getPortrait(id), f);
            }
        }
    }

    private static void ensureDiskLoaded() {
        if (!diskReloadAttempted) {
            reloadTexturesFromDisk();
        }
    }

    private static void registerDiskPng(class_310 mc, class_2960 id, File file) {
        if (!file.isFile()) return;
        try (FileInputStream fis = new FileInputStream(file)) {
            class_1011 nativeImg = class_1011.method_4309(fis);
            class_1043 tex = new class_1043(nativeImg);
            mc.method_1531().method_4616(id, tex);
        } catch (Throwable ignored) {}
    }

    public static void drawPanel(class_332 ctx, int uOffset, int x, int y, int w, int h) {
        ensureDiskLoaded();
        if (w <= 0 || h <= 0) return;
        int b = Math.min(8, Math.min(w / 2, h / 2));
        int src = 48;
        int midW = Math.max(0, w - b * 2);
        int midH = Math.max(0, h - b * 2);
        int srcMid = src - b * 2;

        ctx.method_25293(ATLAS, x, y, b, b, uOffset, 0, b, b, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - b, y, b, b, uOffset + src - b, 0, b, b, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x, y + h - b, b, b, uOffset, src - b, b, b, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - b, y + h - b, b, b, uOffset + src - b, src - b, b, b, ATLAS_SIZE, ATLAS_SIZE);

        if (midW > 0) {
            ctx.method_25293(ATLAS, x + b, y, midW, b, uOffset + b, 0, srcMid, b, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + b, y + h - b, midW, b, uOffset + b, src - b, srcMid, b, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midH > 0) {
            ctx.method_25293(ATLAS, x, y + b, b, midH, uOffset, b, b, srcMid, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + w - b, y + b, b, midH, uOffset + src - b, b, b, srcMid, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midW > 0 && midH > 0) {
            ctx.method_25293(ATLAS, x + b, y + b, midW, midH, uOffset + b, b, srcMid, srcMid, ATLAS_SIZE, ATLAS_SIZE);
        }
    }

    public static void drawButtonFrame(class_332 ctx, int themeIdx, int stateIdx, int x, int y, int w, int h) {
        ensureDiskLoaded();
        int u = themeIdx * 48;
        int v = 48 + stateIdx * 18;
        int bx = 4;
        int by = 4;
        int midW = Math.max(0, w - bx * 2);
        int midH = Math.max(0, h - by * 2);

        ctx.method_25293(ATLAS, x, y, bx, by, u, v, bx, by, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - bx, y, bx, by, u + 48 - bx, v, bx, by, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x, y + h - by, bx, by, u, v + 18 - by, bx, by, ATLAS_SIZE, ATLAS_SIZE);
        ctx.method_25293(ATLAS, x + w - bx, y + h - by, bx, by, u + 48 - bx, v + 18 - by, bx, by, ATLAS_SIZE, ATLAS_SIZE);

        if (midW > 0) {
            ctx.method_25293(ATLAS, x + bx, y, midW, by, u + bx, v, 48 - bx * 2, by, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + bx, y + h - by, midW, by, u + bx, v + 18 - by, 48 - bx * 2, by, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midH > 0) {
            ctx.method_25293(ATLAS, x, y + by, bx, midH, u, v + by, bx, 18 - by * 2, ATLAS_SIZE, ATLAS_SIZE);
            ctx.method_25293(ATLAS, x + w - bx, y + by, bx, midH, u + 48 - bx, v + by, bx, 18 - by * 2, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (midW > 0 && midH > 0) {
            ctx.method_25293(ATLAS, x + bx, y + by, midW, midH, u + bx, v + by, 48 - bx * 2, 18 - by * 2, ATLAS_SIZE, ATLAS_SIZE);
        }
    }

    public static void drawIcon(class_332 ctx, int iconIdx, int x, int y, int size) {
        if (iconIdx < 0) return;
        ensureDiskLoaded();
        ctx.method_25293(ATLAS, x, y, size, size, iconIdx * 16, 128, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
    }

    public static void drawFramedPortrait(class_332 ctx, String personaId, int x, int y, int size, int accentColor, long timeMs) {
        ensureDiskLoaded();
        ctx.method_25294(x - 2, y - 2, x + size + 2, y + size + 2, 0xFF0A090F);
        ctx.method_49601(x - 2, y - 2, size + 4, size + 4, accentColor | 0xFF000000);
        ctx.method_49601(x - 1, y - 1, size + 2, size + 2, 0xFFF7D372);
        ctx.method_25293(getPortrait(personaId), x, y, size, size, 0, 0, 32, 32, 32, 32);

        long cycle = timeMs % 3500L;
        if (cycle < 450L) {
            float p = cycle / 450f;
            int sx = x + (int) (p * (size + 8)) - 4;
            int barX0 = Math.max(x, sx);
            int barX1 = Math.min(x + size, sx + 3);
            if (barX1 > barX0) {
                ctx.method_25294(barX0, y, barX1, y + size, 0x26FFFFFF);
            }
        }
    }

    public static void drawAnimatedGavel(class_332 ctx, int cx, int cy, int size, long nowMs) {
        ensureDiskLoaded();
        long dt = nowMs - ClientState.bidPulseTimeMs;
        float angle = 0f;
        if (dt >= 0 && dt < 520L) {
            float t = dt / 520f;
            if (t < 0.22f) {
                angle = -38f * (t / 0.22f);
            } else if (t < 0.48f) {
                float s = (t - 0.22f) / 0.26f;
                angle = -38f + 54f * (s * s);
            } else {
                float r = (t - 0.48f) / 0.52f;
                angle = 16f * (float) Math.cos(r * Math.PI * 2.5) * (1f - r);
            }
        } else if ("BIDDING".equals(ClientState.phase)) {
            angle = (float) Math.sin(nowMs * 0.004) * 5f;
        }

        class_4587 ms = ctx.method_51448();
        ms.method_22903();
        ms.method_22904(cx + size * 0.75, cy + size * 0.75, 0);
        ms.method_22907(class_7833.field_40716.rotationDegrees(angle));
        ctx.method_25293(ATLAS, (int) (-size * 0.75), (int) (-size * 0.75), size, size, 0, 144, 32, 32, ATLAS_SIZE, ATLAS_SIZE);
        ms.method_22909();

        if (dt >= 210L && dt < 520L) {
            int frame = Math.min(3, (int) ((dt - 210L) / 78L));
            ctx.method_25293(ATLAS, cx - 2, cy - 2, 14, 14, 32 + frame * 16, 144, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
        }
    }

    public static void pushOpenTransform(class_332 ctx, long openedAtMs, int screenW, int screenH) {
        long elapsed = Math.max(0L, System.currentTimeMillis() - openedAtMs);
        float t = Math.min(1f, elapsed / 180f);
        float inv = 1f - t;
        float ease = 1f - inv * inv * inv;
        float sc = 0.93f + 0.07f * ease;
        float dy = (1f - ease) * 10f;

        class_4587 ms = ctx.method_51448();
        ms.method_22903();
        ms.method_22904(screenW * 0.5, screenH * 0.5 + dy, 0);
        ms.method_22905(sc, sc, 1f);
        ms.method_22904(-screenW * 0.5, -screenH * 0.5, 0);
    }

    public static void popTransform(class_332 ctx) {
        ctx.method_51448().method_22909();
    }

    public static void drawShimmerBar(class_332 ctx, int x, int y, int w, int h, long nowMs, long periodMs, int color) {
        long m = nowMs % periodMs;
        if (m < 420L) {
            float p = m / 420f;
            int sx = x + (int) (p * (w + 18)) - 9;
            int a = Math.max(x + 2, sx);
            int b = Math.min(x + w - 2, sx + 5);
            if (b > a) {
                ctx.method_25294(a, y + 2, b, y + h - 2, color);
            }
        }
    }
}

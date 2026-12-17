package com.storagewars.hot;

import com.storagewars.shell.SwHubCompat;
import com.storagewars.shell.SwBridge;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.class_1109;
import net.minecraft.class_1661;
import net.minecraft.class_1703;
import net.minecraft.class_1735;
import net.minecraft.class_1799;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_3417;
import net.minecraft.class_437;
import net.minecraft.class_465;
import net.minecraft.class_490;

import java.lang.reflect.Field;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * Adds right-click item marking (red highlight) and a bottom "一键售卖：$XXX" button
 * directly inside the vanilla Player Inventory screen ([E]).
 * Marks automatically reset whenever the inventory is closed without selling.
 */
public final class InventoryPawnOverlay {
    private static final String PROP_REGISTERED = "storagewars.inv_hook_registered_v1";
    private static final String PROP_DISPATCHER = "storagewars.inv_hook_dispatcher_v1";
    private static final String PROP_HOOKED_SCREENS = "storagewars.inv_hooked_screens_v1";

    private static final Set<Integer> MARKED_PLAYER_SLOTS = new LinkedHashSet<>();
    private static class_437 activeInvScreen = null;
    private static PixelButton activeSellButton = null;

    private static Field fX;
    private static Field fY;
    private static Field fBgW;
    private static Field fBgH;
    private static Field fHandler;

    static {
        try {
            fX = class_465.class.getDeclaredField("field_2776");
            fX.setAccessible(true);
            fY = class_465.class.getDeclaredField("field_2800");
            fY.setAccessible(true);
            fBgW = class_465.class.getDeclaredField("field_2792");
            fBgW.setAccessible(true);
            fBgH = class_465.class.getDeclaredField("field_2779");
            fBgH.setAccessible(true);
            fHandler = class_465.class.getDeclaredField("field_2797");
            fHandler.setAccessible(true);
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
    }

    private InventoryPawnOverlay() {}

    public static void ensureRegistered() {
        BiConsumer<String, Object[]> live = InventoryPawnOverlay::dispatch;
        System.getProperties().put(PROP_DISPATCHER, live);

        if (System.getProperties().containsKey(PROP_REGISTERED)) {
            return;
        }
        System.getProperties().put(PROP_REGISTERED, Boolean.TRUE);
        Set<Object> hooked = Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));
        System.getProperties().put(PROP_HOOKED_SCREENS, hooked);

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof class_490)) return;
            invokeDispatcher("after_init", screen);
            if (hooked.add(screen)) {
                ScreenMouseEvents.allowMouseClick(screen).register((scr, mouseX, mouseY, button) ->
                        Boolean.TRUE.equals(invokeClickDispatcher(scr, mouseX, mouseY, button)));
                ScreenEvents.afterRender(screen).register((scr, ctx, mouseX, mouseY, delta) ->
                        invokeDispatcher("after_render", scr, ctx));
                ScreenEvents.remove(screen).register(scr ->
                        invokeDispatcher("remove", scr));
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static void invokeDispatcher(String op, Object... args) {
        Object obj = System.getProperties().get(PROP_DISPATCHER);
        if (obj instanceof BiConsumer<?, ?> raw) {
            ((BiConsumer<String, Object[]>) raw).accept(op, args);
        }
    }

    private static Boolean invokeClickDispatcher(class_437 screen, double mouseX, double mouseY, int button) {
        Object[] result = new Object[] { Boolean.TRUE };
        invokeDispatcher("allow_click", screen, mouseX, mouseY, button, result);
        return (Boolean) result[0];
    }

    private static void dispatch(String op, Object[] args) {
        switch (op) {
            case "after_init" -> onAfterInit((class_490) args[0]);
            case "after_render" -> onAfterRender((class_490) args[0], (class_332) args[1]);
            case "remove" -> onRemove((class_437) args[0]);
            case "allow_click" -> {
                boolean allow = onAllowMouseClick((class_490) args[0], (Double) args[1], (Double) args[2], (Integer) args[3]);
                ((Object[]) args[4])[0] = allow;
            }
        }
    }

    private static void onAfterInit(class_490 screen) {
        if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) {
            MARKED_PLAYER_SLOTS.clear();
            activeInvScreen = null;
            activeSellButton = null;
            return;
        }
        // Opening a brand-new Inventory window always starts clean; toggling Recipe Book preserves current marks
        if (activeInvScreen != screen) {
            MARKED_PLAYER_SLOTS.clear();
            activeInvScreen = screen;
        }

        int invX = getInt(fX, screen, (screen.field_22789 - 176) / 2);
        int invY = getInt(fY, screen, (screen.field_22790 - 166) / 2);
        int bgW = getInt(fBgW, screen, 176);
        int bgH = getInt(fBgH, screen, 166);

        activeSellButton = new PixelButton(
                invX, invY + bgH + 4, bgW, 20,
                "右键物品标红 · 一键售卖: $0",
                PixelButton.THEME_SLATE,
                PixelUiHelper.ICON_SCALE,
                false,
                InventoryPawnOverlay::executeBatchSell
        );
        updateButtonAppearance(screen);
        Screens.getButtons(screen).add(activeSellButton);
    }

    private static boolean onAllowMouseClick(class_490 screen, double mouseX, double mouseY, int button) {
        if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return true;
        if (button != 1) return true;
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.field_1724 == null) return true;
        // Let normal vanilla right-click placement work if holding items on the cursor
        if (!mc.field_1724.field_7512.method_34255().method_7960()) return true;

        class_1703 handler = getHandler(screen);
        if (handler == null) return true;

        int invX = getInt(fX, screen, 0);
        int invY = getInt(fY, screen, 0);
        class_1735 hovered = null;
        for (class_1735 slot : handler.field_7761) {
            if (!(slot.field_7871 instanceof class_1661)) continue;
            int sx = invX + slot.field_7873;
            int sy = invY + slot.field_7872;
            if (mouseX >= sx - 1 && mouseX < sx + 17 && mouseY >= sy - 1 && mouseY < sy + 17) {
                hovered = slot;
                break;
            }
        }
        if (hovered == null) return true;

        class_1799 stack = hovered.method_7677();
        if (stack.method_7960() || ItemValuationRegistry.getStackPawnValue(stack) <= 0) {
            return true;
        }

        int playerSlotIdx = hovered.method_34266();
        if (!MARKED_PLAYER_SLOTS.remove(playerSlotIdx)) {
            MARKED_PLAYER_SLOTS.add(playerSlotIdx);
        }
        playClickSound(mc, MARKED_PLAYER_SLOTS.contains(playerSlotIdx) ? 1.25f : 0.9f);
        return false; // consume click so stack isn't split onto cursor
    }

    private static void onAfterRender(class_490 screen, class_332 ctx) {
        if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return;
        class_1703 handler = getHandler(screen);
        if (handler == null) return;

        int invX = getInt(fX, screen, (screen.field_22789 - 176) / 2);
        int invY = getInt(fY, screen, (screen.field_22790 - 166) / 2);
        int bgW = getInt(fBgW, screen, 176);
        int bgH = getInt(fBgH, screen, 166);

        // Draw crisp red highlight overlay on every marked sellable slot
        for (class_1735 slot : handler.field_7761) {
            if (!(slot.field_7871 instanceof class_1661)) continue;
            int pIdx = slot.method_34266();
            if (!MARKED_PLAYER_SLOTS.contains(pIdx)) continue;
            class_1799 st = slot.method_7677();
            if (st.method_7960() || ItemValuationRegistry.getStackPawnValue(st) <= 0) {
                MARKED_PLAYER_SLOTS.remove(pIdx);
                continue;
            }
            int sx = invX + slot.field_7873;
            int sy = invY + slot.field_7872;
            ctx.method_25294(sx, sy, sx + 16, sy + 16, 0x5CE6263C);
            ctx.method_49601(sx - 1, sy - 1, 18, 18, 0xFFFF3B4E);
        }

        if (activeSellButton != null && Screens.getButtons(screen).contains(activeSellButton)) {
            activeSellButton.method_46421(invX);
            activeSellButton.method_46419(invY + bgH + 4);
            activeSellButton.method_25358(bgW);
            updateButtonAppearance(screen);
        }
    }

    private static void onRemove(class_437 screen) {
        if (screen == activeInvScreen) {
            MARKED_PLAYER_SLOTS.clear();
            activeInvScreen = null;
            activeSellButton = null;
        }
    }

    private static void updateButtonAppearance(class_490 screen) {
        if (activeSellButton == null) return;
        int[] stats = computeMarkedSummary();
        int count = stats[0];
        int totalVal = stats[1];

        boolean pvpLocked = "PVP_PREP".equals(ClientState.phase) || "PVP_FIGHT".equals(ClientState.phase);
        boolean canSell = ClientState.canSellNow || "IDLE".equals(ClientState.phase) || "FINISHED".equals(ClientState.phase);

        if (pvpLocked) {
            activeSellButton.field_22763 = false;
            activeSellButton.setTheme(PixelButton.THEME_CRIMSON);
            activeSellButton.setHeroShimmer(false);
            activeSellButton.method_25355(class_2561.method_43470("§cPK阶段已锁当铺 · 不可售卖"));
            return;
        }
        if (!canSell) {
            activeSellButton.field_22763 = false;
            activeSellButton.setTheme(PixelButton.THEME_SLATE);
            activeSellButton.setHeroShimmer(false);
            activeSellButton.method_25355(class_2561.method_43470("§7纯主持视角 (/sw testmode 开参拍)"));
            return;
        }

        if (count > 0 && totalVal > 0) {
            activeSellButton.field_22763 = true;
            activeSellButton.setTheme(PixelButton.THEME_GOLD);
            activeSellButton.setHeroShimmer(true);
            activeSellButton.method_25355(class_2561.method_43470("§e一键售卖：§a$" + totalVal + " §f(" + count + "格)"));
        } else {
            activeSellButton.field_22763 = false;
            activeSellButton.setTheme(PixelButton.THEME_SLATE);
            activeSellButton.setHeroShimmer(false);
            activeSellButton.method_25355(class_2561.method_43470("§7右键物品标红 · 一键售卖: $0"));
        }
    }

    private static int[] computeMarkedSummary() {
        class_310 mc = class_310.method_1551();
        if (mc == null || mc.field_1724 == null) return new int[] {0, 0};
        var inv = mc.field_1724.method_31548();
        int count = 0;
        int total = 0;
        Iterator<Integer> it = MARKED_PLAYER_SLOTS.iterator();
        while (it.hasNext()) {
            int idx = it.next();
            if (idx < 0 || idx >= inv.method_5439()) {
                it.remove();
                continue;
            }
            class_1799 st = inv.method_5438(idx);
            int val = ItemValuationRegistry.getStackPawnValue(st);
            if (st.method_7960() || val <= 0) {
                it.remove();
                continue;
            }
            count++;
            total += val;
        }
        return new int[] {count, total};
    }

    private static void executeBatchSell() {
        if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return;
        if (MARKED_PLAYER_SLOTS.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (Integer idx : MARKED_PLAYER_SLOTS) {
            if (sb.length() > 0) sb.append(',');
            sb.append(idx);
        }
        MARKED_PLAYER_SLOTS.clear();
        if (sb.length() > 0) {
            SwBridge.sendPlayerAction("pawn_batch:" + sb, 0);
        }
    }

    private static void playClickSound(class_310 mc, float pitch) {
        try {
            if (mc != null && mc.method_1483() != null) {
                mc.method_1483().method_4873(class_1109.method_47978(class_3417.field_15015, pitch));
            }
        } catch (Throwable ignored) {}
    }

    private static int getInt(Field f, Object target, int fallback) {
        if (f == null || target == null) return fallback;
        try {
            return f.getInt(target);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static class_1703 getHandler(class_465<?> screen) {
        if (fHandler == null || screen == null) return null;
        try {
            return (class_1703) fHandler.get(screen);
        } catch (Throwable ignored) {
            return null;
        }
    }
}

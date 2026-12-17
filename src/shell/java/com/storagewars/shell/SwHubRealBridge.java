package com.storagewars.shell;

import com.cnhub.api.CnHubApi;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

final class SwHubRealBridge {
    private SwHubRealBridge() {}

    static boolean isEnabled(String modId) { return CnHubApi.isEnabled(modId); }

    static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        CnHubApi.setEnabled(modId, enabled, server, broadcast);
    }

    static void registerMain(Supplier<List<class_1799>> items) {
        CnHubApi.registerCreativeItems(SwBridge.MOD_ID, "仓库盲盒拍卖", 10, items);
        CnHubApi.registerMod(new CnHubApi.ModDescriptor(
                SwBridge.MOD_ID,
                "仓库盲盒拍卖",
                "盲盒竞拍 · 档案室 · 典当与缩圈PK",
                CnHubApi.ModCategory.GAMEPLAY,
                10,
                true,
                (enabled, server) -> {
                    if (!enabled) {
                        SwHotEngine e = SwBridge.getEngine();
                        if (e != null && server != null) {
                            e.forceCleanupOnDisable(server);
                        }
                        CnHubApi.resetWorldCleanup(server, true);
                    }
                }
        ));
    }

    static void registerClient() {
        CnHubApi.bindClientKey(SwBridge.MOD_ID, "主持人档案室", GLFW.GLFW_KEY_H, () -> SwBridge.KEY_HOST_CONSOLE);
        CnHubApi.bindClientKey(SwBridge.MOD_ID, "当铺与竞拍面板", GLFW.GLFW_KEY_B, () -> SwBridge.KEY_PAWN_BID);
        CnHubApi.bindClientKey(SwBridge.MOD_ID, "加价 $50", GLFW.GLFW_KEY_Z, () -> SwBridge.KEY_BID_50);
        CnHubApi.bindClientKey(SwBridge.MOD_ID, "加价 $100", GLFW.GLFW_KEY_X, () -> SwBridge.KEY_BID_100);
        CnHubApi.bindClientKey(SwBridge.MOD_ID, "加价 $200", GLFW.GLFW_KEY_C, () -> SwBridge.KEY_BID_200);
        CnHubApi.setClientMenuOpener(SwBridge.MOD_ID, () -> {
            class_310 mc = class_310.method_1551();
            SwHotEngine eng = SwBridge.getEngine();
            if (mc != null && eng != null) {
                mc.method_1507(eng.createConfigScreen(mc.field_1755));
            }
        });
    }
}

package com.storagewars.shell;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.class_1282;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_2168;
import net.minecraft.class_2338;
import net.minecraft.class_2561;
import net.minecraft.class_3222;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/**
 * Contract implemented by com.storagewars.hot.HotEngineImpl inside the swappable hot JAR.
 */
public interface SwHotEngine {
    void onInit();
    void shutdown();

    void onPlayerJoin(class_3222 player);
    void onServerTick(MinecraftServer server);
    boolean shouldAllowDamage(class_1309 entity, class_1282 source);
    boolean handleAllowDeath(class_1309 entity, class_1282 source);
    boolean handleWandAttackOrUse(class_3222 player, class_2338 pos, boolean isRightClick);
    boolean shouldAllowContainerOrBreak(class_3222 player, class_2338 pos, boolean isBlockBreak);

    boolean redeemCashStack(class_3222 player, class_1799 stack);
    void syncHostDossierTo(class_3222 player);

    void onPlayerAction(class_3222 player, String action, int arg);
    void onHostAction(class_3222 player, String action, int lotIdx, int arg);
    int onCommand(CommandContext<class_2168> ctx, String rawArgs);

    // Client hooks
    void onClientReceiveState(String json);
    void onClientReceiveHostDossier(String json);
    void onClientReload();
    void onHudRender(class_332 ctx, float tickDelta);
    void onItemTooltip(class_1799 stack, List<class_2561> lines);
    void onClientTick();
    void requestOpenHostScreen();
    class_437 createConfigScreen(class_437 parent);
    void forceCleanupOnDisable(MinecraftServer server);
}

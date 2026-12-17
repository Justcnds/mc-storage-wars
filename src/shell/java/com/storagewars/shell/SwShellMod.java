package com.storagewars.shell;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1269;
import net.minecraft.class_1299;
import net.minecraft.class_1308;
import net.minecraft.class_1311;
import net.minecraft.class_1799;
import net.minecraft.class_2168;
import net.minecraft.class_2170;
import net.minecraft.class_2378;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3222;
import net.minecraft.class_3675;
import net.minecraft.class_5134;
import net.minecraft.class_7923;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Lightweight static Fabric shell. Delegates all game logic, AI bots, UI screens,
 * and PNG texture hot-reloading to SwHotEngine so edits apply live via /sw reload without restarting MC.
 */
public class SwShellMod implements ModInitializer, ClientModInitializer {
    private static boolean mainInitialized = false;
    private static boolean clientInitialized = false;
    private static int autoWatchTicks = 0;
    private static long lastKnownHotMtime = 0L;

    @Override
    public void onInitialize() {
        if (mainInitialized) return;
        mainInitialized = true;

        SwItems.registerAll();

        SwBridge.BOT_PLAYER_TYPE = class_2378.method_10230(
                class_7923.field_41177,
                new class_2960(SwBridge.MOD_ID, "bot_player"),
                class_1299.class_1300.method_5903(SwBotEntity::new, class_1311.field_6302)
                        .method_17687(0.6f, 1.8f)
                        .method_27299(64)
                        .method_27300(2)
                        .method_5905("bot_player")
        );
        FabricDefaultAttributeRegistry.register(
                SwBridge.BOT_PLAYER_TYPE,
                class_1308.method_26828()
                        .method_26868(class_5134.field_23716, 20.0)
                        .method_26868(class_5134.field_23719, 0.34)
                        .method_26868(class_5134.field_23721, 3.5)
                        .method_26868(class_5134.field_23717, 64.0)
        );

        SwHubCompat.registerMain(() -> List.of(
                new class_1799(SwBridge.HOST_TABLET),
                new class_1799(SwBridge.LOT_WAND),
                new class_1799(SwBridge.CASH_100),
                new class_1799(SwBridge.CASH_300),
                new class_1799(SwBridge.CASH_500)
        ));

        CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> {
            registerRoot(dispatcher, "sw");
            registerRoot(dispatcher, "storagewars");
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            SwHotEngine e = SwBridge.getEngine();
            if (e != null) e.onPlayerJoin(handler.field_14140);
        }));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            checkAutoHotReload(server);
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return;
            SwHotEngine e = SwBridge.getEngine();
            if (e != null) e.onServerTick(server);
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return true;
            SwHotEngine e = SwBridge.getEngine();
            return e == null || e.shouldAllowDamage(entity, source);
        });

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return true;
            SwHotEngine e = SwBridge.getEngine();
            return e == null || e.handleAllowDeath(entity, source);
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> {
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return class_1269.field_5811;
            if (!world.field_9236 && player instanceof class_3222 sp && SwBridge.getEngine() != null) {
                if (SwBridge.getEngine().handleWandAttackOrUse(sp, pos, false)) {
                    return class_1269.field_5812;
                }
                if (!SwBridge.getEngine().shouldAllowContainerOrBreak(sp, pos, true)) {
                    return class_1269.field_5814;
                }
            }
            return class_1269.field_5811;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return class_1269.field_5811;
            if (!world.field_9236 && player instanceof class_3222 sp && SwBridge.getEngine() != null) {
                if (SwBridge.getEngine().handleWandAttackOrUse(sp, hitResult.method_17777(), true)) {
                    return class_1269.field_5812;
                }
                if (!SwBridge.getEngine().shouldAllowContainerOrBreak(sp, hitResult.method_17777(), false)) {
                    return class_1269.field_5814;
                }
            }
            return class_1269.field_5811;
        });

        ServerPlayNetworking.registerGlobalReceiver(SwBridge.C2S_PLAYER_ACTION, (server, player, handler, buf, sender) -> {
            String action = buf.method_19772();
            int arg = buf.readInt();
            server.execute(() -> {
                SwHotEngine e = SwBridge.getEngine();
                if (e != null) e.onPlayerAction(player, action, arg);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(SwBridge.C2S_HOST_ACTION, (server, player, handler, buf, sender) -> {
            String action = buf.method_19772();
            int lotIdx = buf.readInt();
            int arg = buf.readInt();
            server.execute(() -> {
                SwHotEngine e = SwBridge.getEngine();
                if (e != null) e.onHostAction(player, action, lotIdx, arg);
            });
        });

        ensureHotEngineLoaded("shell-main-init");
    }

    @Override
    public void onInitializeClient() {
        if (clientInitialized) return;
        clientInitialized = true;

        EntityRendererRegistry.register(SwBridge.BOT_PLAYER_TYPE, SwBotEntityRenderer::new);

        SwBridge.KEY_HOST_CONSOLE = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.storagewars.host_console", class_3675.class_307.field_1668, GLFW.GLFW_KEY_H, "category.storagewars"));
        SwBridge.KEY_PAWN_BID = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.storagewars.pawn_bid", class_3675.class_307.field_1668, GLFW.GLFW_KEY_B, "category.storagewars"));
        SwBridge.KEY_BID_50 = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.storagewars.bid_50", class_3675.class_307.field_1668, GLFW.GLFW_KEY_Z, "category.storagewars"));
        SwBridge.KEY_BID_100 = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.storagewars.bid_100", class_3675.class_307.field_1668, GLFW.GLFW_KEY_X, "category.storagewars"));
        SwBridge.KEY_BID_200 = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.storagewars.bid_200", class_3675.class_307.field_1668, GLFW.GLFW_KEY_C, "category.storagewars"));

        SwHubCompat.registerClient();

        ClientPlayNetworking.registerGlobalReceiver(SwBridge.S2C_STATE, (client, handler, buf, sender) -> {
            String json = buf.method_19772();
            client.execute(() -> {
                SwHotEngine e = SwBridge.getEngine();
                if (e != null) e.onClientReceiveState(json);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(SwBridge.S2C_HOST_DOSSIER, (client, handler, buf, sender) -> {
            String json = buf.method_19772();
            client.execute(() -> {
                SwHotEngine e = SwBridge.getEngine();
                if (e != null) e.onClientReceiveHostDossier(json);
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(SwBridge.S2C_RELOAD, (client, handler, buf, sender) ->
                client.execute(() -> {
                    String path = resolveHotJarPath();
                    if (path != null) {
                        SwBridge.loadHotJar(path, "s2c:/sw reload");
                    }
                    SwHotEngine e = SwBridge.getEngine();
                    if (e != null) e.onClientReload();
                }));

        ClientPlayNetworking.registerGlobalReceiver(SwBridge.S2C_OPEN_UI, (client, handler, buf, sender) -> {
            String which = buf.method_19772();
            client.execute(() -> {
                SwHotEngine e = SwBridge.getEngine();
                if (e != null) e.onCommand(null, "client_open_" + which);
            });
        });

        HudRenderCallback.EVENT.register((ctx, delta) -> {
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return;
            SwHotEngine e = SwBridge.getEngine();
            if (e != null) e.onHudRender(ctx, delta);
        });

        ItemTooltipCallback.EVENT.register((stack, ctx, lines) -> {
            if (!SwHubCompat.isEnabled(SwBridge.MOD_ID)) return;
            SwHotEngine e = SwBridge.getEngine();
            if (e != null) e.onItemTooltip(stack, lines);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.field_1724 == null || !SwHubCompat.isEnabled(SwBridge.MOD_ID)) return;
            SwHotEngine e = SwBridge.getEngine();
            if (e != null) e.onClientTick();
        });

        ensureHotEngineLoaded("shell-client-init");
    }

    private static void registerRoot(CommandDispatcher<class_2168> dispatcher, String name) {
        dispatcher.register(class_2170.method_9247(name)
                .executes(ctx -> forwardCmd(ctx, ""))
                .then(class_2170.method_9247("reload")
                        .executes(SwShellMod::reloadHotCommand))
                .then(class_2170.method_9244("args", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "args");
                            if ("reload".equalsIgnoreCase(raw.trim())) {
                                return reloadHotCommand(ctx);
                            }
                            return forwardCmd(ctx, raw);
                        })));
    }

    private static int forwardCmd(CommandContext<class_2168> ctx, String raw) {
        SwHotEngine e = SwBridge.getEngine();
        if (e == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[StorageWars] Hot engine not loaded! Run /sw reload"));
            return 0;
        }
        return e.onCommand(ctx, raw);
    }

    private static void checkAutoHotReload(net.minecraft.server.MinecraftServer server) {
        if (++autoWatchTicks % 20 != 0) return;
        File devHot = new File("E:\\cursorProject\\mc-storage-wars\\build\\libs\\mc-storage-wars-hot.jar");
        if (!devHot.isFile()) return;
        long mtime = devHot.lastModified();
        if (lastKnownHotMtime == 0L) {
            lastKnownHotMtime = mtime;
            return;
        }
        if (mtime > lastKnownHotMtime + 500L) {
            lastKnownHotMtime = mtime;
            if (SwBridge.loadHotJar(devHot.getAbsolutePath(), "auto-watch")) {
                if (server != null && server.method_3760() != null) {
                    for (class_3222 p : server.method_3760().method_14571()) {
                        SwBridge.sendReloadSignal(p);
                        p.method_7353(class_2561.method_43470("§a[StorageWars] 检测到新版 hot.jar，已全自动热更新！"), false);
                        SwHotEngine e = SwBridge.getEngine();
                        if (e != null) e.onPlayerJoin(p);
                    }
                }
            }
        }
    }

    private static int reloadHotCommand(CommandContext<class_2168> ctx) {
        String path = resolveHotJarPath();
        if (path == null) {
            ctx.getSource().method_9213(class_2561.method_43470("§c[StorageWars] 找不到热加载 JAR，请先运行 build-hot.ps1"));
            return 0;
        }
        boolean ok = SwBridge.loadHotJar(path, "command:/sw reload");
        if (ok) {
            for (class_3222 p : ctx.getSource().method_9211().method_3760().method_14571()) {
                SwBridge.sendReloadSignal(p);
                SwHotEngine e = SwBridge.getEngine();
                if (e != null) e.onPlayerJoin(p);
            }
            ctx.getSource().method_9226(() -> class_2561.method_43470("§a[StorageWars] 代码 + UI 像素贴图热加载成功！(无需重启游戏)"), false);
            return 1;
        }
        ctx.getSource().method_9213(class_2561.method_43470("§c[StorageWars] 热加载失败，请看日志"));
        return 0;
    }

    private static synchronized void ensureHotEngineLoaded(String reason) {
        if (SwBridge.getEngine() != null) return;
        String path = resolveHotJarPath();
        if (path != null) {
            SwBridge.loadHotJar(path, reason);
        }
    }

    private static String resolveHotJarPath() {
        String existing = SwBridge.getLastHotJarPath();
        if (existing != null && new File(existing).isFile()) {
            return existing;
        }
        String devPath = "E:\\cursorProject\\mc-storage-wars\\build\\libs\\mc-storage-wars-hot.jar";
        if (new File(devPath).isFile()) {
            return devPath;
        }
        Path cfgJar = FabricLoader.getInstance().getConfigDir().resolve("mc-storage-wars").resolve("hot.jar");
        try {
            if (!Files.isRegularFile(cfgJar)) {
                try (InputStream in = SwShellMod.class.getResourceAsStream("/hot-bundle/mc-storage-wars-hot.jar")) {
                    if (in != null) {
                        Files.createDirectories(cfgJar.getParent());
                        Files.copy(in, cfgJar, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (Throwable ignored) {}
        return cfgJar.toFile().isFile() ? cfgJar.toAbsolutePath().toString() : null;
    }
}

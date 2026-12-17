package com.storagewars.shell;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_1299;
import net.minecraft.class_1792;
import net.minecraft.class_2540;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_3222;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Static bridge residing in Fabric KnotClassLoader.
 * Manages child-first loading and instant hot-swapping of mc-storage-wars-hot.jar.
 */
public final class SwBridge {
    public static final String MOD_ID = "storagewars";
    public static final class_2960 S2C_STATE = new class_2960(MOD_ID, "s2c_state");
    public static final class_2960 S2C_HOST_DOSSIER = new class_2960(MOD_ID, "s2c_host_dossier");
    public static final class_2960 S2C_RELOAD = new class_2960(MOD_ID, "s2c_reload");
    public static final class_2960 S2C_OPEN_UI = new class_2960(MOD_ID, "s2c_open_ui");
    public static final class_2960 C2S_PLAYER_ACTION = new class_2960(MOD_ID, "c2s_player_action");
    public static final class_2960 C2S_HOST_ACTION = new class_2960(MOD_ID, "c2s_host_action");

    public static class_1299<SwBotEntity> BOT_PLAYER_TYPE;

    public static class_1792 HOST_TABLET;
    public static class_1792 LOT_WAND;
    public static class_1792 CASH_100;
    public static class_1792 CASH_300;
    public static class_1792 CASH_500;

    public static class_304 KEY_HOST_CONSOLE;
    public static class_304 KEY_PAWN_BID;
    public static class_304 KEY_BID_50;
    public static class_304 KEY_BID_100;
    public static class_304 KEY_BID_200;

    private static volatile SwHotEngine ENGINE;
    private static volatile ChildFirstHotLoader ACTIVE_LOADER;
    private static volatile String LAST_HOT_JAR_PATH;

    private SwBridge() {}

    public static SwHotEngine getEngine() {
        return ENGINE;
    }

    public static String getLastHotJarPath() {
        return LAST_HOT_JAR_PATH;
    }

    public static void sendState(class_3222 player, String json) {
        if (player == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(json);
        ServerPlayNetworking.send(player, S2C_STATE, buf);
    }

    public static void sendHostDossier(class_3222 host, String json) {
        if (host == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(json);
        ServerPlayNetworking.send(host, S2C_HOST_DOSSIER, buf);
    }

    public static void sendReloadSignal(class_3222 player) {
        if (player == null) return;
        ServerPlayNetworking.send(player, S2C_RELOAD, PacketByteBufs.create());
    }

    public static void sendOpenUi(class_3222 player, String which) {
        if (player == null) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(which);
        ServerPlayNetworking.send(player, S2C_OPEN_UI, buf);
    }

    public static void sendPlayerAction(String action, int arg) {
        if (!ClientPlayNetworking.canSend(C2S_PLAYER_ACTION)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(action);
        buf.writeInt(arg);
        ClientPlayNetworking.send(C2S_PLAYER_ACTION, buf);
    }

    public static void sendHostAction(String action, int lotIdx, int arg) {
        if (!ClientPlayNetworking.canSend(C2S_HOST_ACTION)) return;
        class_2540 buf = PacketByteBufs.create();
        buf.method_10814(action);
        buf.writeInt(lotIdx);
        buf.writeInt(arg);
        ClientPlayNetworking.send(C2S_HOST_ACTION, buf);
    }

    public static synchronized boolean loadHotJar(String jarPath, String reason) {
        if (jarPath == null || jarPath.isBlank()) return false;
        File src = new File(jarPath);
        if (!src.isFile()) return false;
        try {
            Path tempDir = Path.of(System.getProperty("java.io.tmpdir"), "storagewars-hot-cache");
            Files.createDirectories(tempDir);
            Path tempJar = tempDir.resolve("hot-" + System.currentTimeMillis() + ".jar");
            Files.copy(src.toPath(), tempJar, StandardCopyOption.REPLACE_EXISTING);

            SwHotEngine prev = ENGINE;
            ChildFirstHotLoader prevLoader = ACTIVE_LOADER;

            ClassLoader knotLoader = SwBridge.class.getClassLoader();
            ChildFirstHotLoader nextLoader = new ChildFirstHotLoader(new URL[]{tempJar.toUri().toURL()}, knotLoader);
            Class<?> implClass = Class.forName("com.storagewars.hot.HotEngineImpl", true, nextLoader);
            SwHotEngine nextEngine = (SwHotEngine) implClass.getDeclaredConstructor().newInstance();

            if (prev != null) {
                try {
                    prev.shutdown();
                } catch (Throwable t) {
                    t.printStackTrace(System.err);
                }
            }
            ENGINE = nextEngine;
            ACTIVE_LOADER = nextLoader;
            LAST_HOT_JAR_PATH = src.getAbsolutePath();
            nextEngine.onInit();

            if (prevLoader != null) {
                try {
                    prevLoader.close();
                } catch (Throwable ignored) {}
            }
            System.out.println("[StorageWars] Loaded hot JAR (" + reason + ") from " + src.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            System.err.println("[StorageWars] Failed loading hot JAR (" + reason + "): " + t);
            t.printStackTrace(System.err);
            return false;
        }
    }

    public static final class ChildFirstHotLoader extends URLClassLoader {
        private final ClassLoader platformLoader = ClassLoader.getPlatformClassLoader();
        private final ClassLoader systemLoader = ClassLoader.getSystemClassLoader();

        ChildFirstHotLoader(URL[] urls, ClassLoader parent) {
            super("StorageWarsHotLoader", urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c != null) {
                    if (resolve) resolveClass(c);
                    return c;
                }
                if (name.startsWith("com.storagewars.hot.")) {
                    try {
                        c = findClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }
                ClassLoader parent = getParent();
                if (parent != null) {
                    try {
                        c = parent.loadClass(name);
                        if (resolve) resolveClass(c);
                        return c;
                    } catch (ClassNotFoundException ignored) {}
                }
                try {
                    c = findClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}
                try {
                    c = platformLoader.loadClass(name);
                    if (resolve) resolveClass(c);
                    return c;
                } catch (ClassNotFoundException ignored) {}
                c = systemLoader.loadClass(name);
                if (resolve) resolveClass(c);
                return c;
            }
        }
    }
}

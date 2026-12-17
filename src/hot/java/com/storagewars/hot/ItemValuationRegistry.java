package com.storagewars.hot;

import com.storagewars.shell.SwBridge;
import com.storagewars.shell.SwItems;
import net.minecraft.class_1739;
import net.minecraft.class_1747;
import net.minecraft.class_1753;
import net.minecraft.class_1764;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1812;
import net.minecraft.class_1829;
import net.minecraft.class_1831;
import net.minecraft.class_1887;
import net.minecraft.class_1890;
import net.minecraft.class_2960;
import net.minecraft.class_3222;
import net.minecraft.class_7923;

import java.util.HashMap;
import java.util.Map;

/**
 * Balanced pawn valuation for weapons, armor, tools, potions, valuables, and junk.
 * Players can convert unwanted/spare loot into cash during the auction phase,
 * creating tactical keep-for-PK vs sell-for-another-warehouse decisions.
 */
public final class ItemValuationRegistry {
    private static final Map<String, Integer> BASE_VALUES = new HashMap<>();

    static {
        // Junk / filler ($5 - $20)
        put("stick", 5);
        put("rotten_flesh", 5);
        put("bone", 8);
        put("string", 8);
        put("feather", 6);
        put("dirt", 2);
        put("cobblestone", 3);
        put("cod", 10);
        put("salmon", 12);
        put("tropical_fish", 15);
        put("pufferfish", 25);
        put("wet_sponge", 15);
        put("sponge", 25);
        put("leather_helmet", 15);
        put("leather_chestplate", 25);
        put("leather_leggings", 20);
        put("leather_boots", 15);
        put("wooden_sword", 12);
        put("wooden_axe", 15);
        put("wooden_pickaxe", 12);
        put("wooden_shovel", 10);

        // Stone / Chain / Gold mid-low ($30 - $85)
        put("stone_sword", 30);
        put("stone_axe", 35);
        put("stone_pickaxe", 30);
        put("stone_shovel", 25);
        put("golden_sword", 45);
        put("golden_axe", 50);
        put("golden_pickaxe", 45);
        put("golden_helmet", 45);
        put("golden_chestplate", 70);
        put("golden_leggings", 60);
        put("golden_boots", 40);
        put("chainmail_helmet", 50);
        put("chainmail_chestplate", 85);
        put("chainmail_leggings", 70);
        put("chainmail_boots", 45);

        // Iron gear ($65 - $135)
        put("iron_sword", 80);
        put("iron_axe", 90);
        put("iron_pickaxe", 75);
        put("iron_shovel", 55);
        put("iron_hoe", 45);
        put("flint_and_steel", 25);
        put("iron_helmet", 70);
        put("iron_chestplate", 120);
        put("iron_leggings", 105);
        put("iron_boots", 65);
        put("shield", 75);
        put("bow", 85);
        put("crossbow", 110);
        put("arrow", 4);
        put("spectral_arrow", 8);
        put("tipped_arrow", 12);
        put("fishing_rod", 35);

        // Diamond gear ($160 - $300)
        put("diamond_sword", 190);
        put("diamond_axe", 210);
        put("diamond_pickaxe", 180);
        put("diamond_shovel", 130);
        put("diamond_helmet", 170);
        put("diamond_chestplate", 270);
        put("diamond_leggings", 235);
        put("diamond_boots", 160);

        // Netherite & Special Combat Gear ($280 - $440)
        put("netherite_sword", 340);
        put("netherite_axe", 360);
        put("netherite_pickaxe", 310);
        put("netherite_helmet", 300);
        put("netherite_chestplate", 420);
        put("netherite_leggings", 380);
        put("netherite_boots", 280);
        put("trident", 290);
        put("totem_of_undying", 360);

        // Consumables / Magic / Valuables
        put("ender_pearl", 65);
        put("golden_apple", 120);
        put("enchanted_golden_apple", 380);
        put("potion", 75);
        put("splash_potion", 95);
        put("lingering_potion", 110);
        put("cooked_beef", 12);
        put("cooked_porkchop", 12);
        put("bread", 8);
        put("cake", 45);
        put("pumpkin_pie", 18);
        put("golden_carrot", 28);
        put("cookie", 6);
        put("shears", 35);
        put("firework_rocket", 18);
        put("spyglass", 55);
        put("gold_ingot", 45);
        put("gold_block", 360);
        put("emerald", 60);
        put("emerald_block", 480);
        put("diamond", 95);
        put("diamond_block", 650);
        put("iron_ingot", 22);
        put("iron_block", 180);
        put("netherite_ingot", 240);
        put("amethyst_shard", 18);
        put("enchanted_book", 120);
        put("experience_bottle", 25);

        // HWG Firearms & Munitions
        putMod("hwg:pistol", 110);
        putMod("hwg:silvergun", 145);
        putMod("hwg:spistol", 155);
        putMod("hwg:luger", 130);
        putMod("hwg:smg", 175);
        putMod("hwg:tommy_gun", 195);
        putMod("hwg:shotgun", 210);
        putMod("hwg:hellhorse_revolver", 220);
        putMod("hwg:ak47", 260);
        putMod("hwg:sniper_rifle", 310);
        putMod("hwg:golden_gun", 350);
        putMod("hwg:flamethrower", 330);
        putMod("hwg:nostromo_flamethrower", 360);
        putMod("hwg:rocketlauncher", 420);
        putMod("hwg:grenade_launcher", 340);
        putMod("hwg:minigun", 450);
        putMod("hwg:flare_gun", 95);
        putMod("hwg:shellhorse_revolver", 250);
        putMod("hwg:sniper_rifle_scoped", 350);
        putMod("hwg:brimstone_gun", 380);
        putMod("hwg:balrog_gun", 390);
        putMod("hwg:meanie_gun_1", 290);
        putMod("hwg:meanie_gun_2", 310);
        putMod("hwg:bullets", 8);
        putMod("hwg:silver_bullet", 12);
        putMod("hwg:shotgun_shell", 14);
        putMod("hwg:sniper_round", 18);
        putMod("hwg:rocket", 45);
        for (String col : new String[]{"red","blue","green","yellow","purple","cyan","orange","white","black","brown","gray","lightblue","lightgray","lime","magenta","pink"}) {
            putMod("hwg:" + col + "_flare", 10);
        }
        putMod("hwg:grenade_smoke", 45);
        putMod("hwg:grenade_stun", 65);
        putMod("hwg:grenade_frag", 75);
        putMod("hwg:grenade_emp", 85);
        putMod("hwg:grenade_napalm", 95);
    }

    private static void put(String path, int val) {
        BASE_VALUES.put("minecraft:" + path, val);
    }

    private static void putMod(String fullId, int val) {
        BASE_VALUES.put(fullId, val);
    }

    /**
     * Returns single-item pawn value (0 if non-sellable mod/control item).
     */
    public static int getSinglePawnValue(class_1799 stack) {
        if (stack == null || stack.method_7960()) return 0;
        class_1792 item = stack.method_7909();
        if (item == SwBridge.HOST_TABLET || item == SwBridge.LOT_WAND || SwItems.getCashValue(item) > 0) {
            return 0;
        }
        class_2960 id = class_7923.field_41178.method_10221(item);
        String key = id != null ? id.toString() : "";
        Integer base = BASE_VALUES.get(key);
        if (base == null) {
            // Reasonable fallback for unrecognized weapons/armor/tools
            if (item instanceof class_1829 || item instanceof class_1831 || item instanceof class_1739
                    || item instanceof class_1753 || item instanceof class_1764) {
                base = 55;
            } else if (item instanceof class_1812) {
                base = 75;
            } else if (item instanceof class_1747) {
                base = 6;
            } else {
                base = 10;
            }
        }

        double val = base;
        // Durability scaling for damageable items (heavily broken items pay 35%..100%)
        if (stack.method_7963() && stack.method_7936() > 0) {
            double ratio = Math.max(0.0, 1.0 - (double) stack.method_7919() / (double) stack.method_7936());
            val *= (0.35 + 0.65 * ratio);
        }

        // Enchantment bonus (+22% per total enchantment level, capped)
        Map<class_1887, Integer> enchs = class_1890.method_8222(stack);
        if (enchs != null && !enchs.isEmpty()) {
            int totalLvl = 0;
            for (int lvl : enchs.values()) totalLvl += Math.max(1, lvl);
            val *= (1.0 + Math.min(2.0, totalLvl * 0.22));
        }

        return Math.max(1, (int) Math.round(val));
    }

    public static int getStackPawnValue(class_1799 stack) {
        if (stack == null || stack.method_7960()) return 0;
        return getSinglePawnValue(stack) * stack.method_7947();
    }

    public static int getTotalInventoryPawnValue(class_3222 player) {
        int sum = 0;
        var inv = player.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            sum += getStackPawnValue(inv.method_5438(i));
        }
        return sum;
    }
}

package com.requlogia.kitpreview.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class Materials {
    private static final Method MATERIAL_IS_AIR = findMethod(Material.class, "isAir");
    private static final Method MATERIAL_IS_ITEM = findMethod(Material.class, "isItem");
    private static final Method MATERIAL_IS_LEGACY = findMethod(Material.class, "isLegacy");
    private static final Method MAIN_HAND = findMethod(PlayerInventory.class, "getItemInMainHand");
    private static final Map<String, LegacySpec> LEGACY_ALIASES = legacyAliases();

    private Materials() {
    }

    public static boolean isAir(ItemStack item) {
        return item == null || isAir(item.getType());
    }

    public static boolean isAir(Material material) {
        if (material == null) {
            return true;
        }
        if (MATERIAL_IS_AIR != null) {
            try {
                return Boolean.TRUE.equals(MATERIAL_IS_AIR.invoke(material));
            } catch (ReflectiveOperationException ignored) {
                // Fall back to name checks when reflection cannot run.
            }
        }
        if (material == Material.AIR) {
            return true;
        }
        String name = material.name();
        return "CAVE_AIR".equals(name) || "VOID_AIR".equals(name);
    }

    static boolean isUsable(Material material, boolean allowAir) {
        if (material == null) {
            return false;
        }
        if (MATERIAL_IS_LEGACY != null) {
            try {
                if (Boolean.TRUE.equals(MATERIAL_IS_LEGACY.invoke(material))) {
                    return false;
                }
            } catch (ReflectiveOperationException ignored) {
                // Continue with remaining checks.
            }
        }
        if (MATERIAL_IS_ITEM != null) {
            try {
                if (Boolean.TRUE.equals(MATERIAL_IS_ITEM.invoke(material))) {
                    return true;
                }
                return allowAir && isAir(material);
            } catch (ReflectiveOperationException ignored) {
                // Fall back to non-air check on older servers.
            }
        }
        return allowAir || !isAir(material);
    }

    static ItemStack resolveConfigured(String name, ItemStack fallback, boolean allowAir) {
        if (name == null) {
            return fallback.clone();
        }
        Material direct = Material.matchMaterial(name);
        if (isUsable(direct, allowAir)) {
            return new ItemStack(direct);
        }
        ItemStack aliased = resolveAlias(name);
        if (aliased != null && isUsable(aliased.getType(), allowAir)) {
            return aliased;
        }
        return fallback.clone();
    }

    public static ItemStack stack(String... names) {
        for (String name : names) {
            Material direct = Material.matchMaterial(name);
            if (isUsable(direct, false)) {
                return new ItemStack(direct);
            }
            ItemStack aliased = resolveAlias(name);
            if (aliased != null && isUsable(aliased.getType(), false)) {
                return aliased;
            }
        }
        return new ItemStack(Material.STONE);
    }

    @SuppressWarnings("deprecation")
    static ItemStack heldItem(Player player) {
        PlayerInventory inventory = player.getInventory();
        if (MAIN_HAND != null) {
            try {
                ItemStack item = (ItemStack) MAIN_HAND.invoke(inventory);
                return item == null ? new ItemStack(Material.AIR) : item;
            } catch (ReflectiveOperationException ignored) {
                // Fall back to pre-1.9 getItemInHand.
            }
        }
        ItemStack legacy = inventory.getItemInHand();
        return legacy == null ? new ItemStack(Material.AIR) : legacy;
    }

    @SuppressWarnings("deprecation")
    private static ItemStack resolveAlias(String name) {
        LegacySpec spec = LEGACY_ALIASES.get(name.toUpperCase(Locale.ROOT));
        if (spec == null) {
            return null;
        }
        Material material = Material.matchMaterial(spec.material);
        if (material == null) {
            return null;
        }
        return spec.durability == 0 ? new ItemStack(material) : new ItemStack(material, 1, spec.durability);
    }

    private static Map<String, LegacySpec> legacyAliases() {
        Map<String, LegacySpec> map = new HashMap<>();
        map.put("GRAY_STAINED_GLASS_PANE", new LegacySpec("STAINED_GLASS_PANE", (short) 7));
        map.put("WRITABLE_BOOK", new LegacySpec("BOOK_AND_QUILL", (short) 0));
        map.put("LIME_DYE", new LegacySpec("INK_SACK", (short) 10));
        map.put("GRAY_DYE", new LegacySpec("INK_SACK", (short) 8));
        map.put("RED_DYE", new LegacySpec("INK_SACK", (short) 1));
        map.put("ROSE_RED", new LegacySpec("INK_SACK", (short) 1));
        map.put("ENDER_EYE", new LegacySpec("EYE_OF_ENDER", (short) 0));
        map.put("SPYGLASS", new LegacySpec("EYE_OF_ENDER", (short) 0));
        return map;
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static final class LegacySpec {
        private final String material;
        private final short durability;

        private LegacySpec(String material, short durability) {
            this.material = material;
            this.durability = durability;
        }
    }
}

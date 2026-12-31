package com.valhala.craft.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Requisitos que desbloquean un craft.
 *
 * <p>No se consume nada: solo se comprueba que el jugador cumpla las
 * condiciones. El dinero y el nivel se miran, pero no se quitan; los ítems se
 * comprueban, pero no se entregan.</p>
 *
 * <pre>
 * requirements:
 *   money: 500       # debe TENER ese saldo
 *   level: 10        # debe TENER ese nivel
 *   permission: valhalacraft.craft.espada
 *   mission: minero  # debe tener la misión completada
 *   items:
 *     - material: DIAMOND
 *       amount: 5    # debe llevar 5 diamantes
 * </pre>
 */
public class CraftRequirements {

    private double money;
    private int level;
    private String permission;
    private String mission;
    private final List<RequiredItem> items = new ArrayList<>();
    /** Ítems que se consumen (entregan) al completar el craft, no solo se comprueban. */
    private List<RequiredItem> consumableItems = new ArrayList<>();
    /** Permiso que otorga descuento en el coste del craft. */
    private String discountPermission;
    /** Porcentaje de descuento (0-100) si se cumple el permiso de descuento. */
    private int discountPercentage;

    // --- Carga / guardado ---

    public static CraftRequirements load(Object raw) {
        CraftRequirements requirements = new CraftRequirements();
        if (!(raw instanceof Map<?, ?> map)) {
            return requirements;
        }

        requirements.money = asDouble(map.get("money"), 0);
        requirements.level = (int) asDouble(map.get("level"), 0);

        Object permission = map.get("permission");
        if (permission != null && !String.valueOf(permission).isBlank()) {
            requirements.permission = String.valueOf(permission).trim();
        }
        Object mission = map.get("mission");
        if (mission != null && !String.valueOf(mission).isBlank()) {
            requirements.mission = String.valueOf(mission).trim();
        }

        Object rawItems = map.get("items");
        if (rawItems instanceof List<?> list) {
            for (Object entry : list) {
                RequiredItem item = RequiredItem.load(entry);
                if (item != null) {
                    requirements.items.add(item);
                }
            }
        }
        Object rawConsumable = map.get("consumable-items");
        if (rawConsumable instanceof List<?> list) {
            for (Object entry : list) {
                RequiredItem item = RequiredItem.load(entry);
                if (item != null) {
                    requirements.consumableItems.add(item);
                }
            }
        }
        Object discountPerm = map.get("discount-permission");
        if (discountPerm != null && !String.valueOf(discountPerm).isBlank()) {
            requirements.discountPermission = String.valueOf(discountPerm).trim();
        }
        Object discountPct = map.get("discount-percentage");
        if (discountPct != null) {
            requirements.discountPercentage = Math.max(0, Math.min(100,
                    (int) asDouble(discountPct, 0)));
        }
        return requirements;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        if (money > 0) {
            map.put("money", money);
        }
        if (level > 0) {
            map.put("level", level);
        }
        if (permission != null && !permission.isBlank()) {
            map.put("permission", permission);
        }
        if (mission != null && !mission.isBlank()) {
            map.put("mission", mission);
        }
        if (!items.isEmpty()) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (RequiredItem item : items) {
                list.add(item.toMap());
            }
            map.put("items", list);
        }
        if (!consumableItems.isEmpty()) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (RequiredItem item : consumableItems) {
                list.add(item.toMap());
            }
            map.put("consumable-items", list);
        }
        if (discountPermission != null && !discountPermission.isBlank()) {
            map.put("discount-permission", discountPermission);
        }
        if (discountPercentage > 0) {
            map.put("discount-percentage", discountPercentage);
        }
        return map;
    }

    public CraftRequirements copy() {
        CraftRequirements copy = new CraftRequirements();
        copy.money = money;
        copy.level = level;
        copy.permission = permission;
        copy.mission = mission;
        for (RequiredItem item : items) {
            copy.items.add(item.copy());
        }
        for (RequiredItem item : consumableItems) {
            copy.consumableItems.add(item.copy());
        }
        copy.discountPermission = discountPermission;
        copy.discountPercentage = discountPercentage;
        return copy;
    }

    public boolean isEmpty() {
        return money <= 0 && level <= 0
                && (permission == null || permission.isBlank())
                && (mission == null || mission.isBlank())
                && items.isEmpty()
                && consumableItems.isEmpty();
    }

    // --- Getters y setters ---

    public double getMoney() {
        return money;
    }

    public void setMoney(double money) {
        this.money = Math.max(0, money);
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = Math.max(0, level);
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = permission == null || permission.isBlank() ? null : permission.trim();
    }

    public String getMission() {
        return mission;
    }

    public void setMission(String mission) {
        this.mission = mission == null || mission.isBlank() ? null : mission.trim();
    }

    public List<RequiredItem> getItems() {
        return items;
    }

    public List<RequiredItem> getConsumableItems() {
        return consumableItems;
    }

    public void setConsumableItems(List<RequiredItem> consumableItems) {
        this.consumableItems = consumableItems == null ? new ArrayList<>() : new ArrayList<>(consumableItems);
    }

    public String getDiscountPermission() {
        return discountPermission;
    }

    public void setDiscountPermission(String discountPermission) {
        this.discountPermission = discountPermission == null || discountPermission.isBlank()
                ? null : discountPermission.trim();
    }

    public int getDiscountPercentage() {
        return discountPercentage;
    }

    public void setDiscountPercentage(int discountPercentage) {
        this.discountPercentage = Math.max(0, Math.min(100, discountPercentage));
    }

    // --- Utilidades ---

    private static double asDouble(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value).replace(',', '.'));
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Ítem que el jugador debe llevar (sin entregarlo) para desbloquear el craft. */
    public static class RequiredItem {
        private String material = "STONE";
        private int amount = 1;

        public RequiredItem() {
        }

        public RequiredItem(String material, int amount) {
            this.material = material;
            this.amount = Math.max(1, Math.min(64, amount));
        }

        static RequiredItem load(Object raw) {
            if (raw instanceof Map<?, ?> map) {
                RequiredItem item = new RequiredItem();
                Object material = map.get("material");
                if (material != null) {
                    item.material = String.valueOf(material);
                }
                item.amount = Math.max(1, Math.min(64, (int) asDouble(map.get("amount"), 1)));
                return item;
            }
            if (raw != null) {
                // Formato corto: DIAMOND:5
                String value = String.valueOf(raw).trim();
                int colon = value.lastIndexOf(':');
                RequiredItem item = new RequiredItem();
                if (colon > 0) {
                    item.material = value.substring(0, colon).trim();
                    try {
                        item.amount = Math.max(1, Math.min(64,
                                Integer.parseInt(value.substring(colon + 1).trim())));
                    } catch (NumberFormatException ignored) {
                        item.amount = 1;
                    }
                } else {
                    item.material = value;
                }
                return item;
            }
            return null;
        }

        Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("material", material);
            map.put("amount", amount);
            return map;
        }

        public RequiredItem copy() {
            return new RequiredItem(material, amount);
        }

        public String getMaterial() {
            return material;
        }

        public void setMaterial(String material) {
            this.material = material;
        }

        public int getAmount() {
            return amount;
        }

        public void setAmount(int amount) {
            this.amount = Math.max(1, Math.min(64, amount));
        }
    }
}

package com.pmi.fatture.config;

public enum AppRole {
    ADMIN,
    OPERATORE;

    public static AppRole current() {
        String value = AppConfig.get("app.role", "ADMIN").trim().toUpperCase();
        try {
            return AppRole.valueOf(value);
        } catch (IllegalArgumentException e) {
            return ADMIN;
        }
    }

    public boolean canManageSettings() {
        return this == ADMIN;
    }

    public boolean canManageDatabase() {
        return this == ADMIN;
    }

    public boolean canDeleteMasters() {
        return this == ADMIN;
    }

    public boolean canRebuildInventory() {
        return this == ADMIN;
    }

    /** Endpoint API che richiedono privilegi amministrativi. */
    public boolean canAccessApiAdmin() {
        return this == ADMIN;
    }
}

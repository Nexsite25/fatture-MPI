package com.pmi.fatture.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppRoleTest {

    @Test
    void adminHasPrivilegedActions() {
        assertTrue(AppRole.ADMIN.canManageDatabase());
        assertTrue(AppRole.ADMIN.canManageSettings());
        assertTrue(AppRole.ADMIN.canDeleteMasters());
        assertTrue(AppRole.ADMIN.canRebuildInventory());
        assertTrue(AppRole.ADMIN.canAccessApiAdmin());
    }

    @Test
    void operatoreIsRestricted() {
        assertFalse(AppRole.OPERATORE.canManageDatabase());
        assertFalse(AppRole.OPERATORE.canManageSettings());
        assertFalse(AppRole.OPERATORE.canDeleteMasters());
        assertFalse(AppRole.OPERATORE.canRebuildInventory());
        assertFalse(AppRole.OPERATORE.canAccessApiAdmin());
    }
}

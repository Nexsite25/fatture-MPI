package com.pmi.fatture.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ManualSyncPolicyTest {
    @Test
    fun transfersNewRecordsFromEitherSide() {
        assertEquals(
            SyncAction.LOCAL_TO_CLOUD,
            ManualSyncPolicy.action("local", null, null, null)
        )
        assertEquals(
            SyncAction.CLOUD_TO_LOCAL,
            ManualSyncPolicy.action(null, "cloud", null, null)
        )
    }

    @Test
    fun requiresAChoiceForDifferentRecordsWithoutBaseline() {
        assertEquals(
            SyncAction.CONFLICT,
            ManualSyncPolicy.action("local", "cloud", null, null)
        )
    }

    @Test
    fun propagatesSingleSideChangesFromTheLastSuccessfulSync() {
        assertEquals(
            SyncAction.LOCAL_TO_CLOUD,
            ManualSyncPolicy.action("local-v2", "base", "base", "base")
        )
        assertEquals(
            SyncAction.CLOUD_TO_LOCAL,
            ManualSyncPolicy.action("base", "cloud-v2", "base", "base")
        )
    }

    @Test
    fun requiresAChoiceForConcurrentChangesAndDeletion() {
        assertEquals(
            SyncAction.CONFLICT,
            ManualSyncPolicy.action("local-v2", "cloud-v2", "base", "base")
        )
        assertEquals(
            SyncAction.CONFLICT,
            ManualSyncPolicy.action(null, "base", "base", "base")
        )
        assertEquals(
            SyncAction.CONFLICT,
            ManualSyncPolicy.action("base", null, "base", "base")
        )
    }

    @Test
    fun convergedRecordsNeedNoTransfer() {
        assertEquals(
            SyncAction.NO_OP,
            ManualSyncPolicy.action("same", "same", "old", "old")
        )
    }

    @Test
    fun doesNotHideUnresolvedDifferenceStoredInBaseline() {
        assertEquals(
            SyncAction.CONFLICT,
            ManualSyncPolicy.action("local", "cloud", "local", "cloud")
        )
    }
}

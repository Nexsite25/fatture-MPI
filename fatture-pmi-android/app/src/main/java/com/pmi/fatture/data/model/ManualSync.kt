package com.pmi.fatture.data.model

enum class SyncSide {
    LOCAL,
    CLOUD
}

data class SyncItem(
    val key: String,
    val type: String,
    val title: String,
    val localSummary: String?,
    val cloudSummary: String?,
    val localPayload: String?,
    val cloudPayload: String?,
    val conflict: Boolean
)

enum class SyncAction {
    NO_OP,
    LOCAL_TO_CLOUD,
    CLOUD_TO_LOCAL,
    CONFLICT
}

object ManualSyncPolicy {
    fun action(
        localSignature: String?,
        cloudSignature: String?,
        baselineLocalSignature: String?,
        baselineCloudSignature: String?
    ): SyncAction {
        if (localSignature != null && cloudSignature != null && localSignature == cloudSignature) {
            return SyncAction.NO_OP
        }
        if (baselineLocalSignature == null && baselineCloudSignature == null) {
            return when {
                localSignature != null && cloudSignature != null -> SyncAction.CONFLICT
                localSignature != null -> SyncAction.LOCAL_TO_CLOUD
                cloudSignature != null -> SyncAction.CLOUD_TO_LOCAL
                else -> SyncAction.NO_OP
            }
        }

        val localChanged = localSignature != baselineLocalSignature
        val cloudChanged = cloudSignature != baselineCloudSignature
        return when {
            localChanged && cloudChanged -> SyncAction.CONFLICT
            localChanged && localSignature == null -> SyncAction.CONFLICT
            cloudChanged && cloudSignature == null -> SyncAction.CONFLICT
            localChanged -> SyncAction.LOCAL_TO_CLOUD
            cloudChanged -> SyncAction.CLOUD_TO_LOCAL
            localSignature != null && cloudSignature != null -> SyncAction.CONFLICT
            else -> SyncAction.NO_OP
        }
    }
}

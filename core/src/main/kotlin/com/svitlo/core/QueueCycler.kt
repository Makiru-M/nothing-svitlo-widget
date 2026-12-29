package com.svitlo.core

object QueueCycler {
    val ALL_QUEUES: List<String> = listOf(
        "GPV1.1", "GPV1.2",
        "GPV2.1", "GPV2.2",
        "GPV3.1", "GPV3.2",
        "GPV4.1", "GPV4.2",
        "GPV5.1", "GPV5.2",
        "GPV6.1", "GPV6.2",
    )

    fun normalizeQueue(queueKey: String?): String =
        if (queueKey != null && queueKey in ALL_QUEUES) queueKey else ALL_QUEUES.first()

    fun nextQueue(current: String): String {
        val normalized = normalizeQueue(current)
        val index = ALL_QUEUES.indexOf(normalized)
        return ALL_QUEUES[(index + 1) % ALL_QUEUES.size]
    }

    fun formatBadge(queueKey: String): String {
        val normalized = normalizeQueue(queueKey)
        return "Q ${normalized.removePrefix("GPV")}"
    }
}

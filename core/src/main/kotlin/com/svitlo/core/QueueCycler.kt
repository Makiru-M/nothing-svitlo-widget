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

    private val QUEUE_REGEX = Regex("""^GPV(\d+)(?:\.(\d+))?$""")

    fun sortQueues(queues: Collection<String>): List<String> =
        queues.sortedWith(
            compareBy(
                { key -> QUEUE_REGEX.matchEntire(key)?.groupValues?.get(1)?.toIntOrNull() ?: Int.MAX_VALUE },
                { key -> QUEUE_REGEX.matchEntire(key)?.groupValues?.get(2)?.toIntOrNull() ?: 0 },
                { key -> key },
            ),
        )

    fun normalizeQueue(
        queueKey: String?,
        availableQueues: List<String> = ALL_QUEUES,
    ): String {
        val pool = if (availableQueues.isNotEmpty()) availableQueues else ALL_QUEUES
        return if (queueKey != null && queueKey in pool) queueKey else pool.first()
    }

    fun nextQueue(
        current: String,
        availableQueues: List<String> = ALL_QUEUES,
    ): String {
        val pool = if (availableQueues.isNotEmpty()) availableQueues else ALL_QUEUES
        val normalized = normalizeQueue(current, pool)
        val index = pool.indexOf(normalized)
        return pool[(index + 1) % pool.size]
    }

    fun formatBadge(queueKey: String): String {
        val match = QUEUE_REGEX.matchEntire(queueKey)
        return if (match != null) {
            "Q ${queueKey.removePrefix("GPV")}"
        } else {
            "Q 1.1"
        }
    }
}

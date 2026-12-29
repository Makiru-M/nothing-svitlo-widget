package com.svitlo.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QueueCyclerTest {

    @Test
    fun `contains all 12 Chernihivoblenergo subqueues in order`() {
        assertEquals(
            listOf(
                "GPV1.1", "GPV1.2",
                "GPV2.1", "GPV2.2",
                "GPV3.1", "GPV3.2",
                "GPV4.1", "GPV4.2",
                "GPV5.1", "GPV5.2",
                "GPV6.1", "GPV6.2",
            ),
            QueueCycler.ALL_QUEUES,
        )
    }

    @Test
    fun `cycles sequentially and wraps from GPV6_2 to GPV1_1`() {
        assertEquals("GPV1.2", QueueCycler.nextQueue("GPV1.1"))
        assertEquals("GPV2.1", QueueCycler.nextQueue("GPV1.2"))
        assertEquals("GPV1.1", QueueCycler.nextQueue("GPV6.2"))
    }

    @Test
    fun `normalizes null or unknown queue to GPV1_1`() {
        assertEquals("GPV1.1", QueueCycler.normalizeQueue(null))
        assertEquals("GPV1.1", QueueCycler.normalizeQueue("GPV9.9"))
        assertEquals("GPV3.2", QueueCycler.normalizeQueue("GPV3.2"))
    }

    @Test
    fun `formats queue badge as Q X_X`() {
        assertEquals("Q 2.1", QueueCycler.formatBadge("GPV2.1"))
        assertEquals("Q 12", QueueCycler.formatBadge("GPV12"))
        assertEquals("Q 18.1", QueueCycler.formatBadge("GPV18.1"))
        assertEquals("Q 1.1", QueueCycler.formatBadge("invalid"))
    }

    @Test
    fun `sorts dynamic queues numerically`() {
        assertEquals(
            listOf("GPV1.1", "GPV2.1", "GPV10.1"),
            QueueCycler.sortQueues(listOf("GPV10.1", "GPV2.1", "GPV1.1")),
        )
        assertEquals(
            listOf("GPV1", "GPV2", "GPV12"),
            QueueCycler.sortQueues(listOf("GPV12", "GPV2", "GPV1")),
        )
    }
}

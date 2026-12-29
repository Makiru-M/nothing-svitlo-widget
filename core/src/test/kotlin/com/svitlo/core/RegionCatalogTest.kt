package com.svitlo.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RegionCatalogTest {

    @Test
    fun `contains 21 unique regions with valid raw GitHub HTTPS URLs`() {
        val regions = RegionCatalog.ALL_REGIONS
        assertEquals(21, regions.size)
        assertEquals(21, regions.map { it.id }.toSet().size)
        assertTrue(regions.all { it.dataUrl.startsWith("https://raw.githubusercontent.com/") && it.dataUrl.endsWith(".json") })
    }

    @Test
    fun `defaults to Chernihiv when id is null or unknown`() {
        assertEquals("chernihiv", RegionCatalog.findById(null).id)
        assertEquals("chernihiv", RegionCatalog.findById("unknown").id)
        assertEquals("kyiv", RegionCatalog.findById("kyiv").id)
    }

    @Test
    fun `cycles across regions and wraps around`() {
        val first = RegionCatalog.ALL_REGIONS.first()
        val second = RegionCatalog.ALL_REGIONS[1]
        val last = RegionCatalog.ALL_REGIONS.last()

        assertEquals(second, RegionCatalog.nextRegion(first.id))
        assertEquals(first, RegionCatalog.nextRegion(last.id))
    }
}

package com.svitlo.core

data class RegionInfo(
    val id: String,
    val name: String,
    val shortCode: String,
    val dataUrl: String,
)

object RegionCatalog {
    const val DEFAULT_REGION_ID = "chernihiv"

    private const val OE_BASE =
        "https://raw.githubusercontent.com/yaroslav2901/OE_OUTAGE_DATA/main/data/"
    private const val BASKERVILLE_BASE =
        "https://raw.githubusercontent.com/Baskerville42/outage-data-ua/main/data/"

    val ALL_REGIONS: List<RegionInfo> = listOf(
        RegionInfo("chernihiv", "Chernihiv", "CN", "${OE_BASE}Chernihivoblenergo.json"),
        RegionInfo("cherkasy", "Cherkasy", "CK", "${OE_BASE}Cherkasyoblenergo.json"),
        RegionInfo("chernivtsi", "Chernivtsi", "CV", "${BASKERVILLE_BASE}chernivtsi.json"),
        RegionInfo("dnipro", "Dnipro", "DP", "${BASKERVILLE_BASE}dnipro.json"),
        RegionInfo("ivano-frankivsk", "Ivano-Frankivsk", "IF", "${OE_BASE}Prykarpattiaoblenerho.json"),
        RegionInfo("kharkiv", "Kharkiv", "KH", "${OE_BASE}Kharkivoblenerho.json"),
        RegionInfo("khmelnytskyi", "Khmelnytskyi", "KM", "${OE_BASE}Khmelnytskoblenerho.json"),
        RegionInfo("kirovohrad", "Kirovohrad", "KG", "${BASKERVILLE_BASE}kirovohrad.json"),
        RegionInfo("kyiv", "Kyiv", "KV", "${BASKERVILLE_BASE}kyiv.json"),
        RegionInfo("kyiv-region", "Kyiv Region", "KR", "${BASKERVILLE_BASE}kyiv-region.json"),
        RegionInfo("lviv", "Lviv", "LV", "${OE_BASE}Lvivoblenerho.json"),
        RegionInfo("mykolaiv", "Mykolaiv", "MK", "${BASKERVILLE_BASE}mykolaiv.json"),
        RegionInfo("odesa", "Odesa", "OD", "${BASKERVILLE_BASE}odesa.json"),
        RegionInfo("poltava", "Poltava", "PL", "${OE_BASE}Poltavaoblenergo.json"),
        RegionInfo("rivne", "Rivne", "RV", "${OE_BASE}Rivneoblenergo.json"),
        RegionInfo("sumy", "Sumy", "SM", "${BASKERVILLE_BASE}sumy.json"),
        RegionInfo("ternopil", "Ternopil", "TE", "${OE_BASE}Ternopiloblenerho.json"),
        RegionInfo("volyn", "Volyn", "VL", "${BASKERVILLE_BASE}volyn.json"),
        RegionInfo("zakarpattia", "Zakarpattia", "ZK", "${OE_BASE}Zakarpattiaoblenerho.json"),
        RegionInfo("zaporizhzhia", "Zaporizhzhia", "ZP", "${OE_BASE}Zaporizhzhiaoblenergo.json"),
        RegionInfo("zhytomyr", "Zhytomyr", "ZT", "${OE_BASE}Zhytomyroblenergo.json"),
    )

    fun findById(id: String?): RegionInfo =
        ALL_REGIONS.firstOrNull { it.id == id }
            ?: ALL_REGIONS.first { it.id == DEFAULT_REGION_ID }

    fun nextRegion(currentId: String?): RegionInfo {
        val current = findById(currentId)
        val idx = ALL_REGIONS.indexOf(current)
        return ALL_REGIONS[(idx + 1) % ALL_REGIONS.size]
    }
}

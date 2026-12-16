package com.example.udukaart

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface StreetRepository {
    fun streets(cityName: String): Flow<List<Street>>
}

class FakeStreetRepository : StreetRepository {

    override fun streets(cityName: String): Flow<List<Street>> {
        val streets = when (cityName.lowercase()) {
            "tartu" -> listOf(
                Street("Riia tänav", 1L, true),
                Street("Rüütli tänav", 2L, true),
                Street("Võru tänav", 3L, false),
                Street("Küüni tänav", 4L, false),
                Street("Narva maantee", 5L, false)
            )

            "tallinn" -> listOf(
                Street("Viru tänav", 6L, true),
                Street("Pikk tänav", 7L, false),
                Street("Tartu maantee", 8L, false)
            )

            "pärnu" -> listOf(
                Street("Rüütli tänav", 9L, true),
                Street("Kuninga tänav", 10L, false),
                Street("Ranna puiestee", 11L, false)
            )

            "narva" -> listOf(
                Street("Tallinna maantee", 12L, true),
                Street("Puškini tänav", 13L, false),
                Street("Kreenholmi tänav", 14L, false)
            )

            else -> emptyList()
        }

        return flowOf(streets)
    }
}
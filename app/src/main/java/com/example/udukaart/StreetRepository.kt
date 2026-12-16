package com.example.udukaart

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface StreetRepository {
    fun streets(cityName: String): Flow<List<Street>>
}

class FakeStreetRepository : StreetRepository {

    override fun streets(cityName: String): Flow<List<Street>> {
        val streets = if (cityName.equals("Tartu", ignoreCase = true)) {
            listOf(
                Street("Riia tänav", 1L, true),
                Street("Rüütli tänav", 2L, true),
                Street("Võru tänav", 3L, false),
                Street("Küüni tänav", 4L, false),
                Street("Narva maantee", 5L, false)
            )
        } else {
            emptyList()
        }

        return flowOf(streets)
    }
}
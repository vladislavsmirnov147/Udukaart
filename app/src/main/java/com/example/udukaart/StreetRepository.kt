package com.example.udukaart

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first

interface StreetRepository {
    fun streets(cityName: String): Flow<List<Street>>
    suspend fun streetById(id: Long): Street?
}

class FakeStreetRepository : StreetRepository {

    override fun streets(cityName: String): Flow<List<Street>> {
        val streets = when (cityName.lowercase()) {
            "tartu" -> listOf(
                Street("Riia tänav", 1L, true),
                Street("Küüni", 2L, true),
                Street("Võru tänav", 3L, false),
                Street("Rüütli tänav", 4L, false),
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

    override suspend fun streetById(id: Long): Street? {
        val cities = listOf("Tartu", "Tallinn", "Pärnu", "Narva")

        for (city in cities) {
            val street = streets(city).first()
                .find { it.id == id }

            if (street != null) {
                return street
            }
        }

        return null
    }
}

class EmptyStreetRepository : StreetRepository {

    override fun streets(cityName: String): Flow<List<Street>> {
        return flowOf(emptyList())
    }

    override suspend fun streetById(id: Long): Street? {
        return null
    }
}

class FailingStreetRepository : StreetRepository {

    override fun streets(cityName: String): Flow<List<Street>> {
        throw IllegalStateException("Tänavate laadimine ebaõnnestus.")
    }

    override suspend fun streetById(id: Long): Street? {
        throw IllegalStateException("Tänava laadimine ebaõnnestus.")
    }
}
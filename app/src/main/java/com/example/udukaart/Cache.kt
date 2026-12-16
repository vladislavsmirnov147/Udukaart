package com.example.udukaart

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex

const val CACHE_MAX_AGE_MS = 24 * 60 * 60 * 1000L

fun needsRefresh(
    refreshedAt: Long?,
    now: Long = System.currentTimeMillis()
): Boolean {
    return refreshedAt == null ||
            now - refreshedAt >= CACHE_MAX_AGE_MS
}

sealed interface RefreshState {

    data object Idle : RefreshState

    data object Refreshing : RefreshState

    data object Ready : RefreshState

    data class Failed(
        val message: Int
    ) : RefreshState
}

class CacheRepository(
    private val database: UdukaartDatabase,
    private val api: PreviewApi
) {

    private val networkDao = database.networkDao()
    private val downloadDao = database.cityDownloadDao()

    private val locks = DOWNLOAD_CITY_IDS.values.associateWith {
        Mutex()
    }

    private val states = DOWNLOAD_CITY_IDS.values.associateWith {
        MutableStateFlow<RefreshState>(RefreshState.Idle)
    }

    fun city(cityId: Long) =
        networkDao.observeCity(cityId)

    fun streetCount(cityId: Long) =
        downloadDao.streetCount(cityId)

    fun streets(cityId: Long) =
        downloadDao.streets(cityId)

    fun refreshState(cityId: Long) =
        states.getValue(cityId).asStateFlow()

    fun observe(
        cityId: Long,
        scope: CoroutineScope
    ) = streets(cityId).also {
        scope.launch {
            refreshIfNeeded(cityId)
        }
    }

    suspend fun refreshIfNeeded(cityId: Long) {
        val lock = locks.getValue(cityId)

        if (!lock.tryLock()) return

        val state = states.getValue(cityId)

        try {
            val cityName = DOWNLOAD_CITY_IDS.entries
                .first { it.value == cityId }.key

            val tiles = tilesOf(
                DOWNLOAD_BOXES.getValue(cityName)
            )

            val saved = downloadDao.savedTiles(cityId)

            if (!tiles.indices.all { it in saved }) return

            val city = networkDao.allCities()
                .find { it.id == cityId }

            if (!needsRefresh(city?.refreshedAtMillis)) return

            state.value = RefreshState.Refreshing

            val streets = mutableSetOf<String>()

            for (tile in tiles) {
                val result = safeCall {
                    api.interpreter(previewQuery(tile))
                }

                when (result) {
                    is NetworkResult.Success -> {
                        streets.addAll(
                            result.data.elements
                                .mapNotNull { it.tags["name"] }
                                .filter { it.isNotBlank() }
                        )
                    }

                    is NetworkResult.HttpError,
                    NetworkResult.ConnectionError,
                    NetworkResult.Timeout,
                    NetworkResult.ParseError,
                    is NetworkResult.UnknownError -> {
                        state.value = RefreshState.Failed(
                            downloadError(result)
                        )
                        return
                    }
                }
            }

            database.withTransaction {
                networkDao.ensureCity(
                    CityEntity(cityId, cityName)
                )

                downloadDao.clearStreets(cityId)

                downloadDao.insertStreets(
                    streets.map {
                        DownloadedStreet(cityId, it)
                    }
                )

                tiles.indices.forEach {
                    downloadDao.insertTile(
                        DownloadedTile(cityId, it)
                    )
                }

                networkDao.updateRefreshTime(
                    cityId,
                    System.currentTimeMillis()
                )
            }

            state.value = RefreshState.Ready

        } catch (e: CancellationException) {
            state.value = RefreshState.Idle
            throw e

        } catch (e: Exception) {
            state.value = RefreshState.Failed(
                R.string.download_unknown
            )

        } finally {
            lock.unlock()
        }
    }

    suspend fun refreshAll() = supervisorScope {
        downloadDao.downloadedCityIds()
            .filter { it in DOWNLOAD_CITY_IDS.values }
            .map { cityId ->
                async {
                    refreshIfNeeded(cityId)
                }
            }.awaitAll()
    }
}
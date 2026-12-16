package com.example.udukaart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CityDownloadState {

    data object Idle : CityDownloadState

    data class Loading(
        val saved: Int,
        val total: Int
    ) : CityDownloadState

    data class Failed(
        val message: Int
    ) : CityDownloadState

    data object Ready : CityDownloadState
}

fun downloadError(result: NetworkResult<*>): Int =
    when (result) {
        is NetworkResult.Success ->
            R.string.download_ready

        NetworkResult.ConnectionError ->
            R.string.download_connection

        NetworkResult.Timeout ->
            R.string.download_timeout

        NetworkResult.ParseError ->
            R.string.download_parse

        is NetworkResult.UnknownError ->
            R.string.download_unknown

        is NetworkResult.HttpError -> when {
            result.code == 429 ->
                R.string.download_busy

            result.code in 500..599 ->
                R.string.download_server

            else ->
                R.string.download_request
        }
    }

val DOWNLOAD_BOXES = PREVIEW_BOXES + mapOf(
    "Tartu" to BoundingBox(
        58.32, 58.43, 26.65, 26.80
    ),
    "Pärnu" to BoundingBox(
        58.33, 58.43, 24.43, 24.60
    )
)

val DOWNLOAD_CITY_IDS = mapOf(
    "Tartu" to 1L,
    "Tallinn" to 2L,
    "Pärnu" to 3L,
    "Narva" to 4L
)

class CityRepository(
    private val database: UdukaartDatabase,
    private val api: PreviewApi
) {

    private val dao = database.cityDownloadDao()

    fun streetCount(city: String) =
        dao.streetCount(
            DOWNLOAD_CITY_IDS.getValue(city)
        )

    suspend fun download(
        city: String,
        onProgress: (Int, Int) -> Unit
    ): NetworkResult<Unit> {
        val cityId = DOWNLOAD_CITY_IDS.getValue(city)
        val tiles = tilesOf(DOWNLOAD_BOXES.getValue(city))
        val saved = dao.savedTiles(cityId).toMutableSet()

        onProgress(saved.size, tiles.size)

        for ((index, tile) in tiles.withIndex()) {
            if (index in saved) continue

            when (val result = safeCall {
                api.interpreter(previewQuery(tile))
            }) {
                is NetworkResult.Success -> {
                    val streets = result.data.elements
                        .mapNotNull { it.tags["name"] }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .map { DownloadedStreet(cityId, it) }

                    database.withTransaction {
                        dao.insertStreets(streets)

                        dao.insertTile(
                            DownloadedTile(cityId, index)
                        )
                    }

                    saved.add(index)
                    onProgress(saved.size, tiles.size)
                }

                is NetworkResult.HttpError ->
                    return NetworkResult.HttpError(result.code)

                NetworkResult.ConnectionError ->
                    return NetworkResult.ConnectionError

                NetworkResult.Timeout ->
                    return NetworkResult.Timeout

                NetworkResult.ParseError ->
                    return NetworkResult.ParseError

                is NetworkResult.UnknownError ->
                    return NetworkResult.UnknownError(
                        result.message
                    )
            }
        }

        return NetworkResult.Success(Unit)
    }
}

class CityDownloadViewModel(
    private val repository: CityRepository,
    private val city: String
) : ViewModel() {

    private val _state =
        MutableStateFlow<CityDownloadState>(
            CityDownloadState.Idle
        )

    val state = _state.asStateFlow()

    val streetCount = repository.streetCount(city)

    private var job: Job? = null

    fun download() {
        if (job?.isCompleted == false) return

        _state.value = CityDownloadState.Loading(0, 0)

        job = viewModelScope.launch {
            try {
                val result = repository.download(city) {
                        saved, total ->
                    _state.value =
                        CityDownloadState.Loading(saved, total)
                }

                _state.value = when (result) {
                    is NetworkResult.Success ->
                        CityDownloadState.Ready

                    is NetworkResult.HttpError ->
                        CityDownloadState.Failed(
                            downloadError(result)
                        )

                    NetworkResult.ConnectionError ->
                        CityDownloadState.Failed(
                            R.string.download_connection
                        )

                    NetworkResult.Timeout ->
                        CityDownloadState.Failed(
                            R.string.download_timeout
                        )

                    NetworkResult.ParseError ->
                        CityDownloadState.Failed(
                            R.string.download_parse
                        )

                    is NetworkResult.UnknownError ->
                        CityDownloadState.Failed(
                            R.string.download_unknown
                        )
                }
            } catch (e: CancellationException) {
                _state.value = CityDownloadState.Idle
                throw e
            } catch (e: Exception) {
                _state.value = CityDownloadState.Failed(
                    R.string.download_unknown
                )
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _state.value = CityDownloadState.Idle
    }
}
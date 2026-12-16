package com.example.udukaart

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SavedPhotoRepository(
    context: Context
) : PhotoRows, AlbumRepository {

    private val preferences =
        context.getSharedPreferences(
            "saved_photos",
            Context.MODE_PRIVATE
        )

    private val gson = Gson()

    private val mutex = Mutex()

    private val records = MutableStateFlow(
        preferences.getString("photos", null)
            ?.let {
                gson.fromJson(
                    it,
                    Array<PhotoEntity>::class.java
                ).toList()
            }
            ?: emptyList()
    )

    private fun save(photos: List<PhotoEntity>) {
        check(
            preferences.edit()
                .putString(
                    "photos",
                    gson.toJson(photos)
                )
                .commit()
        )

        records.value = photos
    }

    override suspend fun insert(
        photo: PhotoEntity
    ): Long = mutex.withLock {
        val id =
            preferences.getLong("next_id", 1L)

        check(id <= Int.MAX_VALUE)

        check(
            preferences.edit()
                .putLong("next_id", id + 1)
                .commit()
        )

        save(
            records.value + photo.copy(id = id)
        )

        id
    }

    override suspend fun photo(
        id: Long
    ): PhotoEntity? = mutex.withLock {
        records.value.firstOrNull {
            it.id == id
        }
    }

    override suspend fun delete(
        id: Long
    ) {
        mutex.withLock {
            save(
                records.value.filterNot {
                    it.id == id
                }
            )
        }
    }

    override fun photos(): Flow<List<PhotoItem>> =
        records.map { photos ->
            photos.sortedByDescending {
                it.takenAtMillis
            }.map {
                PhotoItem(
                    it.id.toInt(),
                    it.fileName
                )
            }
        }
}
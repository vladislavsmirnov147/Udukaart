package com.example.udukaart

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SharedImportSummary(
    val saved: Int,
    val rejected: Int
)

class SharedPhotoImport(
    private val context: Context,
    private val library: PhotoLibrary
) {
    suspend fun importPhotos(
        result: ShareResult.Success
    ): SharedImportSummary =
        withContext(Dispatchers.IO) {
            var saved = 0
            var rejected = 0

            val pickedAt =
                System.currentTimeMillis()

            for (address in result.addresses) {
                try {
                    val uri = Uri.parse(address)

                    val type =
                        context.contentResolver
                            .getType(uri)

                    require(
                        type == "image/jpeg"
                    )

                    library.addPicked(
                        uri,
                        pickedAt
                    )

                    saved++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    rejected++
                }
            }

            SharedImportSummary(
                saved = saved,
                rejected = rejected
            )
        }
}
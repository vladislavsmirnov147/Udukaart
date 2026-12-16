package com.example.udukaart

const val GCM_TAG_BITS = 128

private const val BLOB_VERSION = 1
private const val IV_SIZE = 12

data class SecretBlobParts(
    val iv: ByteArray,
    val payload: ByteArray
)

fun packBlob(
    iv: ByteArray,
    payload: ByteArray
): ByteArray {
    require(iv.size == IV_SIZE)
    require(payload.size >= 16)

    return byteArrayOf(
        BLOB_VERSION.toByte()
    ) + iv + payload
}

fun unpackBlob(
    blob: ByteArray
): SecretBlobParts {
    require(blob.size >= 29)
    require(blob[0].toInt() == BLOB_VERSION)

    return SecretBlobParts(
        iv = blob.copyOfRange(1, 13),
        payload = blob.copyOfRange(13, blob.size)
    )
}
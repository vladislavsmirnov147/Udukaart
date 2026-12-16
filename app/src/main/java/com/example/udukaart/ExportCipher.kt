package com.example.udukaart

import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

fun encryptStream(
    input: InputStream,
    output: OutputStream,
    key: SecretKey
) {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")

    cipher.init(Cipher.ENCRYPT_MODE, key)

    require(cipher.iv.size == IV_BYTES)

    output.write(cipher.iv)

    CipherOutputStream(output, cipher).use { encrypted ->
        input.copyTo(
            encrypted,
            bufferSize = STREAM_BUFFER_BYTES
        )
    }
}

fun decryptStream(
    input: InputStream,
    output: OutputStream,
    key: SecretKey
) {
    val iv = ByteArray(IV_BYTES)

    try {
        DataInputStream(input).readFully(iv)
    } catch (e: EOFException) {
        throw AEADBadTagException(
            "krüptogramm on kärbitud"
        )
    }

    val cipher = Cipher.getInstance("AES/GCM/NoPadding")

    cipher.init(
        Cipher.DECRYPT_MODE,
        key,
        GCMParameterSpec(GCM_TAG_BITS, iv)
    )

    try {
        CipherInputStream(input, cipher).use { decrypted ->
            decrypted.copyTo(
                output,
                bufferSize = STREAM_BUFFER_BYTES
            )
        }
    } catch (e: IOException) {
        throw e.cause as? AEADBadTagException ?: e
    }
}

private const val IV_BYTES = 12

private const val STREAM_BUFFER_BYTES = 8 * 1024
package com.example.udukaart

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val EXPORT_MAGIC = 0x5544554B
private const val EXPORT_VERSION = 1
private const val EXPORT_SALT_SIZE = 16
private const val EXPORT_KEY_BITS = 256

const val EXPORT_ITERATIONS = 600_000

private const val MIN_ITERATIONS = 100_000
private const val MAX_ITERATIONS = 2_000_000

data class PasswordExportHeader(
    val version: Int,
    val iterations: Int,
    val salt: ByteArray
)

class PasswordExportException(
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

fun deriveExportKey(
    password: CharArray,
    salt: ByteArray,
    iterations: Int = EXPORT_ITERATIONS
): SecretKey {
    require(password.isNotEmpty()) {
        "Parool ei tohi olla tühi"
    }

    require(salt.size == EXPORT_SALT_SIZE)

    require(
        iterations in MIN_ITERATIONS..MAX_ITERATIONS
    )

    val spec = PBEKeySpec(
        password,
        salt,
        iterations,
        EXPORT_KEY_BITS
    )

    try {
        val factory = SecretKeyFactory.getInstance(
            "PBKDF2WithHmacSHA256"
        )

        val bytes = factory.generateSecret(spec).encoded

        try {
            return SecretKeySpec(bytes, "AES")
        } finally {
            bytes.fill(0)
        }
    } finally {
        spec.clearPassword()
    }
}

fun readPasswordExportHeader(
    input: InputStream
): PasswordExportHeader {
    try {
        val data = DataInputStream(input)

        val magic = data.readInt()

        if (magic != EXPORT_MAGIC) {
            throw PasswordExportException(
                "Tundmatu failivorming"
            )
        }

        val version = data.readUnsignedByte()

        if (version != EXPORT_VERSION) {
            throw PasswordExportException(
                "Toetamata failiversioon"
            )
        }

        val iterations = data.readInt()

        if (
            iterations !in MIN_ITERATIONS..MAX_ITERATIONS
        ) {
            throw PasswordExportException(
                "Vigane iteratsioonide arv"
            )
        }

        val salt = ByteArray(EXPORT_SALT_SIZE)

        data.readFully(salt)

        return PasswordExportHeader(
            version,
            iterations,
            salt
        )
    } catch (e: PasswordExportException) {
        throw e
    } catch (e: IOException) {
        throw PasswordExportException(
            "Faili päis on rikutud või puudulik",
            e
        )
    }
}

fun exportWithPassword(
    input: InputStream,
    output: OutputStream,
    password: CharArray
) {
    require(password.isNotEmpty()) {
        "Parool ei tohi olla tühi"
    }

    val salt = ByteArray(EXPORT_SALT_SIZE)

    SecureRandom().nextBytes(salt)

    val key = deriveExportKey(
        password,
        salt,
        EXPORT_ITERATIONS
    )

    val header = DataOutputStream(output)

    header.writeInt(EXPORT_MAGIC)
    header.writeByte(EXPORT_VERSION)
    header.writeInt(EXPORT_ITERATIONS)
    header.write(salt)
    header.flush()

    encryptStream(
        input,
        header,
        key
    )
}

fun importWithPassword(
    input: InputStream,
    output: OutputStream,
    password: CharArray,
    privateCacheDir: File
) {
    require(password.isNotEmpty()) {
        "Parool ei tohi olla tühi"
    }

    val header = readPasswordExportHeader(input)

    val key = deriveExportKey(
        password,
        header.salt,
        header.iterations
    )

    val temporary = File.createTempFile(
        "password-export-",
        ".tmp",
        privateCacheDir
    )

    try {
        try {
            temporary.outputStream().use { staging ->
                decryptStream(
                    input,
                    staging,
                    key
                )
            }
        } catch (e: Exception) {
            throw PasswordExportException(
                "Vale parool või rikutud fail",
                e
            )
        }

        temporary.inputStream().use { verified ->
            verified.copyTo(
                output,
                bufferSize = 8192
            )
        }

        output.flush()
    } finally {
        temporary.delete()
    }
}
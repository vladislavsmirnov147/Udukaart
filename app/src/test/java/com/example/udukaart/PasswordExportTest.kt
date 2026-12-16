package com.example.udukaart

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import kotlin.system.measureNanoTime

class PasswordExportTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val password = "Udukaart-Test-2026"

    private val original = """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "geometry": {
                "type": "Point",
                "coordinates": [24.753612, 59.437012]
              }
            }
          ]
        }
    """.trimIndent().toByteArray()

    private fun encrypt(
        data: ByteArray = original,
        selectedPassword: String = password
    ): ByteArray {
        val output = ByteArrayOutputStream()

        val chars = selectedPassword.toCharArray()

        try {
            exportWithPassword(
                ByteArrayInputStream(data),
                output,
                chars
            )

            return output.toByteArray()
        } finally {
            chars.fill('\u0000')
        }
    }

    private fun decrypt(
        encrypted: ByteArray,
        selectedPassword: String = password
    ): ByteArray {
        val output = ByteArrayOutputStream()

        val chars = selectedPassword.toCharArray()

        try {
            importWithPassword(
                ByteArrayInputStream(encrypted),
                output,
                chars,
                temporaryFolder.root
            )

            return output.toByteArray()
        } finally {
            chars.fill('\u0000')
        }
    }

    @Test
    fun correctPasswordRestoresOriginal() {
        val encrypted = encrypt()

        assertFalse(
            original.contentEquals(encrypted)
        )

        val restored = decrypt(encrypted)

        assertArrayEquals(
            original,
            restored
        )

        println("Round trip: successful")
    }

    @Test
    fun wrongPasswordIsRejected() {
        val encrypted = encrypt()

        val output = ByteArrayOutputStream()

        val chars = "WrongPassword".toCharArray()

        try {
            val error = assertThrows(
                PasswordExportException::class.java
            ) {
                importWithPassword(
                    ByteArrayInputStream(encrypted),
                    output,
                    chars,
                    temporaryFolder.root
                )
            }

            assertEquals(
                "Vale parool või rikutud fail",
                error.message
            )

            assertEquals(0, output.size())

            println("Wrong password: rejected")
        } finally {
            chars.fill('\u0000')
        }
    }

    @Test
    fun corruptedFileIsRejected() {
        val encrypted = encrypt()

        val middle = encrypted.size / 2

        encrypted[middle] =
            (encrypted[middle].toInt() xor 1).toByte()

        val output = ByteArrayOutputStream()

        val chars = password.toCharArray()

        try {
            val error = assertThrows(
                PasswordExportException::class.java
            ) {
                importWithPassword(
                    ByteArrayInputStream(encrypted),
                    output,
                    chars,
                    temporaryFolder.root
                )
            }

            assertEquals(
                "Vale parool või rikutud fail",
                error.message
            )

            assertEquals(0, output.size())

            println("Corrupted file: rejected")
        } finally {
            chars.fill('\u0000')
        }
    }

    @Test
    fun emptyPasswordIsRejected() {
        val output = ByteArrayOutputStream()

        assertThrows(
            IllegalArgumentException::class.java
        ) {
            exportWithPassword(
                ByteArrayInputStream(original),
                output,
                charArrayOf()
            )
        }

        assertEquals(0, output.size())

        println("Empty password: rejected")
    }

    @Test
    fun eachExportHasDifferentSalt() {
        val first = encrypt()
        val second = encrypt()

        val firstHeader =
            readPasswordExportHeader(
                ByteArrayInputStream(first)
            )

        val secondHeader =
            readPasswordExportHeader(
                ByteArrayInputStream(second)
            )

        assertEquals(1, firstHeader.version)

        assertEquals(
            EXPORT_ITERATIONS,
            firstHeader.iterations
        )

        assertEquals(16, firstHeader.salt.size)

        assertFalse(
            firstHeader.salt.contentEquals(
                secondHeader.salt
            )
        )

        assertFalse(
            first.contentEquals(second)
        )

        assertArrayEquals(
            original,
            decrypt(first)
        )

        assertArrayEquals(
            original,
            decrypt(second)
        )

        println("Different salts: true")
    }

    @Test
    fun truncatedFileIsRejected() {
        val encrypted = encrypt()

        val truncated = encrypted.copyOf(
            encrypted.size - 10
        )

        assertThrows(
            PasswordExportException::class.java
        ) {
            decrypt(truncated)
        }

        println("Truncated file: rejected")
    }

    @Test
    fun invalidHeaderIsRejected() {
        val encrypted = encrypt()

        encrypted[0] = 0

        assertThrows(
            PasswordExportException::class.java
        ) {
            decrypt(encrypted)
        }

        println("Invalid header: rejected")
    }

    @Test
    fun largeInputRoundTrip() {
        val data = ByteArray(1024 * 1024)

        SecureRandom().nextBytes(data)

        val encrypted = encrypt(data)

        val restored = decrypt(encrypted)

        assertArrayEquals(
            data,
            restored
        )

        println("1 MiB round trip: successful")
    }

    @Test
    fun keyDerivationPerformance() {
        val salt = ByteArray(16)

        SecureRandom().nextBytes(salt)

        val chars = password.toCharArray()

        try {
            deriveExportKey(chars, salt)

            val measurements = List(3) {
                measureNanoTime {
                    val key = deriveExportKey(
                        chars,
                        salt
                    )

                    assertEquals(
                        "AES",
                        key.algorithm
                    )
                } / 1_000_000.0
            }

            println(
                "PBKDF2 iterations: $EXPORT_ITERATIONS"
            )

            println(
                "KDF measurements ms: $measurements"
            )

            println(
                "Average KDF time ms: " +
                        measurements.average()
            )
        } finally {
            chars.fill('\u0000')
        }
    }
}
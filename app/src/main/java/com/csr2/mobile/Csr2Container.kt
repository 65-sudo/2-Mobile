package com.csr2.mobile

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.json.JSONTokener

/** CSR2 NSB/SCB container: gzip([optional prefix] + 40-char HMAC-SHA1 + LF + UTF-8 JSON). */
object Csr2Container {
    private val key = "4cPw3ZyC".toByteArray(Charsets.US_ASCII)

    data class Decoded(
        val json: ByteArray,
        val signature: String,
        val prefix: ByteArray = ByteArray(0)
    )

    private fun hmac(data: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        return mac.doFinal(data).joinToString("") { "%02x".format(it) }
    }

    fun unpack(container: ByteArray): Decoded {
        var decoded = GZIPInputStream(ByteArrayInputStream(container)).use { it.readBytes() }

        // Handle double-GZIP if inner payload starts with GZIP magic bytes (0x1F 0x8B)
        if (decoded.size >= 2 && decoded[0] == 0x1f.toByte() && decoded[1] == 0x8b.toByte()) {
            decoded = GZIPInputStream(ByteArrayInputStream(decoded)).use { it.readBytes() }
        }

        // Case 1: Plain GZIP-compressed JSON with no HMAC header (starts directly with '{')
        val trimmedStart = decoded.dropWhile {
            it == 32.toByte() || it == 9.toByte() || it == 10.toByte() || it == 13.toByte()
        }.toByteArray()
        if (trimmedStart.isNotEmpty() && trimmedStart[0] == '{'.code.toByte()) {
            validateJson(trimmedStart)
            return Decoded(trimmedStart, hmac(trimmedStart))
        }

        // Case 2: [Optional prefix] + 40-char hex HMAC + optional \r + \n + JSON
        val newline = decoded.indexOf(10)
        if (newline >= 40) {
            val sigEnd = if (decoded[newline - 1] == 13.toByte()) newline - 1 else newline
            val sigStart = sigEnd - 40
            if (sigStart >= 0) {
                val candidate = decoded.copyOfRange(sigStart, sigEnd).toString(Charsets.US_ASCII)
                if (candidate.matches(Regex("[0-9a-fA-F]{40}"))) {
                    val prefix = decoded.copyOfRange(0, sigStart)
                    val signature = candidate.lowercase()
                    val json = decoded.copyOfRange(newline + 1, decoded.size)
                    validateJson(json)
                    val calculated = hmac(json)
                    require(calculated == signature) {
                        "Invalid HMAC (prefix ${prefix.size}B). Expected $signature; calculated $calculated"
                    }
                    return Decoded(json, signature, prefix)
                }
            }
        }

        val preview = decoded.copyOfRange(0, minOf(60, decoded.size))
        val hex = preview.joinToString(" ") { "%02x".format(it) }
        val ascii = preview.map { if (it in 32..126) it.toInt().toChar() else '.' }.joinToString("")
        error("Unsupported header (newline at $newline). HEX: $hex | ASCII: $ascii")
    }

    fun pack(json: ByteArray, prefix: ByteArray = ByteArray(0)): ByteArray {
        validateJson(json)
        val signed = prefix + (hmac(json) + "\n").toByteArray(Charsets.US_ASCII) + json
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(signed) }
        val packed = output.toByteArray()
        val check = unpack(packed)
        require(check.json.contentEquals(json)) { "Round-trip verification failed." }
        return packed
    }

    private fun validateJson(bytes: ByteArray) {
        val text = bytes.toString(Charsets.UTF_8)
        val value = JSONTokener(text).nextValue()
        require(value is org.json.JSONObject) { "JSON must have an object as its root." }
        require(text.trimEnd().endsWith("}")) { "Incomplete JSON or trailing data." }
    }
}

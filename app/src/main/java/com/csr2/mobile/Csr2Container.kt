package com.csr2.mobile

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.json.JSONTokener

/** CSR2 NSB/SCB container: gzip(40-char lowercase HMAC-SHA1 + LF + UTF-8 JSON). */
object Csr2Container {
    private val key = "4cPw3ZyC".toByteArray(Charsets.US_ASCII)

    data class Decoded(val json: ByteArray, val signature: String)

    private fun hmac(data: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        return mac.doFinal(data).joinToString("") { "%02x".format(it) }
    }

    fun unpack(container: ByteArray): Decoded {
        val decoded = GZIPInputStream(ByteArrayInputStream(container)).use { it.readBytes() }
        val newline = decoded.indexOf(10)
        require(newline == 40) { "Cabecera inválida: no contiene una firma HMAC de 40 caracteres." }
        val signature = decoded.copyOfRange(0, newline).toString(Charsets.US_ASCII).lowercase()
        require(signature.matches(Regex("[0-9a-f]{40}"))) { "Firma hexadecimal inválida." }
        val json = decoded.copyOfRange(newline + 1, decoded.size)
        validateJson(json)
        val calculated = hmac(json)
        require(calculated == signature) { "HMAC no válido. Esperado $signature; calculado $calculated" }
        return Decoded(json, signature)
    }

    fun pack(json: ByteArray): ByteArray {
        validateJson(json)
        val signed = (hmac(json) + "\n").toByteArray(Charsets.US_ASCII) + json
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(signed) }
        val packed = output.toByteArray()
        // Verify the exact output before returning it.
        val check = unpack(packed)
        require(check.json.contentEquals(json)) { "Falló la comprobación de ida y vuelta." }
        return packed
    }

    private fun validateJson(bytes: ByteArray) {
        val text = bytes.toString(Charsets.UTF_8)
        val value = JSONTokener(text).nextValue()
        require(value is org.json.JSONObject) { "El JSON debe tener un objeto como raíz." }
        require(text.trimEnd().endsWith("}")) { "JSON incompleto o con datos sobrantes." }
    }
}

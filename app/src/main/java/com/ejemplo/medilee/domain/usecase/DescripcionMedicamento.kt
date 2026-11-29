package com.ejemplo.medilee.domain.usecase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object DescripcionMedicamento {

    private const val SUFIJO_ES = " Tómalo según lo indicado por el médico."
    private const val SUFIJO_EN = " Take it as directed by your doctor."

    suspend fun para(nombre: String, espanol: Boolean): String = withContext(Dispatchers.IO) {
        val termino = limpiarNombre(nombre)
        if (termino.isBlank()) return@withContext textoRespaldo(espanol)

        try {
            val subdominio = if (espanol) "es" else "en"
            val terminoCodificado = URLEncoder.encode(termino, "UTF-8").replace("+", "%20")
            val url = URL("https://$subdominio.wikipedia.org/api/rest_v1/page/summary/$terminoCodificado")

            val conexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "MediLeeApp/1.0 (Android)")
            }

            if (conexion.responseCode == HttpURLConnection.HTTP_OK) {
                val jsonTexto = conexion.inputStream.bufferedReader().use { it.readText() }
                val extracto = JSONObject(jsonTexto).optString("extract").trim()
                conexion.disconnect()

                if (extracto.isNotBlank()) {
                    return@withContext acortarResumen(extracto) + if (espanol) SUFIJO_ES else SUFIJO_EN
                }
            } else {
                conexion.disconnect()
            }
            textoRespaldo(espanol)
        } catch (e: Exception) {
            textoRespaldo(espanol)
        }
    }

    // Toma la primera palabra útil (ej. "Paracetamol 500 mg" -> "Paracetamol")
    private fun limpiarNombre(nombre: String): String {
        val primeraPalabra = nombre.trim()
            .split(Regex("\\s+"))
            .firstOrNull { it.length > 2 && it.none { c -> c.isDigit() } }
            ?: nombre.trim()
        return primeraPalabra.replaceFirstChar { it.uppercase() }
    }

    // Deja máximo 2 oraciones para que la lectura en voz alta sea cómoda
    private fun acortarResumen(texto: String): String {
        val oraciones = texto.split(Regex("(?<=\\.)\\s+"))
        return oraciones.take(2).joinToString(" ")
    }

    private fun textoRespaldo(espanol: Boolean): String =
        if (espanol) {
            "Consulta a tu médico o farmacéutico para conocer el uso de este medicamento."
        } else {
            "Ask your doctor or pharmacist about the use of this medicine."
        }
}
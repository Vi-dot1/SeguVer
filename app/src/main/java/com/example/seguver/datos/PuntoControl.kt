package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Un punto de control y lo que debe haber en él. Llega en el JSON del QR pegado en la pared, o se crea en «Nueva zona».
 * ubicacion: el edificio o sede; agrupa los puntos en la tabla ubicacion.
 */
data class PuntoControl(
    val codigo: String,
    val nombre: String,
    val equipos: List<EquipoEsperado>,
    val ubicacion: String = UBICACION_POR_DEFECTO,
) {
    init {
        require(codigoValido(codigo)) { "Código inválido: «$codigo»" }
        // La base guarda un renglón por punto y categoría; dos renglones de EXTINTOR se escriben como uno con cantidad 2.
        require(equipos.map { it.categoria }.toSet().size == equipos.size) { "El punto $codigo repite una categoría" }
    }

    /**
     * El texto que va dentro del QR. Mismas claves que el formato de Victor (items, categoria, cantidad),
     * más lo que necesitan la base y el informe, y la firma que prueba que lo generó SeguVer:
     * {"codigo":"PB-01","nombre":"Planta baja, entrada","ubicacion":"Planta baja",
     *  "items":[{"categoria":"EXTINTOR","cantidad":1,"senalizacion":true}],"firma":"3f9a…"}
     */
    fun aJson(): String {
        val items = JSONArray()
        for (e in equipos) {
            items.put(
                JSONObject()
                    .put("categoria", e.categoria.name)
                    .put("cantidad", e.cantidad)
                    .put("senalizacion", e.requiereSenalizacion)
            )
        }
        return JSONObject()
            .put("codigo", codigo)
            .put("nombre", nombre)
            .put("ubicacion", ubicacion)
            .put("items", items)
            .put("firma", firma())
            .toString()
    }

    /**
     * Mismo nombre, ubicación e inventario, sin mirar el orden ni los ids de los equipos: los de un QR son 1, 2, 3…
     * y los del catálogo son ids de la base, así que `==` diría que son distintos aunque digan lo mismo.
     */
    fun mismosDatos(otro: PuntoControl): Boolean =
        codigo == otro.codigo && nombre == otro.nombre && ubicacion == otro.ubicacion && inventario() == otro.inventario()

    private fun inventario() = equipos.map { Triple(it.categoria, it.cantidad, it.requiereSenalizacion) }.toSet()

    /**
     * Los datos que cubre la firma, en un texto simple y siempre igual (el JSON podría escaparse distinto):
     * PB-01|Planta baja, entrada|Planta baja|EXTINTOR:1:true
     */
    private fun contenidoFirmado(): String =
        (listOf(codigo, nombre, ubicacion) + equipos.map { "${it.categoria.name}:${it.cantidad}:${it.requiereSenalizacion}" })
            .joinToString("|")

    /**
     * HMAC-SHA256 del contenido con una clave que solo tiene la app. Sin la clave no se puede calcular, así que un QR
     * escrito a mano, o uno de SeguVer al que se le cambió una cantidad, no trae la firma correcta.
     * Se guardan los primeros 8 bytes (16 caracteres hex): alcanza para que adivinarla sea imposible y achica el QR.
     */
    private fun firma(): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(CLAVE_FIRMA.toByteArray(), "HmacSHA256"))
        return mac.doFinal(contenidoFirmado().toByteArray()).take(BYTES_FIRMA).joinToString("") { "%02x".format(it) }
    }

    private fun firmaValida(recibida: String): Boolean =
        // isEqual compara en tiempo constante: no deja adivinar la firma carácter por carácter midiendo cuánto tarda.
        MessageDigest.isEqual(firma().toByteArray(), recibida.toByteArray())

    companion object {
        const val UBICACION_POR_DEFECTO = "Campus"

        // El código va en la ruta de navegación (inspeccion/{auditoriaId}/{codigo}): sin espacios ni barras.
        private val FORMATO_CODIGO = Regex("[A-Za-z0-9_-]{1,20}")

        /*
         * No es un secreto de verdad (está en el APK y en el repo): solo impide que se acepten QR que no generó SeguVer.
         * Cambiarla invalida todos los QR impresos. entrenamiento/qr_prueba.py usa la misma clave para los QR de prueba.
         */
        private const val CLAVE_FIRMA = "SeguVer-QR-2026-k7Qm2xLp9vRt"
        private const val BYTES_FIRMA = 8

        fun codigoValido(codigo: String): Boolean = FORMATO_CODIGO.matches(codigo)

        /**
         * Arma el punto desde el texto de un QR, o null si no es un QR de SeguVer válido.
         * Solo vale un QR generado por la app (o con su clave): sin firma, o con una que no coincide con los datos, se rechaza.
         * Todo o nada: con una categoría desconocida, una cantidad menor que 1 o una categoría repetida
         * se rechaza el QR entero, porque un inventario a medias haría que la conciliación reporte ausencias falsas.
         */
        fun desdeJson(texto: String): PuntoControl? {
            val json = try {
                JSONObject(texto)
            } catch (e: JSONException) {
                return null
            }
            val punto = desdeObjeto(json) ?: return null
            return if (punto.firmaValida(json.optString("firma"))) punto else null
        }

        private fun desdeObjeto(json: JSONObject): PuntoControl? {
            val codigo = json.optString("codigo").trim()
            val nombre = json.optString("nombre").trim()
            if (!codigoValido(codigo) || nombre.isEmpty()) return null
            val items = json.optJSONArray("items") ?: return null
            val equipos = mutableListOf<EquipoEsperado>()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: return null
                val categoria = Categoria.desdeNombre(item.optString("categoria")) ?: return null
                val cantidad = item.optInt("cantidad", 0)
                if (cantidad < 1) return null
                // Los equipos se numeran 1, 2, 3…: la conciliación los distingue por ese id dentro del punto.
                equipos += EquipoEsperado(i + 1L, categoria, cantidad, item.optBoolean("senalizacion", false))
            }
            if (equipos.isEmpty() || equipos.map { it.categoria }.toSet().size != equipos.size) return null
            val ubicacion = json.optString("ubicacion").trim().ifEmpty { UBICACION_POR_DEFECTO }
            return PuntoControl(codigo, nombre, equipos, ubicacion)
        }

        /**
         * La semilla del catálogo (assets/seed/puntos_control.json): una lista con el mismo formato que el QR.
         * A diferencia del QR, no lleva firma: viene dentro del APK, nadie de afuera la puede cambiar.
         * Un punto mal escrito es un error nuestro: falla con el número del punto en vez de saltarlo.
         */
        fun listaDesdeJson(texto: String): List<PuntoControl> {
            val lista = JSONArray(texto)
            return (0 until lista.length()).map { i ->
                requireNotNull(desdeObjeto(lista.getJSONObject(i))) { "El punto ${i + 1} de la semilla no es válido" }
            }
        }
    }
}

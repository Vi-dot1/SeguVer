package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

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
     * más lo que necesitan la base y el informe:
     * {"codigo":"PB-01","nombre":"Planta baja, entrada","ubicacion":"Planta baja",
     *  "items":[{"categoria":"EXTINTOR","cantidad":1,"senalizacion":true}]}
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
            .toString()
    }

    companion object {
        const val UBICACION_POR_DEFECTO = "Campus"

        // El código va en la ruta de navegación (inspeccion/{auditoriaId}/{codigo}): sin espacios ni barras.
        private val FORMATO_CODIGO = Regex("[A-Za-z0-9_-]{1,20}")

        fun codigoValido(codigo: String): Boolean = FORMATO_CODIGO.matches(codigo)

        /**
         * Arma el punto desde el texto de un QR, o null si no es un QR de SeguVer válido.
         * Todo o nada: con una categoría desconocida, una cantidad menor que 1 o una categoría repetida
         * se rechaza el QR entero, porque un inventario a medias haría que la conciliación reporte ausencias falsas.
         */
        fun desdeJson(texto: String): PuntoControl? {
            val json = try {
                JSONObject(texto)
            } catch (e: JSONException) {
                return null
            }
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
         * El número del QR impreso, que tiene el formato de Victor: la primera línea «6 : PB-01» y debajo una
         * línea por categoría («BIE 1»). El id es el del punto en la semilla (6 = PB-01) y es lo único que se
         * mira: el nombre de la línea y los items no se usan, porque el punto y su inventario salen del catálogo.
         * Null si el texto no es un QR de SeguVer.
         */
        fun idDeQr(texto: String): Int? = texto.trim()
            .lineSequence()
            .firstOrNull()
            // Sin «:» no hay formato que leer: no se toma la línea entera como id.
            ?.substringBefore(':', "")
            ?.trim()
            ?.toIntOrNull()
            ?.takeIf { it > 0 }

        /** De la semilla: el código del punto que corresponde a cada id de QR impreso. */
        fun codigosPorIdQr(textoSemilla: String): Map<Int, String> {
            val lista = JSONArray(textoSemilla)
            return (0 until lista.length()).associate { i ->
                val punto = lista.getJSONObject(i)
                punto.getInt("id") to punto.getString("codigo")
            }
        }

        /**
         * La semilla del catálogo (assets/seed/puntos_control.json): una lista con el mismo formato que el QR.
         * A diferencia del QR, un punto mal escrito es un error nuestro: falla con el número del punto en vez de saltarlo.
         */
        fun listaDesdeJson(texto: String): List<PuntoControl> {
            val lista = JSONArray(texto)
            return (0 until lista.length()).map { i ->
                requireNotNull(desdeJson(lista.getJSONObject(i).toString())) { "El punto ${i + 1} de la semilla no es válido" }
            }
        }
    }
}

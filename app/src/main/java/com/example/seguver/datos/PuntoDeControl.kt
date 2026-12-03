package com.example.seguver.deteccion

import com.example.seguver.datos.Categoria
import org.json.JSONArray
import org.json.JSONObject

/**
 * Representacion en codigo del punto de control
 * id del punto de control (ref. db)
 * qué items deberían estar y su cantidad
 */
data class PuntoDeControl(
    val id: Int,
    var itemsRequeridos: List<Pair<Categoria, Int>>
) {
    /**
     * Convierte este PuntoDeControl a un JSONObject listo para codificar en un código QR.
     * Ejemplo: {"id": 1, "items": [{"categoria": "EXTINTOR", "cantidad": 2}]}
     */
    fun aJsonObject(): JSONObject {
        val itemsArray = JSONArray()
        for ((categoria, cantidad) in itemsRequeridos) {
            itemsArray.put(JSONObject().apply {
                put("categoria", categoria.name)
                put("cantidad", cantidad)
            })
        }
        return JSONObject().apply {
            put("id", id)
            put("items", itemsArray)
        }
    }

    /**
     * Convierte este PuntoDeControl directamente a texto JSON.
     */
    fun aJsonString(): String = aJsonObject().toString()

    companion object {
        /**
         * Reconstruye un PuntoDeControl desde un JSONObject (por ejemplo, el que retorna LectorQr).
         */
        fun desdeJson(json: JSONObject): PuntoDeControl? {
            if (!json.has("id")) return null
            val id = json.getInt("id")

            val itemsArray = json.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<Pair<Categoria, Int>>()

            // Itera por los items del array
            for (i in 0 until itemsArray.length()) {

                // Obten un obj del JSONArray
                val itemObj = itemsArray.optJSONObject(i) ?: continue

                // Trata de obtener su categoría,
                // si la categoria no existe continue
                val catNombre = if (itemObj.has("categoria")) itemObj.getString("categoria") else null
                val categoria = Categoria.desdeNombre(catNombre) ?: continue

                // Obten la cantidad de objetos
                val cantidad = itemObj.optInt("cantidad", 1)

                // A la lista
                items.add(Pair(categoria, cantidad))
            }
            return PuntoDeControl(id, items)
        }
    }
}
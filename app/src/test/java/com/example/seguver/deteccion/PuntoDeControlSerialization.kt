package com.example.seguver.deteccion

import com.example.seguver.datos.Categoria
import org.junit.Test

/**
 * Demostración y prueba de la generación, serialización y deserialización
 * de Puntos de Control utilizando los métodos disponibles en PuntoDeControl.
 */
class PuntoDeControlSerialization {

    @Test
    fun serializarYMostrarPuntosDeControl() {
        ejecutarSerializacionYMostrar()
    }

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            ejecutarSerializacionYMostrar()
        }

        fun ejecutarSerializacionYMostrar() {

            // Pasillo Sotano
            val punto1 = PuntoDeControl(
                id = 1,
                itemsRequeridos = listOf(
                    Pair(Categoria.EXTINTOR, 1),
                    Pair(Categoria.ALARMA, 1),
                    Pair(Categoria.LUZ_EMERGENCIA, 1)
                )
            )

            // Piso Ing. Pasillo Izq.
            val punto2 = PuntoDeControl(
                id = 2,
                itemsRequeridos = listOf(
                    Pair(Categoria.ALARMA, 1),
                    Pair(Categoria.SALIDA, 1),
                    Pair(Categoria.BIE, 1)
                )
            )

            // Piso Ing. Pasillo Der.
            val punto3 = PuntoDeControl(
                id = 3,
                itemsRequeridos = listOf(
                    Pair(Categoria.ALARMA, 1),
                    Pair(Categoria.LUZ_EMERGENCIA, 2),
                    Pair(Categoria.SALIDA, 1)
                )
            )

            // Piso Ing. entrecamino superior
            val punto4 = PuntoDeControl(
                id = 4,
                itemsRequeridos = listOf(
                    Pair(Categoria.BIE, 1),
                    Pair(Categoria.ALARMA, 1)
                )
            )

            // Nivel Biblioteca, alrededores
            val punto5 = PuntoDeControl(
                id = 5,
                itemsRequeridos = listOf(
                    Pair(Categoria.LUZ_EMERGENCIA, 1),
                    Pair(Categoria.ALARMA, 1)
                )
            )

            // Planta baja, cercano a entrada
            val punto6 = PuntoDeControl(
                id = 6,
                itemsRequeridos = listOf(
                    Pair(Categoria.BIE, 1),
                    Pair(Categoria.EXTINTOR, 1),
                    Pair(Categoria.SALIDA, 1)
                )
            )

           // Planta baja, parte interna
            val punto7 = PuntoDeControl(
                id = 7,
                itemsRequeridos = listOf(
                    Pair(Categoria.ALARMA, 1),
                    Pair(Categoria.LUZ_EMERGENCIA, 2),
                )
            )

            // Cafetin
            val punto8 = PuntoDeControl(
                id = 8,
                itemsRequeridos = listOf(
                    Pair(Categoria.LUZ_EMERGENCIA, 1),
                )
            )

            // Biblioteca
            val punto9 = PuntoDeControl(
                id = 9,
                itemsRequeridos = listOf(
                    Pair(Categoria.EXTINTOR, 1),
                    Pair(Categoria.ALARMA, 1)
                )
            )

            // Pasantias
            val punto10 = PuntoDeControl(
                id = 10,
                itemsRequeridos = listOf(
                    Pair(Categoria.LUZ_EMERGENCIA, 1),
                )
            )

            val seriePuntosDeControl = listOf(
                punto1, punto2, punto3,
                punto4, punto5, punto6,
                punto7, punto8, punto9,
                punto10
            )

            println("==========================================================")
            println("       SERIALIZACIÓN DE PUNTOS DE CONTROL SEGUVER         ")
            println("==========================================================")

            for ((index, punto) in seriePuntosDeControl.withIndex()) {
                println("\n--- Punto de Control #${index + 1} (ID: ${punto.id}) ---")
                println("Objeto Kotlin original: $punto")

                // 1. Serialización a JSONObject (método aJsonObject())
                val jsonObject = punto.aJsonObject()
                println("Serializado (aJsonObject()): $jsonObject")

                // 2. Serialización a String JSON (método aJsonString())
                val jsonString = punto.aJsonString()
                println("Serializado (aJsonString()): $jsonString")

                // 3. Deserialización comprobatoria desde JSON (método companion desdeJson())
                val reconstruido = PuntoDeControl.desdeJson(jsonObject)
                println("Reconstruido (desdeJson()):  $reconstruido")
            }

            println("\n==========================================================")
        }
    }
}

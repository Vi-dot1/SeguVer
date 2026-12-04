package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PuntoControlTest {

    @Test
    fun unaCategoriaRepetidaSeRechaza() {
        // La base guarda un renglón por punto y categoría: dos extintores son un renglón con cantidad 2.
        assertThrows(IllegalArgumentException::class.java) {
            PuntoControl(
                "CE-01", "Control de Estudios",
                listOf(
                    EquipoEsperado(1, Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
                    EquipoEsperado(2, Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
                ),
            )
        }
    }

    @Test
    fun losPuntosDelCampusVanYVuelvenPorElJsonSinCambios() {
        for (punto in PuntosCampus.lista) assertEquals(punto, PuntoControl.desdeJson(punto.aJson()))
    }

    @Test
    fun unQrSinUbicacionNiSenalizacionUsaLosValoresPorDefecto() {
        val punto = PuntoControl.desdeJson("""{"codigo":"CAF-01","nombre":"Cafetín","items":[{"categoria":"LUZ_EMERGENCIA","cantidad":1}]}""")
        assertEquals(PuntoControl.UBICACION_POR_DEFECTO, punto?.ubicacion)
        assertEquals(listOf(EquipoEsperado(1, Categoria.LUZ_EMERGENCIA, 1, requiereSenalizacion = false)), punto?.equipos)
    }

    @Test
    fun unQrConAlgoMalSeRechazaEntero() {
        val malos = listOf(
            "no es json",
            """{"id":1,"items":[{"categoria":"EXTINTOR","cantidad":1}]}""", // formato viejo, sin código ni nombre
            """{"codigo":"A 1","nombre":"X","items":[{"categoria":"EXTINTOR","cantidad":1}]}""", // espacio en el código
            """{"codigo":"A1","nombre":"X","items":[]}""",
            """{"codigo":"A1","nombre":"X","items":[{"categoria":"ROCIADOR","cantidad":1}]}""",
            """{"codigo":"A1","nombre":"X","items":[{"categoria":"EXTINTOR","cantidad":0}]}""",
            """{"codigo":"A1","nombre":"X","items":[{"categoria":"EXTINTOR","cantidad":1},{"categoria":"EXTINTOR","cantidad":1}]}""",
        )
        for (texto in malos) assertNull(texto, PuntoControl.desdeJson(texto))
    }
}

/** Los 10 puntos que definió Victor recorriendo el campus; con ellos se generaron los QR de prueba. */
object PuntosCampus {
    private fun punto(codigo: String, nombre: String, ubicacion: String, vararg items: Pair<Categoria, Int>) = PuntoControl(
        codigo, nombre,
        items.mapIndexed { i, (categoria, cantidad) ->
            // Solo el extintor y la salida tienen regla de señalización (ReglaHallazgo.sinSenalizacion).
            EquipoEsperado(i + 1L, categoria, cantidad, requiereSenalizacion = categoria == Categoria.EXTINTOR || categoria == Categoria.SALIDA)
        },
        ubicacion,
    )

    val lista = listOf(
        punto("SOT-01", "Pasillo del sótano", "Sótano", Categoria.EXTINTOR to 1, Categoria.ALARMA to 1, Categoria.LUZ_EMERGENCIA to 1),
        punto("ING-01", "Pasillo izquierdo", "Piso Ing", Categoria.ALARMA to 1, Categoria.SALIDA to 1, Categoria.BIE to 1),
        punto("ING-02", "Pasillo derecho", "Piso Ing", Categoria.ALARMA to 1, Categoria.LUZ_EMERGENCIA to 2, Categoria.SALIDA to 1),
        punto("ING-03", "Entrecamino superior", "Piso Ing", Categoria.BIE to 1, Categoria.ALARMA to 1),
        punto("BIB-01", "Alrededores de la biblioteca", "Biblioteca", Categoria.LUZ_EMERGENCIA to 1, Categoria.ALARMA to 1),
        punto("PB-01", "Cerca de la entrada", "Planta baja", Categoria.BIE to 1, Categoria.EXTINTOR to 1, Categoria.SALIDA to 1),
        punto("PB-02", "Parte interna", "Planta baja", Categoria.ALARMA to 1, Categoria.LUZ_EMERGENCIA to 2),
        punto("CAF-01", "Cafetín", "Cafetín", Categoria.LUZ_EMERGENCIA to 1),
        punto("BIB-02", "Biblioteca", "Biblioteca", Categoria.EXTINTOR to 1, Categoria.ALARMA to 1),
        punto("PAS-01", "Pasantías", "Pasantías", Categoria.LUZ_EMERGENCIA to 1),
    )
}

package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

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

    // Los tests de JVM corren con la carpeta del módulo (app/) como directorio de trabajo.
    private val semilla = PuntoControl.listaDesdeJson(File("src/main/assets/seed/puntos_control.json").readText())

    @Test
    fun laSemillaTraeLosDiezPuntosDeVictorSinCodigosRepetidos() {
        assertEquals(10, semilla.size)
        assertEquals(semilla.size, semilla.map { it.codigo }.toSet().size)
    }

    @Test
    fun elIdDelQrImpresoSeLeeAunqueTraigaUnEspacioAdelante() {
        // Formato impreso: «id : nombre» y, debajo, una línea por categoría. Del nombre no se usa nada.
        assertEquals(6, PuntoControl.idDeQr("6 : Pasillo del sótano\n\nBIE 1\nEXTINTOR 1\nSALIDA 1"))
        assertEquals(4, PuntoControl.idDeQr(" 4 : Entrecamino superior\r\n\r\nBIE 1\r\nALARMA 1"))
        assertNull(PuntoControl.idDeQr("https://ejemplo.com"))
        assertNull(PuntoControl.idDeQr("PB-01 : 6\n\nBIE 1")) // el id va primero
        assertNull(PuntoControl.idDeQr("0 : PB-01\n\nBIE 1")) // el id 0 no existe
        assertNull(PuntoControl.idDeQr("""{"id":6,"items":[]}""")) // formato viejo (JSON)
    }

    @Test
    fun cadaIdDeQrApuntaAUnPuntoDeLaSemilla() {
        val codigos = PuntoControl.codigosPorIdQr(File("src/main/assets/seed/puntos_control.json").readText())
        assertEquals((1..10).toSet(), codigos.keys)
        assertEquals("SOT-01", codigos[1])
        assertEquals("PB-01", codigos[6])
        assertEquals(semilla.map { it.codigo }.toSet(), codigos.values.toSet())
    }

    // DEPRECATED: Las funciones en PuntoDeControl para JSON ya no se usan, mantenidas en codigo por si acaso

    @Test
    fun losPuntosDeLaSemillaVanYVuelvenPorElJsonSinCambios() {
        for (punto in semilla) assertEquals(punto, PuntoControl.desdeJson(punto.aJson()))
    }

    @Test
    fun unaSemillaConUnPuntoMaloFallaEnVezDeSaltarlo() {
        assertThrows(IllegalArgumentException::class.java) {
            PuntoControl.listaDesdeJson("""[{"codigo":"A1","nombre":"X","items":[{"categoria":"ROCIADOR","cantidad":1}]}]""")
        }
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

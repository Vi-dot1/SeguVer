package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.json.JSONObject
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
    fun laSemillaSinUbicacionNiSenalizacionUsaLosValoresPorDefecto() {
        val punto = PuntoControl.listaDesdeJson("""[{"codigo":"CAF-01","nombre":"Cafetín","items":[{"categoria":"LUZ_EMERGENCIA","cantidad":1}]}]""").single()
        assertEquals(PuntoControl.UBICACION_POR_DEFECTO, punto.ubicacion)
        assertEquals(listOf(EquipoEsperado(1, Categoria.LUZ_EMERGENCIA, 1, requiereSenalizacion = false)), punto.equipos)
    }

    @Test
    fun mismosDatosIgnoraLosIdsYElOrdenPeroNoLasCantidades() {
        val qr = semilla.first { it.codigo == "PB-01" }
        // Como vuelve del catálogo: ids de la base y otro orden.
        val delCatalogo = qr.copy(equipos = qr.equipos.reversed().mapIndexed { i, e -> e.copy(id = 100L + i) })
        assertEquals(true, qr.mismosDatos(delCatalogo))
        val editado = qr.copy(equipos = qr.equipos.map { it.copy(cantidad = it.cantidad + 1) })
        assertEquals(false, qr.mismosDatos(editado))
        assertEquals(false, qr.mismosDatos(qr.copy(nombre = "Otro nombre")))
    }

    @Test
    fun unQrBienFormadoPeroSinFirmaSeRechaza() {
        // Cualquiera puede escribir este JSON en un generador de QR: sin la firma de la app no se acepta.
        assertNull(PuntoControl.desdeJson("""{"codigo":"CAF-01","nombre":"Cafetín","items":[{"categoria":"LUZ_EMERGENCIA","cantidad":1}]}"""))
    }

    @Test
    fun unQrDeLaAppConUnDatoCambiadoSeRechaza() {
        val qr = semilla.first { it.codigo == "PB-01" }.aJson()
        val json = JSONObject(qr)
        json.getJSONArray("items").getJSONObject(0).put("cantidad", 5)
        assertNull(PuntoControl.desdeJson(json.toString()))
        assertNull(PuntoControl.desdeJson(JSONObject(qr).put("nombre", "Otro lugar").toString()))
        assertNull(PuntoControl.desdeJson(JSONObject(qr).put("firma", "0000000000000000").toString()))
    }

    @Test
    fun laFirmaCoincideConLaDeLosQrDePrueba() {
        // Mismo valor que calcula entrenamiento/qr_prueba.py: si cambia la clave o el contenido firmado, los dos deben cambiar.
        assertEquals("8bc1378857eaa3da", JSONObject(semilla.first { it.codigo == "PB-01" }.aJson()).getString("firma"))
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

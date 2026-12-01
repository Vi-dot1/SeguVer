package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObstruccionTest {
    // Extintor de ejemplo: 35 de ancho por 100 de alto.
    private val esperada = 0.35

    @Test
    fun equipoCompletoNoEstaObstruido() {
        assertFalse(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 35.0, 100.0), esperada))
    }

    @Test
    fun tapadoMitadInferiorEstaObstruido() {
        // Solo se ve la mitad de arriba: 35 x 50, proporción 0.70, visibilidad 0.50.
        assertTrue(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 35.0, 50.0), esperada))
    }

    @Test
    fun tapadoMitadLateralEstaObstruido() {
        // Solo se ve la mitad izquierda: 17.5 x 100, proporción 0.175, visibilidad 0.50.
        assertTrue(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 17.5, 100.0), esperada))
    }

    @Test
    fun pocoTapadoNoEstaObstruido() {
        // Se ve el 80 % del alto: 35 x 80, proporción 0.4375, visibilidad 0.80.
        assertFalse(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 35.0, 80.0), esperada))
    }

    @Test
    fun tlEsNegativaSiFaltaAltoYPositivaSiFaltaAncho() {
        assertEquals(-1.0, Obstruccion.desviacionTl(obtenida = 0.70, esperada = 0.35), 1e-9)
        assertEquals(0.5, Obstruccion.desviacionTl(obtenida = 0.175, esperada = 0.35), 1e-9)
    }

    @Test
    fun soloBieYExtintorTienenProporcionEsperada() {
        assertEquals(Umbrales.PROP_ESPERADA_BIE, Obstruccion.propEsperada(ClaseDeteccion.BIE))
        assertEquals(Umbrales.PROP_ESPERADA_EXTINTOR, Obstruccion.propEsperada(ClaseDeteccion.EXTINTOR))
        assertNull(Obstruccion.propEsperada(ClaseDeteccion.LUZ_EMERGENCIA))
    }

    // --- Intersección de áreas ---

    private val equipo = Recuadro(0.0, 0.0, 40.0, 100.0) // área 4000

    @Test
    fun sinTocarseInterseccionEsCero() {
        assertEquals(0.0, Obstruccion.interseccion(equipo, Recuadro(100.0, 0.0, 140.0, 100.0)), 1e-9)
    }

    @Test
    fun mismoRecuadroIouEsUno() {
        assertEquals(1.0, Obstruccion.iou(equipo, equipo), 1e-9)
    }

    @Test
    fun cajaParcialDaIouYFraccionDistintos() {
        // Comparten 20 x 40 = 800. Unión = 4000 + 3600 - 800 = 6800.
        val caja = Recuadro(20.0, 60.0, 80.0, 120.0)
        assertEquals(800.0, Obstruccion.interseccion(equipo, caja), 1e-9)
        assertEquals(800.0 / 6800.0, Obstruccion.iou(equipo, caja), 1e-9)
        assertEquals(0.20, Obstruccion.fraccionCubierta(equipo, caja), 1e-9)
    }

    @Test
    fun cajaGrandeTapaTodoAunqueIouSeaBajo() {
        // Por esto la regla usa fraccionCubierta y no IoU.
        val cajaGrande = Recuadro(-100.0, -100.0, 200.0, 300.0)
        assertEquals(1.0, Obstruccion.fraccionCubierta(equipo, cajaGrande), 1e-9)
        assertTrue(Obstruccion.iou(equipo, cajaGrande) < 0.1)
    }

    // --- Regla de obstrucción por obstáculos ---

    @Test
    fun sinObstaculosNoEstaTapado() {
        assertEquals(0.0, Obstruccion.mayorFraccionCubierta(equipo, emptyList()), 1e-9)
        assertFalse(Obstruccion.estaTapadoPorObstaculo(equipo, emptyList()))
    }

    @Test
    fun tomaElObstaculoQueMasTapa() {
        val cajaChica = Recuadro(0.0, 90.0, 40.0, 100.0) // tapa 10 %
        val silla = Recuadro(0.0, 60.0, 40.0, 100.0) // tapa 40 %
        assertEquals(0.40, Obstruccion.mayorFraccionCubierta(equipo, listOf(cajaChica, silla)), 1e-9)
        assertTrue(Obstruccion.estaTapadoPorObstaculo(equipo, listOf(cajaChica, silla)))
    }

    @Test
    fun pocoTapadoPorObstaculoNoEstaObstruido() {
        val cajaChica = Recuadro(0.0, 90.0, 40.0, 100.0) // tapa 10 %
        assertFalse(Obstruccion.estaTapadoPorObstaculo(equipo, listOf(cajaChica)))
    }

    // --- Los dos métodos juntos ---

    private fun det(clase: ClaseDeteccion, r: Recuadro) = Deteccion(clase, 0.9f, r)

    // Gabinete completo de frente: 123 x 100, proporción igual a la esperada.
    private val gabinete = Recuadro(0.0, 0.0, Umbrales.PROP_ESPERADA_BIE * 100, 100.0)

    @Test
    fun bieLibreNoEstaObstruidoEnCaptura() {
        val bie = det(ClaseDeteccion.BIE, gabinete)
        assertFalse(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie)))
    }

    @Test
    fun recuadroRecortadoBastaAunqueNoHayaObstaculos() {
        // Tapado abajo por algo que el modelo no reconoce: se ve el 40 % del alto, visibilidad 0.40.
        val bie = det(ClaseDeteccion.BIE, Recuadro(0.0, 0.0, Umbrales.PROP_ESPERADA_BIE * 100, 40.0))
        assertTrue(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie)))
    }

    @Test
    fun lasClasesQueNoSonObstaculoNoTapan() {
        // Un pulsador encima del gabinete no cuenta como obstáculo.
        val bie = det(ClaseDeteccion.BIE, gabinete)
        val pulsador = det(ClaseDeteccion.PULSADOR, gabinete)
        assertFalse(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie, pulsador)))
    }

    @Test
    fun obstaculoDetectadoDelanteObstruyeAunqueElRecuadroEsteCompleto() {
        // Un tacho delante de la mitad inferior del gabinete: la forma del recuadro es normal, pero el obstáculo tapa 50 %.
        val bie = det(ClaseDeteccion.BIE, gabinete)
        val tacho = det(ClaseDeteccion.OBSTACULO, Recuadro(0.0, 50.0, Umbrales.PROP_ESPERADA_BIE * 100, 100.0))
        assertTrue(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie, tacho)))
    }

    @Test
    fun obstaculoAlLadoNoObstruye() {
        // El tacho está junto al gabinete, sin superponerse.
        val bie = det(ClaseDeteccion.BIE, gabinete)
        val tacho = det(ClaseDeteccion.OBSTACULO, Recuadro(200.0, 50.0, 260.0, 100.0))
        assertFalse(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie, tacho)))
    }

    @Test
    fun claseSinProporcionNoSeValidaPorForma() {
        // Una luz de emergencia no tiene proporción esperada: cualquier forma pasa.
        val luz = det(ClaseDeteccion.LUZ_EMERGENCIA, Recuadro(0.0, 0.0, 300.0, 20.0))
        assertFalse(Obstruccion.estaObstruidoEnCaptura(luz, listOf(luz)))
    }
}

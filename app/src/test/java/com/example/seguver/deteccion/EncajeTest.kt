package com.example.seguver.deteccion

import org.junit.Assert.assertEquals
import org.junit.Test

class EncajeTest {

    // --- Estirado (así se entrenó FireDetectorV1) ---

    @Test
    fun estiradoLlenaElCuadradoSinBarras() {
        // 1080 x 1920 se deforma a 512 x 512: cada eje con su propia escala.
        val e = Encaje.estirado(ancho = 1080, alto = 1920, lado = 512)
        assertEquals(512, e.anchoEscalado)
        assertEquals(512, e.altoEscalado)
        assertEquals(0, e.dx)
        assertEquals(0, e.dy)
    }

    @Test
    fun estiradoDeshaceCadaEjePorSeparado() {
        // El centro y la esquina de la entrada caen en el centro y la esquina de la foto.
        val e = Encaje.estirado(ancho = 1080, alto = 1920, lado = 512)
        assertEquals(540.0, e.xAFoto(256.0), 1e-9)
        assertEquals(960.0, e.yAFoto(256.0), 1e-9)
        assertEquals(1080.0, e.xAFoto(512.0), 1e-9)
    }

    // --- Con barras (para un modelo entrenado con "Fit") ---

    @Test
    fun fotoAnchaLlevaBarrasArribaYAbajo() {
        // 1024 x 512 en un cuadrado de 512: se achica a la mitad (512 x 256) y sobran 256 de alto.
        val e = Encaje.conBarras(ancho = 1024, alto = 512, lado = 512)
        assertEquals(0.5, e.escalaX, 1e-9)
        assertEquals(0.5, e.escalaY, 1e-9)
        assertEquals(512, e.anchoEscalado)
        assertEquals(256, e.altoEscalado)
        assertEquals(0, e.dx)
        assertEquals(128, e.dy)
    }

    @Test
    fun fotoAltaLlevaBarrasALosCostados() {
        // 1080 x 1920 (teléfono vertical): escala 512/1920, queda de 288 x 512.
        val e = Encaje.conBarras(ancho = 1080, alto = 1920, lado = 512)
        assertEquals(288, e.anchoEscalado)
        assertEquals(512, e.altoEscalado)
        assertEquals(112, e.dx)
        assertEquals(0, e.dy)
    }

    @Test
    fun conBarrasDeshaceElRellenoAlVolverALaFoto() {
        // El centro de la entrada (256, 256) es el centro de la foto (512, 256).
        val e = Encaje.conBarras(ancho = 1024, alto = 512, lado = 512)
        assertEquals(512.0, e.xAFoto(256.0), 1e-9)
        assertEquals(256.0, e.yAFoto(256.0), 1e-9)
        // El borde superior de la foto empieza debajo de la barra (y = 128 en la entrada).
        assertEquals(0.0, e.yAFoto(128.0), 1e-9)
    }

    @Test
    fun fotoCuadradaEsIgualEnLosDosEncajes() {
        val barras = Encaje.conBarras(ancho = 512, alto = 512, lado = 512)
        val estirado = Encaje.estirado(ancho = 512, alto = 512, lado = 512)
        assertEquals(estirado, barras)
    }
}

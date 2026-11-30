package com.example.seguver.deteccion

import org.junit.Assert.assertEquals
import org.junit.Test

class RellenoTest {

    @Test
    fun fotoAnchaLlevaBarrasArribaYAbajo() {
        // 1024 x 512 en un cuadrado de 512: se achica a la mitad (512 x 256) y sobran 256 de alto.
        val r = Relleno.para(ancho = 1024, alto = 512, lado = 512)
        assertEquals(0.5, r.escala, 1e-9)
        assertEquals(512, r.anchoEscalado)
        assertEquals(256, r.altoEscalado)
        assertEquals(0, r.dx)
        assertEquals(128, r.dy)
    }

    @Test
    fun fotoAltaLlevaBarrasALosCostados() {
        // 1080 x 1920 (teléfono vertical): escala 512/1920, queda de 288 x 512.
        val r = Relleno.para(ancho = 1080, alto = 1920, lado = 512)
        assertEquals(288, r.anchoEscalado)
        assertEquals(512, r.altoEscalado)
        assertEquals(112, r.dx)
        assertEquals(0, r.dy)
    }

    @Test
    fun deshaceElRellenoAlVolverALaFoto() {
        // El centro de la entrada (256, 256) es el centro de la foto (512, 256).
        val r = Relleno.para(ancho = 1024, alto = 512, lado = 512)
        assertEquals(512.0, r.xAFoto(256.0), 1e-9)
        assertEquals(256.0, r.yAFoto(256.0), 1e-9)
        // El borde superior de la foto empieza debajo de la barra (y = 128 en la entrada).
        assertEquals(0.0, r.yAFoto(128.0), 1e-9)
    }

    @Test
    fun fotoCuadradaNoLlevaBarras() {
        val r = Relleno.para(ancho = 512, alto = 512, lado = 512)
        assertEquals(0, r.dx)
        assertEquals(0, r.dy)
        assertEquals(100.0, r.xAFoto(100.0), 1e-9)
    }
}

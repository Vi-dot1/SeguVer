package com.example.seguver.procesamiento

import com.example.seguver.deteccion.MedidaColor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LuzPilotoTest {

    @Test
    fun encendidaSiSuperaLaFraccion() {
        assertTrue(LuzPiloto.estaEncendida(MedidaColor(fraccionEnRango = 0.10, brilloMedio = 200.0)))
    }

    @Test
    fun encendidaJustoEnElUmbral() {
        assertTrue(LuzPiloto.estaEncendida(MedidaColor(Umbrales.PILOTO_FRACCION_MIN, brilloMedio = 200.0)))
    }

    @Test
    fun apagadaSiNoLlega() {
        assertFalse(LuzPiloto.estaEncendida(MedidaColor(fraccionEnRango = 0.01, brilloMedio = 200.0)))
    }
}

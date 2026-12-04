package com.example.seguver.procesamiento

import com.example.seguver.deteccion.MedidaColor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LuzPilotoTest {

    // 0.0064 es lo que mide la foto real del 03-12 con el piloto encendido.
    @Test
    fun pilotoRealEncendidoQuedaEncendido() {
        assertTrue(LuzPiloto.estaEncendida(MedidaColor(fraccionEnRango = 0.0064, brilloMedio = 200.0)))
    }

    @Test
    fun encendidaJustoEnElUmbral() {
        assertTrue(LuzPiloto.estaEncendida(MedidaColor(Umbrales.PILOTO_FRACCION_MIN, brilloMedio = 200.0)))
    }

    @Test
    fun apagadaSinVerde() {
        assertFalse(LuzPiloto.estaEncendida(MedidaColor(fraccionEnRango = 0.0, brilloMedio = 200.0)))
    }
}

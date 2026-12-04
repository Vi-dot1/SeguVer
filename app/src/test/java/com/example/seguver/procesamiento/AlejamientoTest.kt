package com.example.seguver.procesamiento

import org.junit.Assert.assertEquals
import org.junit.Test

class AlejamientoTest {

    @Test
    fun moverseFrenteAlEquipoParaEncuadrarNoAvisa() {
        assertEquals(Alejamiento.EN_EL_PUNTO, alejamiento(distanciaM = 3f, cambioAlturaM = 0.4f))
    }

    @Test
    fun caminarMasQueElLimiteAvisaQueSeAlejo() {
        assertEquals(Alejamiento.LEJOS, alejamiento(Umbrales.PDR_DISTANCIA_MAX + 1f, 0f))
    }

    @Test
    fun subirOBajarUnPisoAvisaAunqueSeCaminePoco() {
        assertEquals(Alejamiento.OTRO_PISO, alejamiento(distanciaM = 4f, cambioAlturaM = 3f))
        assertEquals(Alejamiento.OTRO_PISO, alejamiento(distanciaM = 4f, cambioAlturaM = -3f))
    }
}

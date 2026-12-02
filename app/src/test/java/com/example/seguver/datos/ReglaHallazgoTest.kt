package com.example.seguver.datos

import org.junit.Assert.assertEquals
import org.junit.Test

class ReglaHallazgoTest {

    @Test
    fun cadaCategoriaTieneUnaAusenciaYUnIncompleto() {
        // ausente() e incompleto() usan first: si falta la regla de una categoría, la conciliación se cae.
        for (c in Categoria.entries) {
            assertEquals("AUSENCIA de $c", 1, ReglaHallazgo.entries.count { it.categoria == c && it.tipoHallazgo == TipoHallazgo.AUSENCIA })
            assertEquals("INCOMPLETO de $c", 1, ReglaHallazgo.entries.count { it.categoria == c && it.tipoHallazgo == TipoHallazgo.INCOMPLETO })
        }
    }

    @Test
    fun lasReglasDeCondicionSonDeSuCategoriaYDeTipoCondicion() {
        for (c in Categoria.entries) {
            for (regla in listOfNotNull(ReglaHallazgo.obstruido(c), ReglaHallazgo.sinSenalizacion(c))) {
                assertEquals(c, regla.categoria)
                assertEquals(TipoHallazgo.CONDICION, regla.tipoHallazgo)
            }
        }
    }
}

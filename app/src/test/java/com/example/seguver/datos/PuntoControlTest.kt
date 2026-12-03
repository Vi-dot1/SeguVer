package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado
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
}

package com.example.seguver.ui.prueba

import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.ui.camara.CuadroAnalizado

/** Una foto analizada y conciliada contra el inventario de prueba: se guarda para poder congelarla y leer los números con calma. */
data class ResultadoPrueba(val cuadro: CuadroAnalizado, val conciliacion: ResultadoConciliacion)

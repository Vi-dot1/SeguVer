package com.example.seguver.datos

import com.example.seguver.conciliacion.EquipoEsperado

/**
 * Un punto de control y lo que debe haber en él. En la demo llega en el JSON del QR pegado en la pared.
 * ubicacion: el edificio o sede; agrupa los puntos en la tabla ubicacion.
 */
data class PuntoControl(
    val codigo: String,
    val nombre: String,
    val equipos: List<EquipoEsperado>,
    val ubicacion: String = "Campus",
) {
    init {
        // La base guarda un renglón por punto y categoría; dos renglones de EXTINTOR se escriben como uno con cantidad 2.
        require(equipos.map { it.categoria }.toSet().size == equipos.size) { "El punto $codigo repite una categoría" }
    }
}

/**
 * Puntos de ejemplo mientras no esté la lectura del QR (`leerPunto`). Cuando esté, la pantalla de escanear
 * arma el PuntoControl desde el QR y esta lista se borra.
 */
object PuntosDemo {
    val lista = listOf(
        PuntoControl(
            "CE-01", "Control de Estudios",
            listOf(
                EquipoEsperado(1, Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
                EquipoEsperado(2, Categoria.ALARMA, cantidad = 1, requiereSenalizacion = false),
            ),
        ),
        PuntoControl(
            "BIB-01", "Biblioteca, entrada",
            listOf(
                EquipoEsperado(3, Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
                EquipoEsperado(4, Categoria.LUZ_EMERGENCIA, cantidad = 1, requiereSenalizacion = false),
            ),
        ),
        PuntoControl(
            "CAF-01", "Cafetín",
            listOf(
                EquipoEsperado(5, Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
                EquipoEsperado(6, Categoria.SALIDA, cantidad = 1, requiereSenalizacion = false),
            ),
        ),
    )

    fun buscar(codigo: String): PuntoControl? = lista.find { it.codigo == codigo }
}

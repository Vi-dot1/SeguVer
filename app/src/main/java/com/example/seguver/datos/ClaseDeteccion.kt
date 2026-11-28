package com.example.seguver.datos

/**
 * Etiquetas que reconoce el modelo (ver docs/base-de-datos.md, «Clases de detección»).
 * Debe ser copia exacta de dataset/data.yaml: si cambia el dataset, cambia este enum en el mismo commit.
 * La salida del modelo se convierte por nombre (assets/modelo/etiquetas.txt), no por índice.
 */
enum class ClaseDeteccion(val categoria: Categoria?, val esObstaculo: Boolean = false) {
    EXTINTOR(Categoria.EXTINTOR),
    SENAL_EXTINTOR(null),
    BIE_CERRADO(Categoria.BIE),
    BIE_ABIERTO(Categoria.BIE),
    PULSADOR(Categoria.ALARMA),
    DIFUSOR(Categoria.ALARMA),
    LUZ_EMERGENCIA(Categoria.LUZ_EMERGENCIA),
    LETRERO_SALIDA(null),
    PUERTA_SALIDA(Categoria.SALIDA),
    CERRADURA(null),
    CAJA(null, esObstaculo = true),
    MOBILIARIO(null, esObstaculo = true),
    VEHICULO(null, esObstaculo = true),
}

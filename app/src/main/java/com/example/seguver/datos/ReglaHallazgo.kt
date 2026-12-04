package com.example.seguver.datos

// Decide el resultado de la inspección: solo INCOMPLETO → PARCIAL; AUSENCIA o CONDICION → NO_CONFORME.
enum class TipoHallazgo {
    AUSENCIA, INCOMPLETO, CONDICION
}

enum class Criticidad {
    BAJA, MEDIA, ALTA, CRITICA
}

enum class ResultadoInspeccion {
    CONFORME, PARCIAL, NO_CONFORME
}

/** Cada hallazgo con su norma y criticidad (docs/base-de-datos.md, «Enums»). No se crea un hallazgo sin regla. */
enum class ReglaHallazgo(
    val categoria: Categoria,
    val tipoHallazgo: TipoHallazgo,
    val descripcion: String,
    val norma: String,
    val criticidad: Criticidad,
) {
    EXTINTOR_AUSENTE(Categoria.EXTINTOR, TipoHallazgo.AUSENCIA, "No hay extintor en este punto", "COVENIN 1040 / NFPA 10", Criticidad.ALTA),
    EXTINTOR_INCOMPLETO(Categoria.EXTINTOR, TipoHallazgo.INCOMPLETO, "Hay menos extintores de los esperados", "COVENIN 1040 / NFPA 10", Criticidad.MEDIA),
    EXTINTOR_OBSTRUIDO(Categoria.EXTINTOR, TipoHallazgo.CONDICION, "Acceso al extintor obstruido", "COVENIN 1040 / NFPA 10", Criticidad.ALTA),
    EXTINTOR_SIN_SENAL(Categoria.EXTINTOR, TipoHallazgo.CONDICION, "No hay una señalización de que hay un extintor", "COVENIN 1040 / NFPA 10", Criticidad.MEDIA),
    EXTINTOR_ALTURA_FUERA_NORMA(Categoria.EXTINTOR, TipoHallazgo.CONDICION, "Extintor en el suelo o fuera del rango de altura", "COVENIN 1040 / NFPA 10", Criticidad.MEDIA),

    BIE_AUSENTE(Categoria.BIE, TipoHallazgo.AUSENCIA, "No hay gabinete BIE en este punto", "NFPA 14", Criticidad.ALTA),
    BIE_INCOMPLETO(Categoria.BIE, TipoHallazgo.INCOMPLETO, "Hay menos gabinetes BIE de los esperados", "NFPA 14", Criticidad.MEDIA),
    BIE_OBSTRUIDO(Categoria.BIE, TipoHallazgo.CONDICION, "Gabinete BIE bloqueado", "NFPA 14", Criticidad.ALTA),
    BIE_ABIERTO(Categoria.BIE, TipoHallazgo.CONDICION, "Puerta abierta o gabinete vacío", "NFPA 14", Criticidad.ALTA),

    ALARMA_AUSENTE(Categoria.ALARMA, TipoHallazgo.AUSENCIA, "No hay pulsador en este punto", "NFPA 72", Criticidad.ALTA),
    ALARMA_INCOMPLETO(Categoria.ALARMA, TipoHallazgo.INCOMPLETO, "Hay menos pulsadores de los esperados", "NFPA 72", Criticidad.MEDIA),
    ALARMA_OBSTRUIDA(Categoria.ALARMA, TipoHallazgo.CONDICION, "Pulsador no visible o no accesible", "NFPA 72", Criticidad.ALTA),

    LUZ_AUSENTE(Categoria.LUZ_EMERGENCIA, TipoHallazgo.AUSENCIA, "No hay luz de emergencia en este punto", "NFPA 101", Criticidad.MEDIA),
    LUZ_INCOMPLETO(Categoria.LUZ_EMERGENCIA, TipoHallazgo.INCOMPLETO, "Hay menos luces de emergencia de las esperadas", "NFPA 101", Criticidad.BAJA),
    LUZ_PILOTO_APAGADO(Categoria.LUZ_EMERGENCIA, TipoHallazgo.CONDICION, "Indicador piloto de carga apagado", "NFPA 101", Criticidad.MEDIA),

    SALIDA_AUSENTE(Categoria.SALIDA, TipoHallazgo.AUSENCIA, "No se detecta la salida de emergencia", "COVENIN 810 / NFPA 101", Criticidad.CRITICA),
    SALIDA_INCOMPLETO(Categoria.SALIDA, TipoHallazgo.INCOMPLETO, "Hay menos salidas de las esperadas", "COVENIN 810 / NFPA 101", Criticidad.ALTA),
    SALIDA_OBSTRUIDA(Categoria.SALIDA, TipoHallazgo.CONDICION, "La salida está siendo obstruida", "COVENIN 810 / NFPA 101", Criticidad.CRITICA),
    SALIDA_SIN_SENALIZACION(Categoria.SALIDA, TipoHallazgo.CONDICION, "No hay señalización de la salida de emergencia", "COVENIN 810 / NFPA 101", Criticidad.ALTA),
    SALIDA_CON_CERRADURA(Categoria.SALIDA, TipoHallazgo.CONDICION, "Cerradura o candado visible", "COVENIN 810 / NFPA 101", Criticidad.CRITICA);

    companion object {
        // Cada categoría tiene exactamente una regla de AUSENCIA y una de INCOMPLETO (lo comprueba ReglaHallazgoTest).
        fun ausente(c: Categoria) = entries.first { it.categoria == c && it.tipoHallazgo == TipoHallazgo.AUSENCIA }
        fun incompleto(c: Categoria) = entries.first { it.categoria == c && it.tipoHallazgo == TipoHallazgo.INCOMPLETO }

        fun obstruido(c: Categoria): ReglaHallazgo? = when (c) {
            Categoria.EXTINTOR -> EXTINTOR_OBSTRUIDO
            Categoria.BIE -> BIE_OBSTRUIDO
            Categoria.ALARMA -> ALARMA_OBSTRUIDA
            Categoria.SALIDA -> SALIDA_OBSTRUIDA
            Categoria.LUZ_EMERGENCIA -> null // no hay regla de luz obstruida
        }

        fun sinSenalizacion(c: Categoria): ReglaHallazgo? = when (c) {
            Categoria.EXTINTOR -> EXTINTOR_SIN_SENAL
            Categoria.SALIDA -> SALIDA_SIN_SENALIZACION
            else -> null
        }
    }
}

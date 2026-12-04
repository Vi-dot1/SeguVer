package com.example.seguver.datos

/**
 * Qué exige la norma de cada regla, en palabras simples, para que el informe diga por qué algo es un hallazgo.
 * Son paráfrasis de los requisitos generales; solo se citan cifras cuando la norma las fija (alturas, duración).
 * Está aparte de ReglaHallazgo para no alargar cada entrada; el `when` sin `else` obliga a escribir el requisito
 * de toda regla nueva (si falta uno, no compila).
 */
val ReglaHallazgo.requisito: String
    get() = when (this) {
        ReglaHallazgo.EXTINTOR_AUSENTE ->
            "Los extintores deben estar instalados en los lugares asignados, en la cantidad que corresponde al riesgo del área."
        ReglaHallazgo.EXTINTOR_INCOMPLETO ->
            "Debe estar la cantidad de extintores prevista para el área; ninguno puede faltar de su ubicación."
        ReglaHallazgo.EXTINTOR_OBSTRUIDO ->
            "Los extintores deben estar visibles y con acceso libre de obstáculos en todo momento."
        ReglaHallazgo.EXTINTOR_SIN_SENAL ->
            "La ubicación del extintor debe estar señalizada para que se identifique a distancia."
        ReglaHallazgo.EXTINTOR_ALTURA_FUERA_NORMA ->
            "El extintor va colgado o en gabinete, sin apoyarse en el suelo: a no más de 1,53 m del piso (extintores de hasta 18 kg) y a no menos de 10 cm."
        ReglaHallazgo.BIE_AUSENTE ->
            "Cada gabinete de manguera previsto debe estar instalado en su lugar."
        ReglaHallazgo.BIE_INCOMPLETO ->
            "Deben estar todos los gabinetes de manguera previstos para cubrir el área."
        ReglaHallazgo.BIE_OBSTRUIDO ->
            "Los gabinetes y conexiones de manguera deben estar visibles y accesibles, sin obstrucciones."
        ReglaHallazgo.BIE_ABIERTO ->
            "El gabinete debe estar cerrado y con la manguera y sus accesorios completos, listo para usarse."
        ReglaHallazgo.ALARMA_AUSENTE ->
            "Debe haber pulsadores manuales de alarma en las rutas de evacuación, a no más de 1,5 m de cada salida."
        ReglaHallazgo.ALARMA_INCOMPLETO ->
            "Deben estar todos los pulsadores de alarma previstos para el área."
        ReglaHallazgo.ALARMA_OBSTRUIDA ->
            "Los pulsadores deben estar visibles y sin obstrucciones, con el accionador entre 1,07 m y 1,22 m del piso."
        ReglaHallazgo.LUZ_AUSENTE ->
            "Las rutas de evacuación deben tener alumbrado de emergencia que se encienda solo al fallar la energía y dure al menos 90 minutos."
        ReglaHallazgo.LUZ_INCOMPLETO ->
            "Deben estar todas las luces de emergencia previstas para iluminar la ruta de evacuación."
        ReglaHallazgo.LUZ_PILOTO_APAGADO ->
            "El alumbrado de emergencia debe mantenerse listo para funcionar: el indicador de carga encendido muestra que la batería recibe energía."
        ReglaHallazgo.SALIDA_AUSENTE ->
            "Cada área debe contar con las salidas de emergencia previstas, disponibles para evacuar."
        ReglaHallazgo.SALIDA_INCOMPLETO ->
            "Deben estar disponibles todas las salidas de emergencia previstas para el área."
        ReglaHallazgo.SALIDA_OBSTRUIDA ->
            "Las salidas y sus rutas deben mantenerse libres de obstáculos en todo momento."
        ReglaHallazgo.SALIDA_SIN_SENALIZACION ->
            "Las salidas deben estar señalizadas con letreros visibles que indiquen el camino de evacuación."
        ReglaHallazgo.SALIDA_CON_CERRADURA ->
            "Las puertas de salida deben poder abrirse desde el lado de la evacuación sin llave ni esfuerzo especial."
    }

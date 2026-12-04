package com.example.seguver.conciliacion

import com.example.seguver.datos.Categoria
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.datos.ReglaHallazgo
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import com.example.seguver.procesamiento.ElementoEvaluado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConciliacionTest {

    private fun elemento(
        clase: ClaseDeteccion,
        obstruido: Boolean = false,
        senalizado: Boolean? = null,
        pilotoEncendido: Boolean? = null,
    ) = ElementoEvaluado(
        deteccion = Deteccion(clase, 0.9f, Recuadro(0.0, 0.0, 48.0, 100.0)),
        visibilidad = null,
        obstruido = obstruido,
        fraccionPiloto = null,
        pilotoEncendido = pilotoEncendido,
        senalizado = senalizado,
    )

    private fun captura(id: Long, vararg elementos: ElementoEvaluado) = CapturaEvaluada(id, elementos.toList())

    private fun extintores(cantidad: Int, requiereSenalizacion: Boolean = false) =
        EquipoEsperado(id = 1, categoria = Categoria.EXTINTOR, cantidad = cantidad, requiereSenalizacion = requiereSenalizacion)

    private fun reglas(r: ResultadoConciliacion) = r.hallazgos.map { it.regla }

    @Test
    fun sinElEquipoEnNingunaFotoEsAusenteSinEvidencia() {
        val r = Conciliacion.conciliar(listOf(extintores(1)), listOf(captura(10), captura(11)))
        assertEquals(listOf(ReglaHallazgo.EXTINTOR_AUSENTE), reglas(r))
        assertNull(r.hallazgos.single().capturaId)
        assertEquals(ResultadoInspeccion.NO_CONFORME, r.resultado)
    }

    @Test
    fun menosDeLosEsperadosEsIncompletoYParcial() {
        val r = Conciliacion.conciliar(listOf(extintores(2)), listOf(captura(10, elemento(ClaseDeteccion.EXTINTOR))))
        assertEquals(listOf(ReglaHallazgo.EXTINTOR_INCOMPLETO), reglas(r))
        assertEquals(10L, r.hallazgos.single().capturaId)
        assertEquals(ResultadoInspeccion.PARCIAL, r.resultado)
    }

    @Test
    fun equipoCompletoLibreYSenalizadoEsConforme() {
        val r = Conciliacion.conciliar(
            listOf(extintores(1, requiereSenalizacion = true)),
            listOf(captura(10, elemento(ClaseDeteccion.EXTINTOR, senalizado = true))),
        )
        assertTrue(r.hallazgos.isEmpty())
        assertEquals(ResultadoInspeccion.CONFORME, r.resultado)
    }

    @Test
    fun lasCapturasNoSeSuman() {
        // Tres fotos del mismo extintor son un extintor, no tres.
        val fotos = (10L..12L).map { captura(it, elemento(ClaseDeteccion.EXTINTOR)) }
        val r = Conciliacion.conciliar(listOf(extintores(2)), fotos)
        assertEquals(listOf(ReglaHallazgo.EXTINTOR_INCOMPLETO), reglas(r))
    }

    @Test
    fun unaFotoPosteriorQuitaLaAusencia() {
        val r = Conciliacion.conciliar(listOf(extintores(1)), listOf(captura(10), captura(11, elemento(ClaseDeteccion.EXTINTOR))))
        assertTrue(r.hallazgos.isEmpty())
    }

    @Test
    fun dosEquiposObstruidosDanUnSoloHallazgo() {
        val foto = captura(
            10,
            elemento(ClaseDeteccion.EXTINTOR, obstruido = true),
            elemento(ClaseDeteccion.EXTINTOR, obstruido = true),
        )
        val r = Conciliacion.conciliar(listOf(extintores(2)), listOf(foto))
        assertEquals(listOf(ReglaHallazgo.EXTINTOR_OBSTRUIDO), reglas(r))
        assertEquals(10L, r.hallazgos.single().capturaId)
        assertEquals(ResultadoInspeccion.NO_CONFORME, r.resultado)
    }

    @Test
    fun letrerosYObstaculosNoCuentanComoInventario() {
        val salida = EquipoEsperado(id = 2, categoria = Categoria.SALIDA, cantidad = 1, requiereSenalizacion = true)
        val foto = captura(10, elemento(ClaseDeteccion.LETRERO_SALIDA), elemento(ClaseDeteccion.OBSTACULO))
        val r = Conciliacion.conciliar(listOf(salida), listOf(foto))
        assertEquals(listOf(ReglaHallazgo.SALIDA_AUSENTE), reglas(r))
    }

    @Test
    fun sinSenalSoloEsHallazgoSiElPuntoLaExige() {
        val foto = listOf(captura(10, elemento(ClaseDeteccion.EXTINTOR, senalizado = false)))
        assertTrue(Conciliacion.conciliar(listOf(extintores(1, requiereSenalizacion = false)), foto).hallazgos.isEmpty())
        assertEquals(
            listOf(ReglaHallazgo.EXTINTOR_SIN_SENAL),
            reglas(Conciliacion.conciliar(listOf(extintores(1, requiereSenalizacion = true)), foto)),
        )
    }

    @Test
    fun pilotoApagadoEsHallazgoDeLaLuz() {
        val luz = EquipoEsperado(id = 3, categoria = Categoria.LUZ_EMERGENCIA, cantidad = 1, requiereSenalizacion = false)
        val foto = captura(10, elemento(ClaseDeteccion.LUZ_EMERGENCIA, pilotoEncendido = false))
        assertEquals(listOf(ReglaHallazgo.LUZ_PILOTO_APAGADO), reglas(Conciliacion.conciliar(listOf(luz), listOf(foto))))
    }

    @Test
    fun cadaEquipoSeConciliaPorSuCuenta() {
        // Punto con extintor y pulsador: el extintor está, el pulsador no (por ejemplo, tapado del todo por una mano).
        val pulsador = EquipoEsperado(id = 4, categoria = Categoria.ALARMA, cantidad = 1, requiereSenalizacion = false)
        val r = Conciliacion.conciliar(listOf(extintores(1), pulsador), listOf(captura(10, elemento(ClaseDeteccion.EXTINTOR))))
        assertEquals(listOf(Hallazgo(equipoId = 4, regla = ReglaHallazgo.ALARMA_AUSENTE, capturaId = null)), r.hallazgos)
    }

    @Test
    fun detectadosEsElMaximoEnUnaFotoYCeroSiNoAparece() {
        val fotos = listOf(
            captura(10, elemento(ClaseDeteccion.EXTINTOR)),
            captura(11, elemento(ClaseDeteccion.EXTINTOR), elemento(ClaseDeteccion.EXTINTOR)),
        )
        assertEquals(2, Conciliacion.detectados(fotos, Categoria.EXTINTOR))
        assertEquals(0, Conciliacion.detectados(fotos, Categoria.ALARMA))
    }

    @Test
    fun incompletoConUnaCondicionEsNoConforme() {
        // PARCIAL es solo cuando lo único que falla es la cantidad.
        val r = Conciliacion.conciliar(
            listOf(extintores(2)),
            listOf(captura(10, elemento(ClaseDeteccion.EXTINTOR, obstruido = true))),
        )
        assertEquals(listOf(ReglaHallazgo.EXTINTOR_INCOMPLETO, ReglaHallazgo.EXTINTOR_OBSTRUIDO), reglas(r))
        assertEquals(ResultadoInspeccion.NO_CONFORME, r.resultado)
    }

    @Test
    fun senalSinEvaluarNoEsHallazgo() {
        // senalizado = null: la validación no aplicó (no se pudo medir); solo `false` es incumplimiento.
        val r = Conciliacion.conciliar(
            listOf(extintores(1, requiereSenalizacion = true)),
            listOf(captura(10, elemento(ClaseDeteccion.EXTINTOR, senalizado = null))),
        )
        assertTrue(r.hallazgos.isEmpty())
    }

    @Test
    fun unaCondicionEnCualquierFotoEsHallazgoConEsaFotoDeEvidencia() {
        // Foto 10: el extintor libre. Foto 11: el mismo extintor con una silla delante. Las dos ven 1 extintor.
        val libre = captura(10, elemento(ClaseDeteccion.EXTINTOR))
        val tapado = captura(11, elemento(ClaseDeteccion.EXTINTOR, obstruido = true))
        for (orden in listOf(listOf(libre, tapado), listOf(tapado, libre))) {
            val r = Conciliacion.conciliar(listOf(extintores(1)), orden)
            assertEquals(listOf(Hallazgo(1, ReglaHallazgo.EXTINTOR_OBSTRUIDO, 11)), r.hallazgos)
        }
    }

    @Test
    fun laMismaCondicionEnVariasFotosDaUnSoloHallazgo() {
        val fotos = (10L..12L).map { captura(it, elemento(ClaseDeteccion.EXTINTOR, obstruido = true)) }
        val r = Conciliacion.conciliar(listOf(extintores(1)), fotos)
        assertEquals(listOf(Hallazgo(1, ReglaHallazgo.EXTINTOR_OBSTRUIDO, 10)), r.hallazgos)
    }

    @Test
    fun laSenalizacionSoloSeEvaluaSiElPuntoLaExige() {
        val conLetrero = EquipoEsperado(1, Categoria.EXTINTOR, 1, requiereSenalizacion = true)
        val sinLetrero = conLetrero.copy(requiereSenalizacion = false)
        assertTrue(ReglaHallazgo.EXTINTOR_SIN_SENAL in Conciliacion.reglasEvaluadas(conLetrero))
        assertFalse(ReglaHallazgo.EXTINTOR_SIN_SENAL in Conciliacion.reglasEvaluadas(sinLetrero))
    }

    @Test
    fun loQueLaAppNoMideNoCuentaComoEvaluado() {
        val reglas = Categoria.entries.flatMap { Conciliacion.reglasVerificables(it) }
        for (noMedida in listOf(ReglaHallazgo.EXTINTOR_ALTURA_FUERA_NORMA, ReglaHallazgo.BIE_ABIERTO, ReglaHallazgo.SALIDA_CON_CERRADURA)) {
            assertFalse(noMedida.name, noMedida in reglas)
        }
        assertEquals(
            listOf(ReglaHallazgo.LUZ_AUSENTE, ReglaHallazgo.LUZ_INCOMPLETO, ReglaHallazgo.LUZ_PILOTO_APAGADO),
            Conciliacion.reglasVerificables(Categoria.LUZ_EMERGENCIA),
        )
    }
}

package com.example.seguver.deteccion

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.seguver.datos.ClaseDeteccion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader

/**
 * Prueba la parte con OpenCV en un teléfono o emulador (en la JVM no carga): ./gradlew connectedAndroidTest
 *
 * Archivos que necesita; si faltan, el test se salta en vez de fallar:
 * - app/src/main/assets/modelo/seguver.onnx y etiquetas.txt (ver DetectorYolo)
 * - app/src/androidTest/assets/qr_prueba.png, extintor_frontal.jpg y sin_equipos.jpg
 */
@RunWith(AndroidJUnit4::class)
class DeteccionTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun cargarOpenCV() {
            check(OpenCVLoader.initLocal())
        }
    }

    private val instrumentacion = InstrumentationRegistry.getInstrumentation()
    private val contextoApp = instrumentacion.targetContext // assets de la app (el modelo)
    private val contextoTest = instrumentacion.context // assets de androidTest (las fotos)

    private fun existe(contexto: Context, ruta: String) =
        runCatching { contexto.assets.open(ruta).close() }.isSuccess

    private fun foto(nombre: String) =
        contextoTest.assets.open(nombre).use { BitmapFactory.decodeStream(it) }

    private fun detector(): DetectorYolo {
        assumeTrue("Falta el modelo en assets/modelo/", existe(contextoApp, "modelo/seguver.onnx"))
        return DetectorYolo(contextoApp)
    }

    @Test
    fun leeElQr() {
        assumeTrue(existe(contextoTest, "qr_prueba.png"))
        assertNotNull(LectorQr().leer(foto("qr_prueba.png")))
    }

    @Test
    fun detectaElExtintor() {
        assumeTrue(existe(contextoTest, "extintor_frontal.jpg"))
        val detecciones = detector().detectar(foto("extintor_frontal.jpg"))
        assertTrue(detecciones.any { it.clase == ClaseDeteccion.EXTINTOR })
    }

    @Test
    fun sinEquiposNoDetectaNada() {
        assumeTrue(existe(contextoTest, "sin_equipos.jpg"))
        assertEquals(emptyList<Deteccion>(), detector().detectar(foto("sin_equipos.jpg")))
    }
}

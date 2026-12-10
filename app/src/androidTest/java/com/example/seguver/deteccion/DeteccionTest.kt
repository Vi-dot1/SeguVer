package com.example.seguver.deteccion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.datos.PuntoControl
import com.example.seguver.ui.camara.evaluar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.QRCodeEncoder

/**
 * Prueba la parte con OpenCV en un teléfono o emulador (en la JVM no carga): ./gradlew connectedAndroidTest
 *
 * Usa el modelo de app/src/main/assets/modelo/ y las fotos de app/src/androidTest/assets/.
 * sin_equipos.jpg todavía no existe: ese test se salta en vez de fallar.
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

    private val detector by lazy { DetectorYolo(contextoApp) }

    @Test
    fun elQrGeneradoSeLeeYDevuelveElMismoPunto() {
        val puntos = listOf(
            // Con tildes: el JSON viaja en UTF-8 dentro del QR.
            PuntoControl("CAF-01", "Cafetín", listOf(EquipoEsperado(1, Categoria.LUZ_EMERGENCIA, 2, requiereSenalizacion = false)), "Sótano"),
            // El lector clásico de OpenCV no lee este QR: lo resuelve el de ArUco (ver LectorQr).
            PuntoControl(
                "PB-02", "Parte interna",
                listOf(
                    EquipoEsperado(1, Categoria.ALARMA, 1, requiereSenalizacion = false),
                    EquipoEsperado(2, Categoria.LUZ_EMERGENCIA, 2, requiereSenalizacion = false),
                ),
                "Planta baja",
            ),
        )
        val lector = LectorQr()
        for (punto in puntos) {
            val texto = lector.leer(generarQr(punto.aJson()))
            assertEquals(punto, texto?.let { PuntoControl.desdeJson(it) })
        }
    }

    // QR del formato nuevo (claro sobre negro), generado con:
    //   printf '1 : Pasillo del sótano\n\nEXTINTOR 1\nALARMA 1\nLUZ_EMERGENCIA 1' > qr.txt
    //   qrencode -l H -s 10 -m 4 -o qr.png -r qr.txt
    // y los colores invertidos (ImageOps.invert, Pillow) para que quede como los impresos.
    // Sin invertir la imagen ningún lector lo encuentra.
    @Test
    fun leeElQrImpresoInvertido() {
        val texto = LectorQr().leer(foto("qr_impreso_invertido.png"))
        assertEquals(1, texto?.let { PuntoControl.idDeQr(it) })
    }

    @Test
    fun sinQrDevuelveNull() {
        assertNull(LectorQr().leer(foto("manguera_frontal.png")))
    }

    @Test
    fun detectaLaMangueraDeFrente() {
        val detecciones = detector.detectar(foto("manguera_frontal.png"))
        assertTrue(detecciones.any { it.clase == ClaseDeteccion.BIE })
    }

    // Las dos fotos siguientes son de lugares que el modelo no vio al entrenar (partición de prueba, ver docs/modelo.md).

    @Test
    fun extintorConSuLetreroQuedaSenalizado() {
        val foto = foto("extintor_con_senal.jpg")
        val extintor = evaluar(foto, detector.detectar(foto)).first { it.deteccion.clase == ClaseDeteccion.EXTINTOR }
        assertEquals(true, extintor.senalizado)
    }

    @Test
    fun puertaDeSalidaConSuLetreroQuedaSenalizada() {
        val foto = foto("puerta_con_letrero.jpg")
        val puerta = evaluar(foto, detector.detectar(foto)).first { it.deteccion.clase == ClaseDeteccion.PUERTA_SALIDA }
        assertEquals(true, puerta.senalizado)
    }

    // Foto real del campus (03-12) con el piloto "NORMAL" encendido, reducida al 35 % sobre el color de la pared:
    // de cerca V4 no reconoce la luz (entrenó con luces lejanas). El centro del LED sale blanco; lo verde es el halo.
    @Test
    fun luzConPilotoVerdeQuedaEncendida() {
        val foto = foto("luz_piloto_encendido.jpg")
        val luz = evaluar(foto, detector.detectar(foto)).first { it.deteccion.clase == ClaseDeteccion.LUZ_EMERGENCIA }
        assertEquals(true, luz.pilotoEncendido)
    }

    @Test
    fun sinEquiposNoDetectaNada() {
        assumeTrue(existe(contextoTest, "sin_equipos.jpg"))
        assertEquals(emptyList<Deteccion>(), detector.detectar(foto("sin_equipos.jpg")))
    }
}

/**
 * Dibuja un QR con el codificador de OpenCV, solo para probar el lector: la app no genera QR (se usan los impresos).
 * 4 módulos de margen blanco, como piden los lectores; INTER_NEAREST agranda los módulos sin difuminarlos.
 */
private fun generarQr(texto: String, lado: Int = 800): Bitmap {
    val modulos = Mat()
    val conMargen = Mat()
    val grande = Mat()
    try {
        QRCodeEncoder.create().encode(texto, modulos)
        Core.copyMakeBorder(modulos, conMargen, 4, 4, 4, 4, Core.BORDER_CONSTANT, Scalar(255.0))
        Imgproc.resize(conMargen, grande, Size(lado.toDouble(), lado.toDouble()), 0.0, 0.0, Imgproc.INTER_NEAREST)
        val bitmap = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(grande, bitmap)
        return bitmap
    } finally {
        modulos.release()
        conMargen.release()
        grande.release()
    }
}

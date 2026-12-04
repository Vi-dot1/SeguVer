package com.example.seguver

import android.app.Application
import android.util.Log
import com.example.seguver.datos.AuditoriaRepositorio
import com.example.seguver.datos.CatalogoRepositorio
import com.example.seguver.datos.PuntoControl
import com.example.seguver.datos.bd.SeguVerBD
import com.example.seguver.deteccion.DetectorYolo
import com.example.seguver.reporte.GeneradorInforme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core

class SeguVerApp : Application() {

    // Una sola instancia para toda la app: cargar el modelo (100 MB) es lento.
    // lazy: se crea la primera vez que alguien lo pide, y quien lo pide debe hacerlo fuera del hilo principal.
    val detector: DetectorYolo by lazy { DetectorYolo(this) }

    // Una sola base para toda la app: Room recomienda no abrir dos conexiones al mismo archivo.
    private val bd: SeguVerBD by lazy { SeguVerBD.crear(this) }

    val catalogo: CatalogoRepositorio by lazy { CatalogoRepositorio(bd) }

    val auditorias: AuditoriaRepositorio by lazy { AuditoriaRepositorio(bd, filesDir, catalogo) }

    val informes: GeneradorInforme by lazy { GeneradorInforme(filesDir) }

    override fun onCreate() {
        super.onCreate()
        // OpenCV es C++: sin cargar sus .so, la primera llamada a OpenCV lanza UnsatisfiedLinkError.
        check(OpenCVLoader.initLocal()) { "No se pudieron cargar las librerías de OpenCV" }
        // OpenCV reparte cada inferencia entre todos los núcleos y deja sin CPU al hilo que dibuja la pantalla:
        // con los 4 núcleos del emulador, el 98 % de los cuadros de la interfaz tardaba más de 16 ms (44 ms de mediana).
        // Se dejan 2 núcleos libres para la interfaz y la vista previa.
        Core.setNumThreads(maxOf(1, Runtime.getRuntime().availableProcessors() - NUCLEOS_LIBRES))
        sembrarCatalogo()
    }

    // Vive lo mismo que la app: para trabajo que no debe cortarse al cerrar una pantalla (la siembra, borrar fotos).
    val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Qué punto abre cada QR impreso (el "id" del QR → el código del punto en la semilla). */
    val codigoPorIdQr: Map<Int, String> by lazy { PuntoControl.codigosPorIdQr(leerSemilla()) }

    private fun leerSemilla(): String = assets.open(RUTA_SEMILLA).bufferedReader().use { it.readText() }

    /** Carga en el catálogo los puntos de assets/seed (los del recorrido de Victor por el campus) si todavía no están. */
    private fun sembrarCatalogo() {
        alcance.launch {
            try {
                catalogo.sembrar(PuntoControl.listaDesdeJson(leerSemilla()))
            } catch (e: Exception) {
                Log.e("SeguVerApp", "No se pudo cargar la semilla del catálogo", e)
            }
        }
    }
}

private const val NUCLEOS_LIBRES = 2
private const val RUTA_SEMILLA = "seed/puntos_control.json"

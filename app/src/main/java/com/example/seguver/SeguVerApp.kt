package com.example.seguver

import android.app.Application
import com.example.seguver.datos.AuditoriaRepositorio
import com.example.seguver.datos.CatalogoRepositorio
import com.example.seguver.datos.bd.SeguVerBD
import com.example.seguver.deteccion.DetectorYolo
import com.example.seguver.reporte.GeneradorInforme
import org.opencv.android.OpenCVLoader

class SeguVerApp : Application() {

    // Una sola instancia para toda la app: cargar el modelo (100 MB) es lento.
    // lazy: se crea la primera vez que alguien lo pide, y quien lo pide debe hacerlo fuera del hilo principal.
    val detector: DetectorYolo by lazy { DetectorYolo(this) }

    // Una sola base para toda la app: Room recomienda no abrir dos conexiones al mismo archivo.
    private val bd: SeguVerBD by lazy { SeguVerBD.crear(this) }

    val catalogo: CatalogoRepositorio by lazy { CatalogoRepositorio(bd, filesDir) }

    val auditorias: AuditoriaRepositorio by lazy { AuditoriaRepositorio(bd, filesDir, catalogo) }

    val informes: GeneradorInforme by lazy { GeneradorInforme(filesDir) }

    override fun onCreate() {
        super.onCreate()
        // OpenCV es C++: sin cargar sus .so, la primera llamada a OpenCV lanza UnsatisfiedLinkError.
        check(OpenCVLoader.initLocal()) { "No se pudieron cargar las librerías de OpenCV" }
    }
}

package com.example.seguver

import android.app.Application
import org.opencv.android.OpenCVLoader

class SeguVerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // OpenCV es C++: sin cargar sus .so, la primera llamada a OpenCV lanza UnsatisfiedLinkError.
        check(OpenCVLoader.initLocal()) { "No se pudieron cargar las librerías de OpenCV" }
    }
}

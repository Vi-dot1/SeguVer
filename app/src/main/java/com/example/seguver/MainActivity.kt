package com.example.seguver

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.seguver.ui.SeguVerTema
import com.example.seguver.ui.prueba.PruebaPantalla

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SeguVerTema {
                // Por ahora la app abre directo en la pantalla de prueba del modelo.
                PruebaPantalla()
            }
        }
    }
}

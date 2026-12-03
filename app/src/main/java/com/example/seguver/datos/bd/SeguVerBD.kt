package com.example.seguver.datos.bd

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UbicacionEntidad::class, PuntoControlEntidad::class, InventarioEsperadoEntidad::class,
        AuditoriaEntidad::class, InspeccionPuntoEntidad::class, CapturaEvidenciaEntidad::class,
        DeteccionModeloEntidad::class, HallazgoEntidad::class,
    ],
    version = 1,
    // El esquema se exporta a app/schemas/ y se versiona (AGENTS.md §4).
    exportSchema = true,
)
abstract class SeguVerBD : RoomDatabase() {
    abstract fun auditorias(): AuditoriaDao

    companion object {
        fun crear(context: Context): SeguVerBD =
            Room.databaseBuilder(context, SeguVerBD::class.java, "seguver.db").build()
    }
}

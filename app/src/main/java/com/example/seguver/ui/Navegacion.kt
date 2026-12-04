package com.example.seguver.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.ui.auditoria.AuditoriaPantalla
import com.example.seguver.ui.escanear.EscanearPantalla
import com.example.seguver.ui.inicio.InicioPantalla
import com.example.seguver.ui.inspeccion.InspeccionPantalla
import com.example.seguver.ui.prueba.PruebaPantalla

/**
 * Recorrido:
 * inicio → auditoria → escanear (QR o lista) → inspeccion → de vuelta a auditoria.
 * «Escanear QR» del inicio apila auditoria y escanear de una vez: el recorrido sigue igual desde ahí.
 *
 * Los ViewModels leen los argumentos de la ruta ({auditoriaId}, {codigo}, metodo) con SavedStateHandle.
 */
@Composable
fun Navegacion() {

    val nav = rememberNavController()

    val idAuditoria = navArgument("auditoriaId") { type = NavType.LongType }
    NavHost(nav, startDestination = "inicio") {
        composable("inicio") {
            InicioPantalla(
                onAbrirAuditoria = { id -> nav.navigate("auditoria/$id") },
                // Al guardar el punto se vuelve a la auditoría, donde se ve el resumen y se saca el informe.
                onEscanear = { id ->
                    nav.navigate("auditoria/$id")
                    nav.navigate("escanear/$id")
                },
                onProbarModelo = { nav.navigate("prueba") },
            )
        }
        composable("auditoria/{auditoriaId}", listOf(idAuditoria)) {
            AuditoriaPantalla(
                onVolver = { nav.popBackStack() },
                onElegirPunto = { id -> nav.navigate("escanear/$id") },
            )
        }
        // Se saca "escanear" de la pila: al guardar o salir de la inspección se vuelve a la auditoría.
        val abrirInspeccion = { id: Long, codigo: String, metodo: MetodoAcceso ->
            nav.navigate("inspeccion/$id/$codigo?metodo=${metodo.name}") { popUpTo("escanear/{auditoriaId}") { inclusive = true } }
        }
        composable("escanear/{auditoriaId}", listOf(idAuditoria)) {
            EscanearPantalla(
                onVolver = { nav.popBackStack() },
                onPuntoElegido = abrirInspeccion,
            )
        }
        composable(
            "inspeccion/{auditoriaId}/{codigo}?metodo={metodo}",
            listOf(
                idAuditoria,
                navArgument("codigo") { type = NavType.StringType },
                navArgument("metodo") { type = NavType.StringType; defaultValue = MetodoAcceso.CODIGO.name },
            ),
        ) {
            InspeccionPantalla(
                onVolver = { nav.popBackStack() },
                onGuardado = { nav.popBackStack() },
            )
        }
        composable("prueba") { PruebaPantalla() }
    }
}

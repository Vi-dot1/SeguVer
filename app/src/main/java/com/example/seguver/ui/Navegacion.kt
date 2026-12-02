package com.example.seguver.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.seguver.ui.auditoria.AuditoriaPantalla
import com.example.seguver.ui.escanear.ElegirPuntoPantalla
import com.example.seguver.ui.inicio.InicioPantalla
import com.example.seguver.ui.inspeccion.InspeccionPantalla
import com.example.seguver.ui.prueba.PruebaPantalla

/**
 * Recorrido: inicio → auditoria → escanear (elegir punto) → inspeccion → de vuelta a auditoria.
 * Los ViewModels leen los argumentos de la ruta ({auditoriaId}, {codigo}) con SavedStateHandle.
 */
@Composable
fun Navegacion() {
    val nav = rememberNavController()
    val idAuditoria = navArgument("auditoriaId") { type = NavType.LongType }
    NavHost(nav, startDestination = "inicio") {
        composable("inicio") {
            InicioPantalla(
                onAbrirAuditoria = { id -> nav.navigate("auditoria/$id") },
                onProbarModelo = { nav.navigate("prueba") },
            )
        }
        composable("auditoria/{auditoriaId}", listOf(idAuditoria)) {
            AuditoriaPantalla(
                onVolver = { nav.popBackStack() },
                onElegirPunto = { id -> nav.navigate("escanear/$id") },
            )
        }
        composable("escanear/{auditoriaId}", listOf(idAuditoria)) {
            ElegirPuntoPantalla(
                onVolver = { nav.popBackStack() },
                onPuntoElegido = { id, codigo ->
                    // Se saca "escanear" de la pila: al guardar o salir de la inspección se vuelve a la auditoría.
                    nav.navigate("inspeccion/$id/$codigo") { popUpTo("escanear/{auditoriaId}") { inclusive = true } }
                },
            )
        }
        composable("inspeccion/{auditoriaId}/{codigo}", listOf(idAuditoria, navArgument("codigo") { type = NavType.StringType })) {
            InspeccionPantalla(
                onVolver = { nav.popBackStack() },
                onGuardado = { nav.popBackStack() },
            )
        }
        composable("prueba") { PruebaPantalla() }
    }
}

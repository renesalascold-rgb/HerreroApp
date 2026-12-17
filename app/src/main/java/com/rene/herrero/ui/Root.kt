package com.rene.herrero.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rene.herrero.data.AppStore
import com.rene.herrero.data.Updater

private data class Tab(val route: String, val label: String, val icon: ImageVector, val prefixes: List<String>)

private val tabs = listOf(
    Tab("proyectos", "Proyectos", HIcons.Table, listOf("proyectos", "ajustes")),
    Tab("plantillas", "Catálogo", HIcons.Chair, listOf("plantilla")),
    Tab("materiales", "Materiales", HIcons.Tubes, listOf("materiales")),
    Tab("guia", "Guía", HIcons.Mask, listOf("guia", "ajuste_soldadora")),
)

/** Colores de las barras de abajo: lo elegido lleva el amarillo del flexómetro. */
@Composable
fun barColors(): NavigationBarItemColors = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.taller.onTape,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.taller.tape,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun HerreroRoot(store: AppStore) {
    HerreroTheme(ThemeMode.from(store.settings.value.theme)) {
        val nav = rememberNavController()
        val context = LocalContext.current
        // Revisa en silencio si hay versión nueva al abrir la app
        val preview = LocalInspectionMode.current
        LaunchedEffect(Unit) {
            if (!store.updateChecked && !preview) {
                val r = Updater.latest()
                store.updateChecked = true
                if (r != null && r.versionCode > Updater.currentVersionCode(context)) store.update.value = r
            }
        }
        val entry by nav.currentBackStackEntryAsState()
        val current = entry?.destination?.route.orEmpty()
        val editor = current.startsWith("editor")
        // Al ponerle medidas a un mueble o dentro de un proyecto, la barra de abajo es de esa pantalla
        val showBar = tabs.any { it.route == current } || current == "ajustes" || current == "ajuste_soldadora" || current.startsWith("guia/")
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                colors = barColors(),
                                selected = tab.prefixes.any { current.startsWith(it) },
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            // El editor trae su propia barra, que llega hasta la orilla de la pantalla
            val inner = if (editor) PaddingValues(top = padding.calculateTopPadding()) else padding
            NavHost(
                nav, startDestination = "proyectos",
                modifier = Modifier.padding(inner).consumeWindowInsets(inner).imePadding(),
                enterTransition = { fadeIn(tween(180)) }, exitTransition = { fadeOut(tween(120)) },
                popEnterTransition = { fadeIn(tween(180)) }, popExitTransition = { fadeOut(tween(120)) },
            ) {
                composable("proyectos") {
                    ProjectsScreen(
                        store,
                        onOpen = { id -> nav.navigate("editor/$id") },
                        onTemplates = { nav.navigate("plantillas") { launchSingleTop = true } },
                        onTemplate = { id -> nav.navigate("plantilla/$id") },
                        onSettings = { nav.navigate("ajustes") },
                    )
                }
                composable("plantillas") {
                    TemplatesScreen(store) { id -> nav.navigate("plantilla/$id") }
                }
                composable("plantilla/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    TemplateConfigScreen(
                        store,
                        it.arguments?.getString("id").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onCreated = { designId ->
                            // Al regresar del proyecto nuevo se cae en Proyectos, donde ya aparece
                            nav.navigate("editor/$designId") { popUpTo(nav.graph.findStartDestination().id) }
                        },
                    )
                }
                composable("editor/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    EditorScreen(
                        store,
                        it.arguments?.getString("id").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onPrices = { nav.navigate("materiales") { launchSingleTop = true } },
                        onRealistic = { id -> nav.navigate("visor/$id") },
                        onAr = { id -> nav.navigate("ar/$id") },
                    )
                }
                composable("materiales") { MaterialsScreen(store) }
                composable("guia") {
                    GuideScreen(onSection = { id -> nav.navigate("guia/$id") }, onAssistant = { nav.navigate("ajuste_soldadora") })
                }
                composable("guia/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    GuideDetailScreen(it.arguments?.getString("id").orEmpty()) { nav.popBackStack() }
                }
                composable("ajuste_soldadora") { AssistantScreen { nav.popBackStack() } }
                composable("ajustes") { SettingsScreen(store) { nav.popBackStack() } }
                composable("visor/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    val id = it.arguments?.getString("id").orEmpty()
                    RealisticViewerScreen(store, id, onBack = { nav.popBackStack() }, onAr = { nav.navigate("ar/$id") })
                }
                composable("ar/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    ArRoomScreen(store, it.arguments?.getString("id").orEmpty()) { nav.popBackStack() }
                }
            }
        }
    }
}

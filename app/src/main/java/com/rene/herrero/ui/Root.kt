package com.rene.herrero.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rene.herrero.data.AppStore

private data class Tab(val route: String, val label: String, val icon: ImageVector, val prefixes: List<String>)

private val tabs = listOf(
    Tab("proyectos", "Proyectos", Icons.Filled.Home, listOf("proyectos", "ajustes")),
    Tab("plantillas", "Plantillas", HIcons.Grid, listOf("plantilla")),
    Tab("materiales", "Materiales", HIcons.Stock, listOf("materiales")),
    Tab("guia", "Guía", HIcons.Book, listOf("guia", "ajuste")),
)

@Composable
fun HerreroRoot(store: AppStore) {
    HerreroTheme {
    run {
        val nav = rememberNavController()
        val context = androidx.compose.ui.platform.LocalContext.current
        // Revisa en silencio si hay versión nueva al abrir la app
        val preview = androidx.compose.ui.platform.LocalInspectionMode.current
        androidx.compose.runtime.LaunchedEffect(Unit) {
            if (!store.updateChecked && !preview) {
                val r = com.rene.herrero.data.Updater.latest()
                store.updateChecked = true
                if (r != null && r.versionCode > com.rene.herrero.data.Updater.currentVersionCode(context)) store.update.value = r
            }
        }
        val entry by nav.currentBackStackEntryAsState()
        val current = entry?.destination?.route.orEmpty()
        val showBar = !current.startsWith("editor") && !current.startsWith("visor") && !current.startsWith("ar/")
        Scaffold(
            bottomBar = {
                if (showBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                selected = tab.prefixes.any { current.startsWith(it) },
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(nav, startDestination = "proyectos", modifier = Modifier.padding(padding)) {
                composable("proyectos") {
                    ProjectsScreen(
                        store,
                        onOpen = { id -> nav.navigate("editor/$id") },
                        onTemplates = { nav.navigate("plantillas") { launchSingleTop = true } },
                        onTemplate = { id -> nav.navigate("plantilla/$id") },
                        onGuide = { nav.navigate("guia") { launchSingleTop = true } },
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
                            nav.navigate("editor/$designId") { popUpTo("plantillas") }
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
                    GuideScreen(onSection = { id -> nav.navigate("guia/$id") }, onAssistant = { nav.navigate("ajuste") })
                }
                composable("guia/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    GuideDetailScreen(it.arguments?.getString("id").orEmpty()) { nav.popBackStack() }
                }
                composable("ajuste") { AssistantScreen { nav.popBackStack() } }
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
}

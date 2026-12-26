package com.talma.inventario.ui.navigation

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.talma.inventario.pdf.ReportFormat
import com.talma.inventario.ui.screens.container.ContainerFormScreen
import com.talma.inventario.ui.screens.containers_all.AllContainersScreen
import com.talma.inventario.ui.screens.detail.InventoryDetailScreen
import com.talma.inventario.ui.screens.form.InventoryFormScreen
import com.talma.inventario.ui.screens.list.InventoryListScreen
import com.talma.inventario.ui.screens.preview.DocumentPreviewScreen
import com.talma.inventario.ui.screens.reports.ReportsScreen
import com.talma.inventario.ui.screens.settings.SettingsScreen
import com.talma.inventario.ui.theme.TalmaColors
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID

object Routes {
    const val INVENTORIES = "inventories"
    const val CONTAINERS_ALL = "containers_all"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"

    const val INVENTORY_FORM = "inventory_form/{inventoryId}?isNew={isNew}"
    const val INVENTORY_DETAIL = "inventory_detail/{inventoryId}"
    const val CONTAINER_FORM = "container_form/{inventoryId}?containerId={containerId}&initialCode={initialCode}"
    const val DOCUMENT_PREVIEW = "document_preview?path={path}&format={format}&name={name}"

    fun inventoryForm(inventoryId: String, isNew: Boolean): String =
        "inventory_form/${encode(inventoryId)}?isNew=$isNew"

    fun inventoryDetail(inventoryId: String): String =
        "inventory_detail/${encode(inventoryId)}"

    fun containerForm(
        inventoryId: String,
        containerId: String = "",
        initialCode: String = "",
    ): String =
        "container_form/${encode(inventoryId)}?containerId=${encode(containerId)}&initialCode=${encode(initialCode)}"

    fun documentPreview(path: String, format: ReportFormat, name: String): String =
        "document_preview?path=${encode(path)}&format=${format.name}&name=${encode(name)}"

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    fun decode(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        return runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrDefault(value)
    }
}

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val view = LocalView.current
    val isDark = TalmaColors.isDark

    val isTabRoute = currentRoute == Routes.INVENTORIES ||
        currentRoute == Routes.CONTAINERS_ALL ||
        currentRoute == Routes.REPORTS

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = !isTabRoute && !isDark
    }

    fun navigateToTab(tab: MainTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSettings() {
        navController.navigate(Routes.SETTINGS) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.INVENTORIES,
    ) {
        composable(Routes.INVENTORIES) {
            InventoryListScreen(
                onSelectTab = ::navigateToTab,
                onCreateInventory = {
                    val newId = UUID.randomUUID().toString()
                    navController.navigate(Routes.inventoryForm(newId, isNew = true))
                },
                onOpenInventory = { inventoryId ->
                    navController.navigate(Routes.inventoryDetail(inventoryId))
                },
                onOpenSettings = ::openSettings,
            )
        }

        composable(Routes.CONTAINERS_ALL) {
            AllContainersScreen(
                onSelectTab = ::navigateToTab,
                onOpenContainer = { inventoryId, containerId ->
                    navController.navigate(
                        Routes.containerForm(inventoryId = inventoryId, containerId = containerId),
                    )
                },
                onOpenSettings = ::openSettings,
            )
        }

        composable(Routes.REPORTS) {
            ReportsScreen(
                onSelectTab = ::navigateToTab,
                onPreviewReport = { report ->
                    navController.navigate(
                        Routes.documentPreview(
                            path = report.file.absolutePath,
                            format = report.format,
                            name = report.name,
                        ),
                    )
                },
                onOpenSettings = ::openSettings,
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.INVENTORY_FORM,
            arguments = listOf(
                navArgument("inventoryId") { type = NavType.StringType },
                navArgument("isNew") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { backStackEntry ->
            val inventoryId = Routes.decode(backStackEntry.arguments?.getString("inventoryId"))
            val isNew = backStackEntry.arguments?.getBoolean("isNew") ?: false
            InventoryFormScreen(
                inventoryId = inventoryId,
                isNew = isNew,
                onNavigateBack = { navController.popBackStack() },
                onAddContainer = { initialCode ->
                    navController.navigate(
                        Routes.containerForm(
                            inventoryId = inventoryId,
                            initialCode = initialCode,
                        ),
                    )
                },
                onEditContainer = { containerId ->
                    navController.navigate(
                        Routes.containerForm(
                            inventoryId = inventoryId,
                            containerId = containerId,
                        ),
                    )
                },
            )
        }

        composable(
            route = Routes.INVENTORY_DETAIL,
            arguments = listOf(
                navArgument("inventoryId") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val inventoryId = Routes.decode(backStackEntry.arguments?.getString("inventoryId"))
            InventoryDetailScreen(
                inventoryId = inventoryId,
                onNavigateBack = { navController.popBackStack() },
                onEditInventory = {
                    navController.navigate(Routes.inventoryForm(inventoryId, isNew = false))
                },
                onAddContainer = {
                    navController.navigate(Routes.containerForm(inventoryId = inventoryId))
                },
                onEditContainer = { containerId ->
                    navController.navigate(
                        Routes.containerForm(
                            inventoryId = inventoryId,
                            containerId = containerId,
                        ),
                    )
                },
                onPreviewReport = { report ->
                    navController.navigate(
                        Routes.documentPreview(
                            path = report.file.absolutePath,
                            format = report.format,
                            name = report.name,
                        ),
                    )
                },
            )
        }

        composable(
            route = Routes.CONTAINER_FORM,
            arguments = listOf(
                navArgument("inventoryId") { type = NavType.StringType },
                navArgument("containerId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("initialCode") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val inventoryId = Routes.decode(backStackEntry.arguments?.getString("inventoryId"))
            val containerId = Routes.decode(backStackEntry.arguments?.getString("containerId")).ifBlank { null }
            val initialCode = Routes.decode(backStackEntry.arguments?.getString("initialCode"))
            ContainerFormScreen(
                inventoryId = inventoryId,
                containerId = containerId,
                initialCode = initialCode,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.DOCUMENT_PREVIEW,
            arguments = listOf(
                navArgument("path") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("format") {
                    type = NavType.StringType
                    defaultValue = ReportFormat.PDF.name
                },
                navArgument("name") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val path = Routes.decode(backStackEntry.arguments?.getString("path"))
            val formatRaw = backStackEntry.arguments?.getString("format") ?: ReportFormat.PDF.name
            val format = runCatching { ReportFormat.valueOf(formatRaw) }.getOrDefault(ReportFormat.PDF)
            val name = Routes.decode(backStackEntry.arguments?.getString("name"))
            DocumentPreviewScreen(
                filePath = path,
                format = format,
                fileName = name,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}

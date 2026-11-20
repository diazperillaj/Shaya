package com.mobile.shaya.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.mobile.shaya.core.designsystem.theme.ShayaTheme

/** Acciones del armazón de la app disponibles para cualquier pantalla. */
data class AppChrome(
    val openDrawer: () -> Unit = {},
    val openPending: () -> Unit = {},
    val navigateBack: () -> Unit = {},
)

val LocalAppChrome = staticCompositionLocalOf { AppChrome() }

/** Red y cola de envíos, para el indicador de la barra superior. */
data class SyncStatus(val online: Boolean = true, val pending: Int = 0, val failed: Int = 0)

val LocalSyncStatus = compositionLocalOf { SyncStatus() }

/**
 * Armazón de cada pantalla: barra superior con el menú (o volver), el
 * indicador de sincronización y las acciones propias de la pantalla.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShayaScreen(
    title: String,
    subtitle: String? = null,
    /** true = pantalla del menú (ícono de menú); false = pantalla de detalle (volver) */
    isRoot: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit,
) {
    val chrome = LocalAppChrome.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (isRoot) {
                        IconButton(onClick = chrome.openDrawer) {
                            Icon(Icons.Default.Menu, contentDescription = "Menú")
                        }
                    } else {
                        IconButton(onClick = chrome.navigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                },
                actions = {
                    actions()
                    SyncIndicator(onClick = chrome.openPending)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ShayaTheme.status.sidebar,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        content = content,
    )
}

@Composable
private fun SyncIndicator(onClick: () -> Unit) {
    val status = LocalSyncStatus.current
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                when {
                    status.failed > 0 -> Badge(containerColor = MaterialTheme.colorScheme.error) {
                        Text("${status.failed}")
                    }
                    status.pending > 0 -> Badge { Text("${status.pending}") }
                }
            }
        ) {
            val (icon, description) = when {
                status.failed > 0 -> Icons.Default.ErrorOutline to "Envíos con error"
                !status.online -> Icons.Default.CloudOff to "Sin conexión"
                status.pending > 0 -> Icons.Default.CloudSync to "Envíos pendientes"
                else -> Icons.Default.CloudDone to "Todo sincronizado"
            }
            Icon(icon, contentDescription = description)
        }
    }
}

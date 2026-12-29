package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.DeviceHardwareManager
import com.example.data.BrowserBookmark
import com.example.data.InstalledAppInfo
import com.example.data.KitsuneDestination
import com.example.data.KitsuneSettings
import com.example.ui.components.KitsuneTopBar
import com.example.ui.components.NeonSectionHeader
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack

@Composable
fun FavoritesScreen(
    settings: KitsuneSettings,
    apps: List<InstalledAppInfo>,
    bookmarks: List<BrowserBookmark>,
    hardware: DeviceHardwareManager,
    onNavigate: (KitsuneDestination) -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenUrlInBrowser: (String) -> Unit,
    onToggleFavoritePackage: (String) -> Unit,
    onToggleFavoriteModule: (String) -> Unit,
    onToggleBookmark: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val favoriteApps = apps.filter { settings.favoritePackages.contains(it.packageName) }
    val pinnedModules = KitsuneDestination.entries.filter {
        settings.favoriteModules.contains(it.name)
    }

    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        KitsuneTopBar(
            title = "Favoritos",
            subtitle = "Módulos, aplicativos e sites salvos",
            onBack = onBack,
            accentColor = ElectricBlue
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { NeonSectionHeader(title = "Módulos Kitsune XR Fixados", accent = ElectricBlue) }
            items(pinnedModules, key = { it.name }) { dest ->
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().clickable { onNavigate(dest) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(dest.label.uppercase(), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        IconButton(onClick = { onToggleFavoriteModule(dest.name) }) {
                            Icon(Icons.Default.Star, contentDescription = "Desafixar", tint = ElectricBlue)
                        }
                    }
                }
            }

            item { NeonSectionHeader(title = "Aplicativos Favoritos", accent = TechOrange) }
            if (favoriteApps.isEmpty()) {
                item {
                    Text(
                        "Nenhum aplicativo favoritado ainda. Marque a estrela na tela Aplicativos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            } else {
                items(favoriteApps, key = { it.packageName }) { app ->
                    AppRowCard(
                        app = app,
                        isFavorite = true,
                        hardware = hardware,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onToggleFavorite = { onToggleFavoritePackage(app.packageName) }
                    )
                }
            }

            item { NeonSectionHeader(title = "Sites Favoritos", accent = ElectricBlue) }
            items(bookmarks, key = { it.url }) { bm ->
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineSubtle),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenUrlInBrowser(bm.url) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = ElectricBlue)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(bm.url, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        IconButton(onClick = { onToggleBookmark(bm.url, bm.title) }) {
                            Icon(Icons.Default.Star, contentDescription = "Remover site", tint = TechOrange)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

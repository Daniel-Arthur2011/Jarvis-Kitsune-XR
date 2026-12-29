package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.BrowserBookmark
import com.example.data.BrowserHistoryEntry
import com.example.data.BrowserTab
import com.example.ui.components.KitsuneTopBar
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassPanelElevated
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    bookmarks: List<BrowserBookmark>,
    history: List<BrowserHistoryEntry>,
    normalizeUrl: (String) -> String,
    onNewTab: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onUpdateTab: (String, String) -> Unit,
    onToggleBookmark: (String, String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val activeTab = tabs.find { it.id == activeTabId } ?: tabs.first()
    var addressText by remember(activeTab.id) { mutableStateOf(activeTab.url) }
    var progress by remember { mutableIntStateOf(0) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showOverlayPanel by remember { mutableStateOf<String?>(null) } // "bookmarks" | "history" | null
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val isBookmarked = bookmarks.any { it.url == activeTab.url }

    LaunchedEffect(activeTab.url) {
        addressText = activeTab.url
    }

    Column(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        if (!isFullscreen) {
            KitsuneTopBar(
                title = "Navegador XR",
                subtitle = activeTab.title,
                onBack = onBack,
                accentColor = ElectricBlue,
                trailing = {
                    IconButton(onClick = { showOverlayPanel = if (showOverlayPanel == "bookmarks") null else "bookmarks" }) {
                        Icon(Icons.Default.Bookmarks, contentDescription = "Favoritos do navegador", tint = TechOrange)
                    }
                    IconButton(onClick = { showOverlayPanel = if (showOverlayPanel == "history") null else "history" }) {
                        Icon(Icons.Default.History, contentDescription = "Histórico", tint = TextSecondary)
                    }
                    IconButton(onClick = { isFullscreen = true }, modifier = Modifier.testTag("browser_fullscreen_button")) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "Tela cheia", tint = ElectricBlue)
                    }
                }
            )

            // Tab Strip
            LazyRow(
                modifier = Modifier.fillMaxWidth().background(ObsidianSurface),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val active = tab.id == activeTab.id
                    Surface(
                        onClick = { onSelectTab(tab.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) ElectricBlue.copy(alpha = 0.22f) else VoidBlack,
                        border = BorderStroke(1.dp, if (active) ElectricBlue else HairlineSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.title.take(16),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tabs.size > 1) {
                                IconButton(onClick = { onCloseTab(tab.id) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Fechar aba", tint = TextMuted, modifier = Modifier.size(14.dp))
                                }
                            } else {
                                Spacer(Modifier.width(8.dp).height(48.dp))
                            }
                        }
                    }
                }
                item {
                    IconButton(onClick = { onNewTab("https://www.google.com") }, modifier = Modifier.testTag("browser_new_tab_button")) {
                        Icon(Icons.Default.Add, contentDescription = "Nova aba", tint = ElectricBlue)
                    }
                }
            }

            // Address Bar & Navigation Controls (large touch/hand-tracking targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface.copy(alpha = 0.94f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { webViewRef?.goBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = TextPrimary)
                }
                IconButton(onClick = { webViewRef?.goForward() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.cd_forward), tint = TextPrimary)
                }
                OutlinedTextField(
                    value = addressText,
                    onValueChange = { addressText = it },
                    singleLine = true,
                    placeholder = { Text("Buscar ou URL...", color = TextMuted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val url = normalizeUrl(addressText)
                        webViewRef?.loadUrl(url)
                        onUpdateTab(url, url)
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = HairlineSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("browser_url_input")
                )
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.cd_refresh), tint = ElectricBlue)
                }
                IconButton(onClick = { onToggleBookmark(activeTab.url, activeTab.title) }) {
                    Icon(
                        if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (isBookmarked) TechOrange else TextSecondary
                    )
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                color = ElectricBlue,
                trackColor = VoidBlack,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (LocalInspectionMode.current) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Visualização WebView (${activeTab.url})", color = TextSecondary)
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    return !(url.startsWith("https://") || url.startsWith("http://"))
                                }
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    url?.let {
                                        addressText = it
                                        onUpdateTab(it, view?.title ?: it)
                                    }
                                }
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    url?.let { onUpdateTab(it, view?.title ?: it) }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        onUpdateTab(view?.url ?: activeTab.url, title)
                                    }
                                }
                            }
                            loadUrl(activeTab.url)
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        webViewRef = wv
                        if (wv.url != null && wv.url != activeTab.url && progress == 100) {
                            // Tab switched
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isFullscreen) {
                Surface(
                    onClick = { isFullscreen = false },
                    color = ObsidianSurface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                ) {
                    Icon(
                        Icons.Default.FullscreenExit,
                        contentDescription = "Sair da tela cheia",
                        tint = TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Bookmarks or History Drawer Panel
            if (showOverlayPanel != null) {
                Surface(
                    color = GlassPanelElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .width(290.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showOverlayPanel == "bookmarks") "FAVORITOS" else "HISTÓRICO",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricBlue
                            )
                            if (showOverlayPanel == "history" && history.isNotEmpty()) {
                                TextButton(onClick = onClearHistory) {
                                    Text("Limpar", color = NeonRed, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(onClick = { showOverlayPanel = null }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close), tint = TextSecondary)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.height(240.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showOverlayPanel == "bookmarks") {
                                items(bookmarks) { bm ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                webViewRef?.loadUrl(bm.url)
                                                onUpdateTab(bm.url, bm.title)
                                                showOverlayPanel = null
                                            }
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Text(bm.title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(bm.url, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            } else {
                                if (history.isEmpty()) {
                                    item { Text("Histórico vazio.", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
                                } else {
                                    items(history) { item ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    webViewRef?.loadUrl(item.url)
                                                    onUpdateTab(item.url, item.title)
                                                    showOverlayPanel = null
                                                }
                                                .padding(vertical = 6.dp)
                                        ) {
                                            Text(item.title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(item.url, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

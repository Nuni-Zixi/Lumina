package com.lumina.downloader.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.lumina.downloader.BuildConfig
import com.lumina.downloader.data.AppLanguage
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.PageTransitionStyle
import com.lumina.downloader.data.LuminaAccent
import com.lumina.downloader.data.LuminaSettings
import com.lumina.downloader.data.ProxyType
import com.lumina.downloader.data.SegmentState
import com.lumina.downloader.data.ThemeMode
import com.lumina.downloader.proxy.ProxyNode
import com.lumina.downloader.proxy.SingBoxProxyManager
import com.lumina.downloader.ui.theme.LocalLuminaBackdrop
import com.lumina.downloader.ui.theme.LocalLuminaPalette
import com.lumina.downloader.ui.theme.LocalLuminaStrings
import com.lumina.downloader.ui.theme.LuminaSpectrum
import com.lumina.downloader.ui.theme.categoryTint
import com.lumina.downloader.util.Formatters
import com.lumina.downloader.util.LogLevel
import com.lumina.downloader.util.LuminaLogEntry
import kotlinx.coroutines.launch
import kotlin.math.roundToInt


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProxySettingsPage(
    settings: LuminaSettings,
    onBack: () -> Unit,
    onProxyChange: (ProxyType, String, Int) -> Unit,
    onImportNodes: suspend (String) -> Int,
    onSelectNode: (ProxyNode) -> Unit,
    onDeleteNode: (String) -> Unit,
    onTestProxy: suspend () -> Result<Long>,
    onTestAllNodes: suspend ((String, String) -> Unit) -> Unit = { _ -> },
    onFetchIpCountry: suspend () -> Result<Pair<String, String>> = { Result.failure(IllegalStateException()) },
    onMaskAddressChange: (Boolean) -> Unit = {}
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val scope = rememberCoroutineScope()
    var testResultText by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var countryPair by remember { mutableStateOf<Pair<String, String>?>(null) }
    val nodeLatencies = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val portLatencies = remember { androidx.compose.runtime.mutableStateMapOf<Int, String>() }

    fun maskAddr(host: String): String {
        if (!settings.maskProxyAddress) return host
        val t = host.trim()
        val parts = t.split('.')
        return when {
            parts.size == 4 && parts.all { it.toIntOrNull() != null } -> "${parts[0]}.***.***.${parts[3]}"
            t.length > 4 -> "${t.take(2)}***${t.takeLast(2)}"
            else -> "****"
        }
    }

    LaunchedEffect(settings.proxyType, settings.proxyHost, settings.proxyPort, settings.activeNodeId) {
        countryPair = null
        val res = onFetchIpCountry()
        countryPair = res.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.textPrimary
                )
            }
            Text(
                text = strings.proxySettingsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        // Mode Selection + Connectivity Test
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.proxySectionLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyType.entries.forEach { type ->
                        val label = when (type) {
                            ProxyType.NONE -> strings.proxyNoneLabel
                            ProxyType.HTTP -> "HTTP"
                            ProxyType.SOCKS -> "SOCKS5"
                            ProxyType.NODE -> strings.proxyModeNode
                        }
                        LuminaGlassChip(
                            label = label,
                            selected = settings.proxyType == type,
                            onClick = { onProxyChange(type, settings.proxyHost, settings.proxyPort) }
                        )
                    }
                }

                GlassSwitchRow(
                    title = strings.maskProxyAddressTitle,
                    subtitle = strings.maskProxyAddressDesc,
                    checked = settings.maskProxyAddress,
                    onCheckedChange = onMaskAddressChange
                )

                val activeNode = remember(settings.proxyNodesJson, settings.activeNodeId) {
                    ProxyNode.listFromJson(settings.proxyNodesJson).find { it.id == settings.activeNodeId }
                }
                if (settings.proxyType == ProxyType.NODE && activeNode != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${strings.proxyCurrentNodePrefix}${activeNode.name} (${activeNode.protocol})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${strings.proxyServerPrefix}${maskAddr(activeNode.server)}:${if (settings.maskProxyAddress) "****" else activeNode.port}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary
                        )
                        val cDisplay = countryPair?.let { (c, ip) ->
                            if (ip.isNotBlank()) "$c (${maskAddr(ip)})" else c
                        } ?: "..."
                        Text(
                            text = "${strings.proxyCountryPrefix}$cDisplay",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                } else if (settings.proxyType == ProxyType.HTTP || settings.proxyType == ProxyType.SOCKS) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${strings.proxyServerPrefix}${maskAddr(settings.proxyHost.ifBlank { "127.0.0.1" })}:${if (settings.maskProxyAddress) "****" else settings.proxyPort}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        val cDisplay = countryPair?.let { (c, ip) ->
                            if (ip.isNotBlank()) "$c (${maskAddr(ip)})" else c
                        } ?: "..."
                        Text(
                            text = "${strings.proxyCountryPrefix}$cDisplay",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                } else {
                    val cDisplay = countryPair?.let { (c, ip) ->
                        if (ip.isNotBlank()) "$c (${maskAddr(ip)})" else c
                    } ?: "..."
                    Text(
                        text = "${strings.proxyCountryPrefix}$cDisplay",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        enabled = !testing,
                        onClick = {
                            testing = true
                            testResultText = strings.proxyTestingNotice
                            scope.launch {
                                when (settings.proxyType) {
                                    ProxyType.NODE -> {
                                        onTestAllNodes { id, msg -> nodeLatencies[id] = msg }
                                        testResultText = "OK"
                                    }
                                    ProxyType.HTTP, ProxyType.SOCKS -> {
                                        val host = settings.proxyHost.ifBlank { "127.0.0.1" }
                                        val res = onTestProxy()
                                        testResultText = res.fold(
                                            onSuccess = { ms -> "OK (${ms} ms)" },
                                            onFailure = { e -> "ERR: ${e.message ?: "failed"}" }
                                        )
                                        listOf(10808, 7890, 10809, 2080, 8080).forEach { p ->
                                            val r = SingBoxProxyManager.testProxyLatency(settings.proxyType, host, p)
                                            portLatencies[p] = r.fold(onSuccess = { "${it}ms" }, onFailure = { "ERR" })
                                        }
                                    }
                                    ProxyType.NONE -> {
                                        val res = onTestProxy()
                                        testResultText = res.fold(
                                            onSuccess = { ms -> "OK (${ms} ms)" },
                                            onFailure = { e -> "ERR: ${e.message ?: "failed"}" }
                                        )
                                    }
                                }
                                testing = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSolid,
                            contentColor = palette.onAccentSolid
                        )
                    ) {
                        Text(strings.proxyTestAction)
                    }
                    testResultText?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (msg.startsWith("OK")) palette.success else palette.warning
                        )
                    }
                }
            }
        }

        if (settings.proxyType == ProxyType.HTTP || settings.proxyType == ProxyType.SOCKS) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    var hostText by remember(settings.proxyHost) { mutableStateOf(settings.proxyHost) }
                    var portText by remember(settings.proxyPort) { mutableStateOf(settings.proxyPort.toString()) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = hostText,
                            onValueChange = {
                                hostText = it
                                val port = portText.toIntOrNull() ?: settings.proxyPort
                                onProxyChange(settings.proxyType, it, port)
                            },
                            label = { Text(strings.proxyHostLabel) },
                            placeholder = { Text("127.0.0.1") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(5)
                                portText = digits
                                val port = digits.toIntOrNull()
                                if (port != null && port in 1..65535) {
                                    onProxyChange(settings.proxyType, hostText, port)
                                }
                            },
                            label = { Text(strings.proxyPortLabel) },
                            placeholder = { Text("7890") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(strings.proxyPresetsLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    val presetPorts = listOf(10808, 7890, 10809, 2080, 8080)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presetPorts.forEach { p ->
                            val lat = portLatencies[p]
                            LuminaGlassChip(
                                label = if (lat != null) "127.0.0.1:$p ($lat)" else "127.0.0.1:$p",
                                selected = settings.proxyPort == p && (hostText.isBlank() || hostText == "127.0.0.1"),
                                onClick = {
                                    hostText = "127.0.0.1"
                                    portText = p.toString()
                                    onProxyChange(settings.proxyType, "127.0.0.1", p)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (settings.proxyType == ProxyType.NODE) {
            var importInput by remember { mutableStateOf("") }
            val nodes = remember(settings.proxyNodesJson) { ProxyNode.listFromJson(settings.proxyNodesJson) }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        label = { Text(strings.proxyImportHint) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val input = importInput
                            scope.launch {
                                val count = onImportNodes(input)
                                if (count > 0) importInput = ""
                            }
                        },
                        enabled = importInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSolid,
                            contentColor = palette.onAccentSolid
                        )
                    ) {
                        Text(strings.proxyImportAction)
                    }
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (nodes.isEmpty()) {
                        Text(strings.proxyNodesEmpty, style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
                    } else {
                        nodes.forEach { node ->
                            val isActive = node.id == settings.activeNodeId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) palette.accent.copy(alpha = 0.14f) else palette.glassSurface.copy(alpha = palette.subCardOpacity))
                                    .border(
                                        width = if (isActive) 1.5.dp else 1.dp,
                                        color = if (isActive) palette.accent else palette.borderSubtle,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectNode(node) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "[${node.protocol}] ${node.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isActive) palette.accent else palette.textPrimary
                                    )
                                    Text(
                                        text = "${maskAddr(node.server)}:${if (settings.maskProxyAddress) "****" else node.port}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textTertiary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    nodeLatencies[node.id]?.let { lat ->
                                        Text(
                                            text = lat,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (lat.endsWith("ms")) palette.success else palette.textTertiary
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    if (isActive) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteNode(node.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                            tint = palette.textTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
fun GitHubProxyPage(
    settings: LuminaSettings,
    onBack: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onMirrorUrlChange: (String) -> Unit,
    onAddCustomMirror: (String) -> Unit = {},
    onRemoveCustomMirror: (String) -> Unit = {}
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val scope = rememberCoroutineScope()
    val latencies = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    var testing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.textPrimary
                )
            }
            Text(
                text = strings.githubProxyTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassSwitchRow(
                    title = strings.githubProxyEnableLabel,
                    subtitle = strings.githubProxyDesc,
                    checked = settings.githubProxyEnabled,
                    onCheckedChange = onEnabledChange
                )

                var customUrl by remember(settings.githubProxyUrl) { mutableStateOf(settings.githubProxyUrl) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = {
                            customUrl = it
                            onMirrorUrlChange(it)
                        },
                        label = { Text(strings.githubProxyCustomLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = customUrl.trim().startsWith("http", ignoreCase = true),
                        onClick = { onAddCustomMirror(customUrl) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSolid,
                            contentColor = palette.onAccentSolid
                        )
                    ) { Text(strings.addCustomMirrorAction) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        enabled = !testing,
                        onClick = {
                            testing = true
                            scope.launch {
                                val allMirrors = (settings.customGithubMirrors + SingBoxProxyManager.GITHUB_PUBLIC_MIRRORS).distinct()
                                allMirrors.forEach { m ->
                                    latencies[m] = "..."
                                    val res = SingBoxProxyManager.testGithubMirrorLatency(m)
                                    latencies[m] = res.fold(
                                        onSuccess = { "${it} ms" },
                                        onFailure = { "ERR" }
                                    )
                                }
                                testing = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSolid,
                            contentColor = palette.onAccentSolid
                        )
                    ) {
                        Text(strings.proxyTestAction)
                    }
                    if (testing) {
                        Text(
                            text = strings.proxyTestingNotice,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.customGithubMirrors.isNotEmpty()) {
                    Text(strings.customMirrorsSectionLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
                    settings.customGithubMirrors.forEach { mirror ->
                        val selected = settings.githubProxyUrl.trimEnd('/') == mirror.trimEnd('/')
                        val latency = latencies[mirror]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) palette.accent.copy(alpha = 0.14f) else palette.glassSurface.copy(alpha = palette.subCardOpacity))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onMirrorUrlChange(mirror)
                                    onEnabledChange(true)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = mirror,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) palette.accent else palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (latency != null) {
                                    Text(
                                        text = latency,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (latency.endsWith("ms")) palette.success else palette.textTertiary
                                    )
                                }
                                IconButton(onClick = { onRemoveCustomMirror(mirror) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.textTertiary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                SingBoxProxyManager.GITHUB_PUBLIC_MIRRORS.forEach { mirror ->
                    val selected = settings.githubProxyUrl.trimEnd('/') == mirror.trimEnd('/')
                    val latency = latencies[mirror]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.accent.copy(alpha = 0.14f) else palette.glassSurface.copy(alpha = palette.subCardOpacity))
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accent else palette.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                onMirrorUrlChange(mirror)
                                onEnabledChange(true)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = mirror,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) palette.accent else palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (latency != null) {
                                Text(
                                    text = latency,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (latency.endsWith("ms")) palette.success else palette.textTertiary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}

package com.music.bitchord.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.bitchord.R
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.direct.DeezerDirectClient
import com.music.bitchord.data.sources.direct.DirectAccountInfo
import com.music.bitchord.data.sources.direct.DirectAccountSecrets
import com.music.bitchord.data.sources.direct.DirectProviderType
import com.music.bitchord.data.sources.direct.QobuzDirectClient
import com.music.bitchord.data.sources.direct.TidalDeviceLogin
import com.music.bitchord.data.sources.direct.TidalDevicePoll
import com.music.bitchord.data.sources.direct.TidalDirectClient
import com.music.bitchord.ui.icons.SfIcons
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Frosted modal to connect a direct account provider (Deezer, Qobuz, Tidal)
 * without any external bridge server, or to manage/remove an existing one.
 */
@Composable
fun DirectProviderAlert(
    hazeState: HazeState,
    existing: SourceConfig?,
    onSaved: () -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialProvider = existing?.accountProvider?.let { DirectProviderType.fromId(it) }
        ?: DirectProviderType.DEEZER

    var selectedProvider by remember { mutableStateOf(initialProvider) }
    var tokenInput by remember {
        mutableStateOf(existing?.let { DirectAccountSecrets.get(it.id) }.orEmpty())
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsGood by remember { mutableStateOf(false) }
    var showBrowserLogin by remember { mutableStateOf(false) }
    var tidalDevice by remember { mutableStateOf<TidalDeviceLogin?>(null) }

    val deezer = remember { DeezerDirectClient() }
    val qobuz = remember { QobuzDirectClient() }
    val tidal = remember { TidalDirectClient() }

    // Poll Tidal device login automatically while a code is active.
    LaunchedEffect(tidalDevice) {
        val device = tidalDevice ?: return@LaunchedEffect
        var intervalMs = device.intervalSec * 1000L
        val deadline = System.currentTimeMillis() + device.expiresInSec * 1000L
        while (System.currentTimeMillis() < deadline && tidalDevice == device) {
            delay(intervalMs)
            val poll = withContext(Dispatchers.IO) { tidal.pollDevice(device.deviceCode) }
            when (poll) {
                is TidalDevicePoll.Ok -> {
                    tokenInput = poll.refreshToken
                    tidalDevice = null
                    statusIsGood = true
                    status = context.getString(R.string.direct_provider_token_captured)
                    break
                }
                TidalDevicePoll.SlowDown -> intervalMs += 2000L
                TidalDevicePoll.Pending -> Unit
                TidalDevicePoll.Expired -> {
                    tidalDevice = null
                    statusIsGood = false
                    status = context.getString(R.string.direct_provider_code_expired)
                    break
                }
                TidalDevicePoll.Denied -> {
                    tidalDevice = null
                    statusIsGood = false
                    status = context.getString(R.string.direct_provider_denied)
                    break
                }
                is TidalDevicePoll.Failed -> {
                    tidalDevice = null
                    statusIsGood = false
                    status = poll.message
                    break
                }
            }
        }
    }

    fun verifyAndSave(thenSave: Boolean) {
        val secret = tokenInput.trim()
        if (secret.isEmpty() || busy) return
        busy = true
        status = null
        scope.launch {
            val result: Result<DirectAccountInfo> = withContext(Dispatchers.IO) {
                when (selectedProvider) {
                    DirectProviderType.DEEZER -> deezer.verifyArl(secret)
                    DirectProviderType.QOBUZ -> qobuz.verifyToken(secret)
                    DirectProviderType.TIDAL -> tidal.verifyRefreshToken(secret)
                }
            }
            busy = false
            result.fold(
                onSuccess = { info ->
                    val summary = listOfNotNull(info.displayName, info.plan)
                        .distinct()
                        .joinToString(" · ")
                        .ifBlank { selectedProvider.displayName }
                    statusIsGood = true
                    status = summary
                    if (thenSave) {
                        val configId = existing?.id ?: java.util.UUID.randomUUID().toString()
                        DirectAccountSecrets.put(configId, secret)
                        val label = buildString {
                            append(selectedProvider.displayName)
                            info.plan?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                        }
                        val nextConfig = (existing ?: SourceConfig(kind = SourceKind.DIRECT_ACCOUNT)).copy(
                            id = configId,
                            kind = SourceKind.DIRECT_ACCOUNT,
                            accountProvider = selectedProvider.id,
                            label = label,
                            qualityOptions = selectedProvider.qualityOptions,
                            enabled = true,
                        )
                        if (existing == null) {
                            SourceRegistry.add(nextConfig)
                        } else {
                            SourceRegistry.update(nextConfig)
                        }
                        onSaved()
                    }
                },
                onFailure = { err ->
                    statusIsGood = false
                    status = err.message ?: context.getString(R.string.failed)
                },
            )
        }
    }

    if (showBrowserLogin && (selectedProvider == DirectProviderType.DEEZER || selectedProvider == DirectProviderType.QOBUZ)) {
        BrowserTokenCaptureDialog(
            provider = selectedProvider,
            onCaptured = { captured ->
                tokenInput = captured
                showBrowserLogin = false
                statusIsGood = true
                status = context.getString(R.string.direct_provider_token_captured)
            },
            onDismiss = { showBrowserLogin = false },
        )
    }

    AlertScaffold(hazeState = hazeState, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (existing == null) {
                    stringResource(R.string.direct_provider_add_title)
                } else {
                    existing.displayName
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
                color = dialogInk(),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            val message = status ?: stringResource(R.string.direct_provider_description)
            val messageColor = when {
                status == null -> dialogInk().copy(alpha = 0.70f)
                statusIsGood -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.error
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                color = messageColor,
                textAlign = TextAlign.Center,
            )

            if (existing == null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DirectProviderType.entries.forEach { type ->
                        val selected = type == selectedProvider
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    } else {
                                        dialogInk().copy(alpha = 0.06f)
                                    },
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        dialogInk().copy(alpha = 0.12f)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    selectedProvider = type
                                    tokenInput = ""
                                    status = null
                                    tidalDevice = null
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.primary else dialogInk(),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary interactive sign-in flow per provider
            if (selectedProvider == DirectProviderType.TIDAL) {
                val activeDevice = tidalDevice
                if (activeDevice == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .clickable(enabled = !busy) {
                                busy = true
                                status = null
                                scope.launch {
                                    val started = withContext(Dispatchers.IO) { tidal.beginDevice() }
                                    busy = false
                                    started.fold(
                                        onSuccess = { dev ->
                                            tidalDevice = dev
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(dev.link)),
                                                )
                                            }
                                        },
                                        onFailure = { err ->
                                            statusIsGood = false
                                            status = err.message ?: context.getString(R.string.failed)
                                        },
                                    )
                                }
                            }
                            .padding(vertical = 11.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = SfIcons.AddAccount,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.direct_provider_tidal_connect),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(dialogInk().copy(alpha = 0.06f))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.direct_provider_tidal_code_prompt),
                            style = MaterialTheme.typography.bodySmall,
                            color = dialogInk().copy(alpha = 0.72f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = activeDevice.userCode,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.direct_provider_waiting_auth),
                                style = MaterialTheme.typography.labelSmall,
                                color = dialogInk().copy(alpha = 0.7f),
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable(enabled = !busy) { showBrowserLogin = true }
                        .padding(vertical = 11.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = SfIcons.AddAccount,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                R.string.direct_provider_browser_signin,
                                selectedProvider.displayName,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Manual token / ARL field
            val placeholder = when (selectedProvider) {
                DirectProviderType.DEEZER -> stringResource(R.string.direct_provider_arl_hint)
                DirectProviderType.QOBUZ -> stringResource(R.string.direct_provider_qobuz_token_hint)
                DirectProviderType.TIDAL -> stringResource(R.string.direct_provider_tidal_token_hint)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(dialogInk().copy(alpha = 0.06f))
                    .border(1.dp, dialogInk().copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (tokenInput.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = dialogInk().copy(alpha = 0.42f),
                    )
                }
                BasicTextField(
                    value = tokenInput,
                    onValueChange = {
                        tokenInput = it
                        status = null
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = dialogInk(),
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        AlertRule()
        AlertAction(
            label = if (busy) stringResource(R.string.testing) else stringResource(R.string.test),
            emphasised = false,
            enabled = tokenInput.isNotBlank() && !busy,
            onClick = { verifyAndSave(thenSave = false) },
        )
        AlertRule()
        AlertAction(
            label = stringResource(R.string.save),
            emphasised = true,
            enabled = tokenInput.isNotBlank() && !busy,
            onClick = { verifyAndSave(thenSave = true) },
        )
        if (onRemove != null) {
            AlertRule()
            AlertAction(
                label = stringResource(R.string.remove_source),
                emphasised = false,
                destructive = true,
                onClick = onRemove,
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserTokenCaptureDialog(
    provider: DirectProviderType,
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val startUrl = when (provider) {
        DirectProviderType.DEEZER -> "https://www.deezer.com/login"
        DirectProviderType.QOBUZ -> "https://play.qobuz.com/login"
        DirectProviderType.TIDAL -> "https://link.tidal.com"
    }
    var captured by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.direct_provider_browser_signin, provider.displayName),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            }

            var webViewRef by remember { mutableStateOf<WebView?>(null) }
            DisposableEffect(Unit) {
                onDispose { webViewRef?.destroy() }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    WebView(ctx).apply {
                        webViewRef = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = false

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (captured) return
                                if (provider == DirectProviderType.DEEZER) {
                                    val cookies = cm.getCookie("https://www.deezer.com").orEmpty()
                                    val arl = Regex("(?:^|;\\s*)arl=([^;]+)")
                                        .find(cookies)
                                        ?.groupValues
                                        ?.getOrNull(1)
                                        ?.trim()
                                    if (!arl.isNullOrEmpty() && arl.length >= 64) {
                                        captured = true
                                        onCaptured(arl)
                                    }
                                } else if (provider == DirectProviderType.QOBUZ) {
                                    view?.evaluateJavascript(
                                        "(function(){try{" +
                                            "for(var i=0;i<localStorage.length;i++){" +
                                            "var k=localStorage.key(i),v=localStorage.getItem(k);" +
                                            "if(v&&v.indexOf('user_auth_token')!==-1){" +
                                            "var o=JSON.parse(v);if(o&&o.user_auth_token)return o.user_auth_token;" +
                                            "}}" +
                                            "}catch(e){}return '';})()",
                                    ) { raw ->
                                        val token = raw?.trim()?.trim('"')?.takeIf { it.length >= 20 }.orEmpty()
                                        if (token.isNotEmpty() && !captured) {
                                            captured = true
                                            onCaptured(token)
                                        }
                                    }
                                }
                            }
                        }
                        loadUrl(startUrl)
                    }
                },
            )
        }
    }
}

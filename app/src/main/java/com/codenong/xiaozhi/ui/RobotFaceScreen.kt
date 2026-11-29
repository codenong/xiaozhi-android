package com.codenong.xiaozhi.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codenong.xiaozhi.BuildConfig
import com.codenong.xiaozhi.audio.AecTestResult
import com.codenong.xiaozhi.audio.AecTester
import kotlinx.coroutines.launch
import com.codenong.xiaozhi.R
import com.codenong.xiaozhi.model.DeviceState
import com.codenong.xiaozhi.service.XiaozhiUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RobotFaceScreen(
    state: XiaozhiUiState,
    updateState: AppUpdateUiState,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onTapFace: () -> Unit,
    onEndConversation: () -> Unit,
    onToggleMusicPlayback: () -> Unit,
    onDismissReminder: () -> Unit,
    onExitApp: () -> Unit,
    onToggleAutoContinue: () -> Unit,
    onToggleHandsFreeWake: () -> Unit,
    onTogglePowerSaveMode: () -> Unit,
    onSelectWakeWord: (String) -> Unit,
    onPreviewPromptTokens: (String) -> String,
    onUpdatePromptKeywords: (String, String, String, String) -> Result<Unit>,
    onSaveOtaUrl: (String) -> Unit,
    onSaveMusicDuckThreshold: (Int) -> Unit = {},
    onSaveMusicDuckVolumePercent: (Int) -> Unit = {},
    onSaveUpdateUrl: (String) -> Unit,
    onSaveGuideUrl: (String) -> Unit,
    resolvedGuideUrl: String,
    onOpenGuide: () -> Unit,
    onDismissGuide: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onSetAecTestActive: (Boolean) -> Unit = {}
) {
    var showSettings by remember { mutableStateOf(false) }
    var showPromptEditor by remember { mutableStateOf(false) }
    var showAecTester by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkBatteryIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    var isBatteryIgnored by remember { mutableStateOf(checkBatteryIgnored()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryIgnored = checkBatteryIgnored()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openBatterySettings = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    val activeWakeLabel = if (state.handsFreeWakeEnabled) {
        state.activeWakeWord.ifBlank { "全部" }
    } else {
        "已关闭"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1117))
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val modeBadge = when {
                !state.autoContinue -> "手动"
                state.aecAvailable -> "实时对话(AEC)"
                else -> "半双工(无AEC)"
            }
            Text(
                text = "小智 AI · ${state.deviceState.name} · $modeBadge · 唤醒词: $activeWakeLabel",
                color = Color(0xFF8B949E),
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showSettings = true }) {
                    Text("高级设置", color = Color(0xFF58A6FF))
                }
                TextButton(onClick = onExitApp) {
                    Text("退出", color = Color(0xFFFF7B72))
                }
            }
        }

        when {
            !hasMicPermission -> {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 420.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("需要麦克风权限", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "为了和小智进行实时语音对话及离线语音唤醒，请先授予录音权限。",
                            color = Color(0xFF8B949E),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = onRequestMicPermission) {
                            Text("立即授权")
                        }
                    }
                }
            }

            state.deviceState == DeviceState.ACTIVATING && state.activation != null -> {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 460.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("设备未绑定 · 一步激活", color = Color(0xFF58A6FF), fontSize = 16.sp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = state.activation.code,
                            color = Color.White,
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 8.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "打开 xiaozhi.me 登录控制台 → 添加设备 → 输入上方 6 位数字。绑定后将自动进入对话。",
                            color = Color(0xFF8B949E),
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = {
                                clipboard.setText(AnnotatedString(state.activation.code))
                            }) {
                                Text("复制激活码", color = Color.White)
                            }
                            Button(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://xiaozhi.me"))
                                context.startActivity(intent)
                            }) {
                                Text("打开 xiaozhi.me")
                            }
                        }

                        Spacer(Modifier.height(20.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2630)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBatteryIgnored) "✓ 锁屏保活已开启" else "锁屏保活未开启",
                                        color = if (isBatteryIgnored) Color(0xFF3FB950) else Color(0xFFF0883E),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "关闭电池优化后，锁屏/熄屏也能继续唤醒对话",
                                        color = Color(0xFF8B949E),
                                        fontSize = 12.sp
                                    )
                                }
                                if (!isBatteryIgnored) {
                                    Spacer(Modifier.width(12.dp))
                                    OutlinedButton(onClick = { openBatterySettings() }) {
                                        Text("去开启", color = Color(0xFF58A6FF), fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable { onTapFace() }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.emoji == "🤖") {
                        Image(
                            painter = painterResource(id = R.drawable.xiaozhi_mascot),
                            contentDescription = "小智头像",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(136.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Text(text = state.emoji, fontSize = 104.sp)
                    }
                    Spacer(Modifier.height(24.dp))
                    if (state.userSpeech.isNotBlank()) {
                        Text(
                            text = "你：${state.userSpeech}",
                            color = Color(0xFF8B949E),
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = state.subtitle,
                        color = Color.White,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 560.dp)
                    )
                    state.errorMessage?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(text = err, color = Color(0xFFFF7B72), fontSize = 13.sp)
                    }
                    if (state.deviceState == DeviceState.CONNECTING ||
                        state.deviceState == DeviceState.LISTENING ||
                        state.deviceState == DeviceState.SPEAKING
                    ) {
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = onEndConversation,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDA3633),
                                contentColor = Color.White
                            )
                        ) {
                            Text("结束对话")
                        }
                    }
                    state.activeReminderMessage?.let { reminderText ->
                        Spacer(Modifier.height(16.dp))
                        Card(
                            modifier = Modifier.widthIn(max = 420.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2111)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "⏰ 提醒：$reminderText",
                                    color = Color(0xFFF0883E),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = onDismissReminder) {
                                    Text("知道了")
                                }
                            }
                        }
                    }
                    state.musicTitle?.let { title ->
                        Spacer(Modifier.height(16.dp))
                        Card(
                            modifier = Modifier.widthIn(max = 420.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2630)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (state.isMusicPlaying) "🎵 正在播放：$title" else "🎵 已暂停：$title",
                                    color = Color(0xFF58A6FF),
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(onClick = onToggleMusicPlayback) {
                                    Text(
                                        text = if (state.isMusicPlaying) "暂停" else "播放",
                                        color = Color.White,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("免手触唤醒", color = Color(0xFF8B949E), fontSize = 14.sp)
                Switch(
                    checked = state.handsFreeWakeEnabled,
                    onCheckedChange = { onToggleHandsFreeWake() },
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("连续对话", color = Color(0xFF8B949E), fontSize = 14.sp)
                Switch(
                    checked = state.autoContinue,
                    onCheckedChange = { onToggleAutoContinue() },
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("省电模式", color = Color(0xFF8B949E), fontSize = 14.sp)
                Switch(
                    checked = state.powerSaveEnabled,
                    onCheckedChange = { onTogglePowerSaveMode() },
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }

    if (showSettings) {
        var draftOtaUrl by remember(state.otaUrl) { mutableStateOf(state.otaUrl) }
        var draftDuckThreshold by remember(state.musicDuckThreshold) { mutableStateOf(state.musicDuckThreshold) }
        var draftDuckVolumePercent by remember(state.musicDuckVolumePercent) { mutableStateOf(state.musicDuckVolumePercent) }

        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("高级设置 (v${updateState.currentVersionName})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("设备 MAC (自动生成): ${state.deviceId}", fontSize = 12.sp, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftOtaUrl,
                        onValueChange = { draftOtaUrl = it },
                        label = { Text("OTA 服务器地址") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("音乐压低触发阈值 (avgAmp): $draftDuckThreshold", fontSize = 13.sp)
                    Text("默认 300；数值越小远距离越容易压低音乐", fontSize = 11.sp, color = Color.Gray)
                    Slider(
                        value = draftDuckThreshold.toFloat(),
                        onValueChange = { draftDuckThreshold = (it / 50f).toInt() * 50 },
                        valueRange = 100f..1200f,
                        steps = 21
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("压低后音乐音量: ${draftDuckVolumePercent}%", fontSize = 13.sp)
                    Text("默认 15%；手机麦和喇叭距离近，压得越低越容易唤醒", fontSize = 11.sp, color = Color.Gray)
                    Slider(
                        value = draftDuckVolumePercent.toFloat(),
                        onValueChange = { draftDuckVolumePercent = (it / 5f).toInt() * 5 },
                        valueRange = 5f..50f,
                        steps = 8
                    )

                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedButton(
                            enabled = !updateState.isChecking,
                            onClick = {
                                onCheckUpdate()
                            }
                        ) {
                            Text(if (updateState.isChecking) "检查中..." else "检查更新")
                        }
                        OutlinedButton(onClick = { openBatterySettings() }) {
                            Text(if (isBatteryIgnored) "✓ 锁屏保活" else "开启锁屏保活")
                        }
                        OutlinedButton(onClick = {
                            showSettings = false
                            onOpenGuide()
                        }) {
                            Text("使用指南")
                        }
                        OutlinedButton(onClick = {
                            showSettings = false
                            showPromptEditor = true
                        }) {
                            Text("提示词：${state.activeWakeWord.ifBlank { "全部" }}")
                        }
                        OutlinedButton(onClick = {
                            showSettings = false
                            showAecTester = true
                        }) {
                            Text("AEC 实测")
                        }
                    }
                    updateState.statusMessage?.let { msg ->
                        Spacer(Modifier.height(6.dp))
                        Text(msg, fontSize = 12.sp, color = Color(0xFF58A6FF))
                    }
                    Spacer(Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2630)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("关于", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Spacer(Modifier.height(4.dp))
                            Text("当前版本：v${updateState.currentVersionName} (${BuildConfig.VERSION_CODE})", fontSize = 12.sp, color = Color(0xFF8B949E))
                            Spacer(Modifier.height(2.dp))
                            Text("Git 提交：${BuildConfig.GIT_COMMIT}", fontSize = 12.sp, color = Color(0xFF8B949E))
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "联系邮箱：codenong@gmail.com",
                                fontSize = 12.sp,
                                color = Color(0xFF58A6FF),
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString("codenong@gmail.com"))
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:codenong@gmail.com")))
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (draftOtaUrl.trim() != state.otaUrl) {
                        onSaveOtaUrl(draftOtaUrl)
                    }
                    if (draftDuckThreshold != state.musicDuckThreshold) {
                        onSaveMusicDuckThreshold(draftDuckThreshold)
                    }
                    if (draftDuckVolumePercent != state.musicDuckVolumePercent) {
                        onSaveMusicDuckVolumePercent(draftDuckVolumePercent)
                    }
                    showSettings = false
                }) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("取消")
                }
            }
        )
    }

    updateState.availableUpdate?.let { remote ->
        AlertDialog(
            onDismissRequest = {
                if (updateState.downloadProgress == null) onDismissUpdate()
            },
            title = { Text("发现新版本 v${remote.versionName}") },
            text = {
                Column {
                    if (remote.changelog.isNotBlank()) {
                        Text(remote.changelog, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                    }
                    updateState.downloadProgress?.let { progress ->
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("正在下载更新：$progress%", fontSize = 12.sp, color = Color.Gray)
                    }
                    updateState.statusMessage?.let { msg ->
                        Spacer(Modifier.height(6.dp))
                        Text(msg, fontSize = 12.sp, color = Color(0xFFFF7B72))
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = updateState.downloadProgress == null,
                    onClick = onDownloadUpdate
                ) {
                    Text(if (updateState.downloadProgress != null) "下载中..." else "立即更新")
                }
            },
            dismissButton = {
                if (updateState.downloadProgress == null) {
                    TextButton(onClick = onDismissUpdate) {
                        Text("稍后")
                    }
                }
            }
        )
    }

    if (showAecTester) {
        var isRunning by remember { mutableStateOf(false) }
        var isPlayingBack by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf("点击「开始实测」：先采 1 秒底噪，再分别测【开启 AEC】与【关闭 AEC】外放录音对比。") }
        var result by remember { mutableStateOf<AecTestResult?>(null) }
        val tester = remember(context) { AecTester(context.applicationContext) }

        DisposableEffect(Unit) {
            onSetAecTestActive(true)
            onDispose { onSetAecTestActive(false) }
        }

        AlertDialog(
            onDismissRequest = { if (!isRunning && !isPlayingBack) showAecTester = false },
            title = { Text("AEC 回声消除实测") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(statusText, fontSize = 13.sp, color = Color(0xFF8B949E))
                    result?.let { r ->
                        Spacer(Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1F2630)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(r.verdict, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF58A6FF))
                                Text("系统 AEC 支持: ${r.aecHardwareAvailable} · 实例启用: ${r.aecCreatedEnabled}", fontSize = 12.sp, color = Color.White)
                                Text("环境底噪平均幅度: ${r.noiseAvgAmp}", fontSize = 12.sp, color = Color(0xFF8B949E))
                                Text("开启 AEC 残余幅度: avg=${r.aecOnAvgAmp}, peak=${r.aecOnPeakAmp}", fontSize = 12.sp, color = Color(0xFF3FB950))
                                Text("关闭 AEC 基准幅度: avg=${r.aecOffAvgAmp}, peak=${r.aecOffPeakAmp}", fontSize = 12.sp, color = Color(0xFFF0883E))
                                Text("回声抑制比 (ERLE): ${"%.1f".format(r.erleDb)} dB", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            enabled = !isRunning && !isPlayingBack,
                            onClick = {
                                isPlayingBack = true
                                coroutineScope.launch {
                                    tester.playRecordedPcm(r.recordedAecOnPcm)
                                    isPlayingBack = false
                                }
                            }
                        ) {
                            Text(if (isPlayingBack) "回放中..." else "回放【开启 AEC】录到的声音")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isRunning && !isPlayingBack,
                    onClick = {
                        isRunning = true
                        result = null
                        coroutineScope.launch {
                            tester.runComparisonTest { msg ->
                                statusText = msg
                            }.onSuccess { res ->
                                result = res
                                statusText = "测试完成（可在 logcat 查看 XiaozhiAECTest）："
                            }.onFailure { err ->
                                statusText = "测试失败: ${err.message}"
                            }
                            isRunning = false
                        }
                    }
                ) {
                    Text(if (isRunning) "测试中..." else "开始实测")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isRunning && !isPlayingBack,
                    onClick = { showAecTester = false }
                ) {
                    Text("关闭")
                }
            }
        )
    }

    if (showPromptEditor) {
        var customWakeInput by remember(state.activeWakeWord) { mutableStateOf(state.activeWakeWord) }
        var customWakeTokens by remember(state.activeWakeWord, state.activeWakeTokens) {
            mutableStateOf(
                state.activeWakeTokens.ifBlank { onPreviewPromptTokens(state.activeWakeWord) }
            )
        }
        var customExitInput by remember(state.activeExitWord) { mutableStateOf(state.activeExitWord) }
        var customExitTokens by remember(state.activeExitWord, state.activeExitTokens) {
            mutableStateOf(
                state.activeExitTokens.ifBlank { onPreviewPromptTokens(state.activeExitWord) }
            )
        }
        var promptError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPromptEditor = false },
            title = { Text("修改提示词") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "输入汉字会自动生成拼音；如遇多音字（如「仔」zǎi），可直接微调下方拼音。",
                        fontSize = 12.sp,
                        color = Color(0xFF8B949E)
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customWakeInput,
                        onValueChange = {
                            customWakeInput = it
                            customWakeTokens = onPreviewPromptTokens(it)
                            promptError = null
                        },
                        label = { Text("唤醒词（留空监听全部预设）") },
                        placeholder = { Text("例如：蛋仔蛋仔") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customWakeTokens,
                        onValueChange = {
                            customWakeTokens = it
                            promptError = null
                        },
                        label = { Text("唤醒词拼音（声母韵母空格隔开）") },
                        placeholder = { Text("例如：d àn z ǎi d àn z ǎi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    promptError?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(err, fontSize = 12.sp, color = Color(0xFFFF7B72))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePromptKeywords(
                        customWakeInput,
                        customExitInput,
                        customWakeTokens,
                        customExitTokens
                    )
                        .onSuccess { showPromptEditor = false }
                        .onFailure { err -> promptError = err.message ?: "保存失败" }
                }) {
                    Text("保存")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val defWake = state.availableWakeWords.firstOrNull() ?: "小智小智"
                        val defExit = "小智退下"
                        customWakeInput = defWake
                        customWakeTokens = onPreviewPromptTokens(defWake)
                        customExitInput = defExit
                        customExitTokens = onPreviewPromptTokens(defExit)
                        promptError = null
                    }) {
                        Text("恢复默认")
                    }
                    TextButton(onClick = { showPromptEditor = false }) {
                        Text("取消")
                    }
                }
            }
        )
    }

    if (updateState.showGuide) {
        Dialog(
            onDismissRequest = onDismissGuide,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0E1117)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "小智使用指南",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = onDismissGuide) {
                            Text("跳过", color = Color(0xFF8B949E))
                        }
                    }
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(android.graphics.Color.parseColor("#0E1117"))
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                webViewClient = object : WebViewClient() {
                                    override fun onReceivedError(
                                        view: WebView,
                                        request: WebResourceRequest,
                                        error: WebResourceError
                                    ) {
                                        if (request.isForMainFrame &&
                                            request.url.toString() != XiaozhiViewModel.LOCAL_GUIDE_URL
                                        ) {
                                            view.loadUrl(XiaozhiViewModel.LOCAL_GUIDE_URL)
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView,
                                        request: WebResourceRequest,
                                        errorResponse: WebResourceResponse
                                    ) {
                                        if (request.isForMainFrame &&
                                            errorResponse.statusCode >= 400 &&
                                            request.url.toString() != XiaozhiViewModel.LOCAL_GUIDE_URL
                                        ) {
                                            view.loadUrl(XiaozhiViewModel.LOCAL_GUIDE_URL)
                                        }
                                    }
                                }
                                loadUrl(resolvedGuideUrl)
                            }
                        },
                        update = { view ->
                            if (view.url != resolvedGuideUrl &&
                                view.url != XiaozhiViewModel.LOCAL_GUIDE_URL
                            ) {
                                view.loadUrl(resolvedGuideUrl)
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = onDismissGuide,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("我知道了，开始使用")
                        }
                    }
                }
            }
        }
    }
}

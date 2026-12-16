package com.sleeppause.app.ui

import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sleeppause.app.core.PauseController
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.service.SleepTimerService
import com.sleeppause.app.util.appDetailsIntent
import com.sleeppause.app.util.batteryOptimizationIntent
import com.sleeppause.app.util.exactAlarmIntent
import com.sleeppause.app.util.formatDuration
import com.sleeppause.app.util.notificationListenerIntent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PRESET_DURATIONS = listOf(15, 30, 45, 60, 90, 120)

private const val OPPO_GUIDE =
    "1. 设置 → 应用 → 应用管理 →「睡眠定时」→ 允许自启动、允许关联启动、允许后台运行；\n" +
        "2. 设置 → 电池 → 应用耗电管理 →「睡眠定时」→ 开启「允许后台运行」「允许完全后台行为」；\n" +
        "3. 手机管家里的「睡眠待机优化」不要把它加进去；\n" +
        "4. 最近任务列表里，把「睡眠定时」卡片往下拉一下锁定；\n" +
        "5. 首次使用请打开「通知使用权」，否则只能靠抢占音频焦点来暂停。"

private const val TEST_PAUSE_HINT =
    "建议：睡前先打开常用的音频/视频 App（如微信小程序）播放，再点「立即测试暂停」，确认能停下来再睡觉。"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs(context) }

    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var timerEnd by remember { mutableLongStateOf(prefs.endElapsed) }
    var duration by remember { mutableIntStateOf(prefs.durationMin) }
    var smart by remember { mutableStateOf(prefs.smartMode) }
    var forceMute by remember { mutableStateOf(prefs.forceMute) }
    var report by remember { mutableStateOf(prefs.lastReport) }
    var guideExpanded by remember { mutableStateOf(false) }
    var resumeSignal by remember { mutableIntStateOf(0) }
    var customText by remember {
        val saved = prefs.durationMin
        mutableStateOf(if (saved in PRESET_DURATIONS) "" else saved.toString())
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeSignal++
                report = prefs.lastReport
                timerEnd = prefs.endElapsed
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // One-second ticker: drives the countdown and keeps the last report fresh
    // even when a timer fires while this screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            timerEnd = prefs.endElapsed
            report = prefs.lastReport
            delay(1_000L)
        }
    }

    val permissionStatus = remember(resumeSignal, context) {
        PermissionStatus.from(context)
    }

    val end = timerEnd
    val running = end > 0L
    val remaining = if (running) (end - now).coerceAtLeast(0L) else 0L
    val progress = if (running && prefs.durationMin > 0) {
        (1f - remaining / (prefs.durationMin * 60_000f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (running) "距离自动暂停还有" else "当前没有定时任务",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (running) formatDuration(remaining) else "—",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (running) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "到点后会先暂停媒体播放；若没生效会自动把媒体音量降到 0",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("定时时长", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PRESET_DURATIONS.forEach { min ->
                            FilterChip(
                                selected = duration == min,
                                onClick = {
                                    duration = min
                                    prefs.durationMin = min
                                    customText = ""
                                },
                                label = { Text("$min 分") },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                customText = digits
                                digits.toIntOrNull()?.takeIf { it in 1..1440 }?.let { custom ->
                                    duration = custom
                                    prefs.durationMin = custom
                                }
                            },
                            label = { Text("自定义（分钟）") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(160.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "当前：$duration 分钟",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (running) {
                        SleepTimerService.stop(context)
                        Toast.makeText(context, "已取消定时", Toast.LENGTH_SHORT).show()
                    } else {
                        SleepTimerService.start(context, duration)
                        Toast.makeText(
                            context,
                            "$duration 分钟后自动暂停播放",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    timerEnd = prefs.endElapsed
                    now = SystemClock.elapsedRealtime()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(
                    text = if (running) "取消定时" else "开始 $duration 分钟定时",
                    fontSize = 17.sp,
                )
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("执行方式", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    SettingSwitch(
                        title = "智能模式（推荐）",
                        desc = "到点时如果你还醒着（屏幕亮着），就等熄屏后再暂停，最长等 " +
                            "${prefs.smartMaxWaitMin} 分钟",
                        checked = smart,
                        onCheckedChange = {
                            smart = it
                            prefs.smartMode = it
                        },
                    )
                    SettingSwitch(
                        title = "兜底静音",
                        desc = "万一暂停没生效，自动把媒体音量降到 0，保证不会响一整夜（可在通知或这里恢复）",
                        checked = forceMute,
                        onCheckedChange = {
                            forceMute = it
                            prefs.forceMute = it
                        },
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("必要权限", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    PermissionRow(
                        title = "通知使用权",
                        desc = "让本应用能直接对其他播放器下达暂停指令，暂停更精准",
                        ok = permissionStatus.listener,
                        buttonText = if (permissionStatus.listener) "已授权" else "去授权",
                        onClick = {
                            runCatching { context.startActivity(notificationListenerIntent()) }
                        },
                    )
                    PermissionRow(
                        title = "后台运行（关闭电池优化）",
                        desc = "不开放的话，一小时之后本应用可能已经被系统杀掉",
                        ok = permissionStatus.battery,
                        buttonText = if (permissionStatus.battery) "已允许" else "去设置",
                        onClick = {
                            runCatching { context.startActivity(batteryOptimizationIntent()) }
                        },
                    )
                    PermissionRow(
                        title = "精确闹钟",
                        desc = "服务被杀时的最后兜底：到点把本应用唤醒执行暂停",
                        ok = permissionStatus.exactAlarm,
                        buttonText = if (permissionStatus.exactAlarm) "已允许" else "去设置",
                        onClick = {
                            exactAlarmIntent(context)?.let { intent ->
                                runCatching { context.startActivity(intent) }
                            }
                        },
                    )
                    PermissionRow(
                        title = "发送通知",
                        desc = "用于显示倒计时和执行结果",
                        ok = permissionStatus.postNotification,
                        buttonText = if (permissionStatus.postNotification) "已允许" else "去设置",
                        onClick = {
                            runCatching { context.startActivity(appDetailsIntent(context)) }
                        },
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { guideExpanded = !guideExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "OPPO / ColorOS 保活设置",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (guideExpanded) "收起" else "查看",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (guideExpanded) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = OPPO_GUIDE,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(batteryOptimizationIntent())
                                    }
                                },
                            ) { Text("电池设置") }
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(appDetailsIntent(context)) }
                                },
                            ) { Text("应用详情") }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("调试与恢复", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    Toast.makeText(
                                        context,
                                        "正在尝试停止播放…",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    val result = runCatching {
                                        PauseController.stopAll(context, prefs, thorough = true)
                                    }.getOrElse { error ->
                                        PauseController.Report(
                                            timeText = PauseController.nowText(),
                                            lines = listOf(
                                                "执行失败：${error.message ?: error.javaClass.simpleName}",
                                            ),
                                            success = false,
                                            muted = false,
                                        )
                                    }
                                    prefs.lastReport = result.toText()
                                    report = result.toText()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) { Text("立即测试暂停") }
                        OutlinedButton(
                            onClick = {
                                val restored = PauseController.restoreVolume(context, prefs)
                                Toast.makeText(
                                    context,
                                    if (restored) "媒体音量已恢复" else "当前没有被静音",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) { Text("恢复媒体音量") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = TEST_PAUSE_HINT,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("最近一次执行", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = report.ifBlank { "暂无记录" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                text = desc,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    title: String,
    desc: String,
    ok: Boolean,
    buttonText: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (ok) "✓ " else "! ",
                    color = if (ok) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    fontWeight = FontWeight.Bold,
                )
                Text(text = title, style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = desc,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.width(10.dp))
        // Always keep the button enabled: when a permission is missing this is
        // the only path to the relevant system settings page.
        OutlinedButton(onClick = onClick) {
            Text(buttonText)
        }
    }
}

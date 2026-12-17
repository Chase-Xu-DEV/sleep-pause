package com.sleeppause.app.ui

import android.Manifest
import android.app.AlarmManager
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.sleeppause.app.core.PauseController
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.service.SleepTimerService
import com.sleeppause.app.util.appDetailsIntent
import com.sleeppause.app.util.batteryOptimizationIntent
import com.sleeppause.app.util.exactAlarmIntent
import com.sleeppause.app.util.formatDuration
import com.sleeppause.app.util.isNotificationListenerEnabled
import com.sleeppause.app.util.notificationListenerIntent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()

    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    // prefs.endElapsed 是普通 SharedPreferences，不是 Compose 状态。
    // 单独保存成状态，启动/取消/到点清理时界面才会立即重组。
    var timerEnd by remember { mutableLongStateOf(prefs.endElapsed) }

    // 每秒刷新剩余时间，并同步一次截止时间（兜底，防止错过某次回调）。
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            timerEnd = prefs.endElapsed
            delay(1000)
        }
    }

    var duration by remember { mutableIntStateOf(prefs.durationMin) }
    var smart by remember { mutableStateOf(prefs.smartMode) }
    var forceMute by remember { mutableStateOf(prefs.forceMute) }
    var report by remember { mutableStateOf(prefs.lastReport) }
    var customText by remember { mutableStateOf("") }
    var guideExpanded by remember { mutableStateOf(false) }

    // 服务在后台清理任务、通知栏「停止定时」等也会改写 prefs；
    // 注册监听后，顶部倒计时无需等下一秒轮询或回到前台才更新。
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            timerEnd = prefs.endElapsed
            report = prefs.lastReport
        }
        prefs.registerChangeListener(listener)
        onDispose { prefs.unregisterChangeListener(listener) }
    }

    // 回到前台时刷新权限状态与执行日志
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumeSignal by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeSignal++
                timerEnd = prefs.endElapsed
                report = prefs.lastReport
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // 读取权限状态（resumeSignal 变化时重新计算）
    val status = remember(resumeSignal) { PermissionStatus.from(context) }

    val end = timerEnd
    val running = end > 0
    val remaining = if (running) (end - now).coerceAtLeast(0L) else 0L
    val progress = if (running && prefs.durationMin > 0) {
        (1f - remaining.toFloat() / (prefs.durationMin * 60_000f)).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 状态
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (running) "距离自动暂停还有" else "当前没有定时任务",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (running) formatDuration(remaining) else "—",
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(12.dp))
                    if (running) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "到点后会先暂停媒体播放；若没生效会自动把媒体音量降到 0",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 时长
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text("定时时长", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60, 90, 120).forEach { min ->
                            FilterChip(
                                selected = duration == min,
                                onClick = {
                                    duration = min
                                    prefs.durationMin = min
                                    customText = ""
                                },
                                label = { Text("$min 分") }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(4)
                                customText = digits
                                digits.toIntOrNull()?.let {
                                    if (it in 1..1440) {
                                        duration = it
                                        prefs.durationMin = it
                                    }
                                }
                            },
                            label = { Text("自定义（分钟）") },
                            singleLine = true,
                            modifier = Modifier.width(160.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "当前：$duration 分钟",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 主按钮
            Button(
                onClick = {
                    if (running) {
                        SleepTimerService.stop(context)
                        timerEnd = prefs.endElapsed
                        Toast.makeText(context, "已取消定时", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.durationMin = duration
                        SleepTimerService.start(context, duration)
                        // SharedPreferences.apply() 会同步更新内存值，所以这里能立刻拿到新截止时间。
                        timerEnd = prefs.endElapsed
                        Toast.makeText(
                            context, "$duration 分钟后自动暂停播放", Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    if (running) "取消定时" else "开始 $duration 分钟定时",
                    fontSize = 17.sp
                )
            }

            // 设置
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("执行方式", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    SettingSwitch(
                        title = "智能模式（推荐）",
                        desc = "到点时如果你还醒着（屏幕亮着），就等熄屏后再暂停，最长等 ${prefs.smartMaxWaitMin} 分钟",
                        checked = smart
                    ) {
                        smart = it
                        prefs.smartMode = it
                    }
                    SettingSwitch(
                        title = "兜底静音",
                        desc = "万一暂停没生效，自动把媒体音量降到 0，保证不会响一整夜（可在通知或这里恢复）",
                        checked = forceMute
                    ) {
                        forceMute = it
                        prefs.forceMute = it
                    }
                }
            }

            // 权限
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("必要权限", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    PermissionRow(
                        title = "通知使用权",
                        desc = "让本应用能直接对其他播放器下达暂停指令，暂停更精准",
                        ok = status.listener,
                        buttonText = if (status.listener) "已授权" else "去授权"
                    ) { context.startActivity(notificationListenerIntent()) }
                    PermissionRow(
                        title = "后台运行（关闭电池优化）",
                        desc = "不开放的话，一小时之后本应用可能已经被系统杀掉",
                        ok = status.battery,
                        buttonText = if (status.battery) "已允许" else "去设置"
                    ) { runCatching { context.startActivity(batteryOptimizationIntent()) } }
                    PermissionRow(
                        title = "精确闹钟",
                        desc = "服务被杀时的最后兜底：到点把本应用唤醒执行暂停",
                        ok = status.exactAlarm,
                        buttonText = if (status.exactAlarm) "已允许" else "去设置"
                    ) { exactAlarmIntent(context)?.let { context.startActivity(it) } }
                    PermissionRow(
                        title = "发送通知",
                        desc = "用于显示倒计时和执行结果",
                        ok = status.postNotification,
                        buttonText = if (status.postNotification) "已允许" else "去设置"
                    ) { context.startActivity(appDetailsIntent(context)) }
                }
            }

            // 通用 Android 保活指引（不绑定任何厂商）
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "后台保活提示",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { guideExpanded = !guideExpanded }) {
                            Text(if (guideExpanded) "收起" else "查看")
                        }
                    }
                    if (guideExpanded) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            """
    1. 先完成上方「必要权限」中的四项授权。
    2. 打开「设置 → 应用 → 睡眠定时 → 电池」，把后台活动设为「无限制 / 不优化 / 允许后台运行」（菜单名称因系统而异）。
    3. 如果系统提供「自启动」「关联启动」「允许后台活动」等开关，请一并开启。
    4. 在系统「手机管家 / 安全中心 / 电池」等管理页面，关闭对本应用的「睡眠待机优化」「省电限制」或「一键清理」。
    5. 在最近任务界面，用卡片菜单里的「锁定」（或下拉、长按）锁定本应用，避免清理后台时被结束。
    原生 Android 通常完成前两步即可；部分国内厂商系统还需要第 3–5 步。菜单路径会在不同系统上有差异，可在设置里搜索“电池优化”“自启动”“后台运行”。
                            """.trimIndent(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row {
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(batteryOptimizationIntent()) }
                            }) { Text("电池优化") }
                            Spacer(Modifier.width(10.dp))
                            OutlinedButton(onClick = {
                                context.startActivity(appDetailsIntent(context))
                            }) { Text("应用详情") }
                        }
                    }
                }
            }

            // 手动操作
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("调试与恢复", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row {
                        OutlinedButton(onClick = {
                            scope.launch {
                                Toast.makeText(context, "正在尝试停止播放…", Toast.LENGTH_SHORT).show()
                                val result = PauseController.stopAll(context, prefs)
                                prefs.lastReport = result.toText()
                                report = result.toText()
                            }
                        }) { Text("立即测试暂停") }
                        Spacer(Modifier.width(10.dp))
                        OutlinedButton(onClick = {
                            val done = PauseController.restoreVolume(context, prefs)
                            Toast.makeText(
                                context,
                                if (done) "媒体音量已恢复" else "当前没有被静音",
                                Toast.LENGTH_SHORT
                            ).show()
                        }) { Text("恢复媒体音量") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "建议：睡前先打开常用的音视频 App（例如微信小程序）播放，再点「立即测试暂停」，确认能停下来再睡觉。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 日志
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("最近一次执行", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        report.ifBlank { "暂无记录" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    title: String,
    desc: String,
    ok: Boolean,
    buttonText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (ok) "✓ " else "! ",
                    color = if (ok) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
                Text(title, style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        // 未授权时也必须能点，才能进入系统授权/设置页面。
        OutlinedButton(onClick = onClick) {
            Text(buttonText)
        }
    }
}

private data class PermissionStatus(
    val listener: Boolean,
    val battery: Boolean,
    val exactAlarm: Boolean,
    val postNotification: Boolean
) {
    companion object {
        fun from(context: android.content.Context): PermissionStatus {
            val pm = context.getSystemService<PowerManager>()
            val battery = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService<AlarmManager>()?.canScheduleExactAlarms() ?: false
            } else true
            return PermissionStatus(
                listener = isNotificationListenerEnabled(context),
                battery = battery,
                exactAlarm = exact,
                postNotification = NotificationManagerCompat.from(context).areNotificationsEnabled()
            )
        }
    }
}

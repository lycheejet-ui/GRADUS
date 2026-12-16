package com.gradus.app.presentation

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gradus.app.agent.WeeklyReportReminder
import com.gradus.app.ui.theme.GradusCard

@Composable
fun WeeklyReportReminderSettings(onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val saved = remember(context) { WeeklyReportReminder.read(context) }
    var enabled by remember(context) { mutableStateOf(saved.enabled) }
    var day by remember(context) { mutableIntStateOf(saved.dayOfWeek) }
    var hour by remember(context) { mutableIntStateOf(saved.hour) }
    var minute by remember(context) { mutableIntStateOf(saved.minute) }

    fun persistSchedule() {
        WeeklyReportReminder.updateSchedule(context, day, hour, minute)
    }
    fun activate() {
        WeeklyReportReminder.enable(context, day, hour, minute)
        enabled = true
        onMessage("每周提醒已开启。系统可能因省电策略稍晚送达。")
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) activate() else onMessage("没有通知权限，周报提醒未开启。")
    }

    GradusCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("每周训练周报提醒", style = MaterialTheme.typography.titleMedium)
                    Text("只在本机提醒你打开洞察回顾训练数据，不会在后台调用 AI 或上传数据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = { turnOn ->
                    if (!turnOn) {
                        WeeklyReportReminder.disable(context)
                        enabled = false
                        onMessage("每周提醒已关闭。")
                    } else if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else activate()
                })
            }
            Text("提醒日期", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dayNames.forEachIndexed { index, label ->
                    val value = index + 1
                    FilterChip(selected = day == value, onClick = { day = value; persistSchedule() }, label = { Text(label) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("提醒时间", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = {
                    TimePickerDialog(context, { _, selectedHour, selectedMinute ->
                        hour = selectedHour
                        minute = selectedMinute
                        persistSchedule()
                    }, hour, minute, true).show()
                }) { Text("%02d:%02d".format(hour, minute)) }
            }
            Text("由 Android 后台任务按所选时间附近发送，具体送达时间受系统省电策略影响。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

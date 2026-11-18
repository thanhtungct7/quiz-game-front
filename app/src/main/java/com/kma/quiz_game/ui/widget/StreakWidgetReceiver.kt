package com.kma.quiz_game.ui.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * Thứ mà manifest trỏ tới. Ở đây chẳng có gì ngoài cái widget nó chứa -- receiver tồn tại vì
 * framework cần một `BroadcastReceiver` cho `APPWIDGET_UPDATE`, còn lại thì Glance lo.
 */
class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakWidget()
}

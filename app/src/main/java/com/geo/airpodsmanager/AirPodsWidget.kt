package com.geo.airpodsmanager

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

class AirPodsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val saved = AirPodsStore.prefs(context)

        provideContent {
            val state = currentState<Preferences>()
            fun value(k: String) = state[intPreferencesKey(k)] ?: saved.getInt(k, -1)

            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF17171C))
                    .cornerRadius(24.dp)
                    .padding(8.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Izq" to "left", "Der" to "right", "Estuche" to "case").forEach { (label, k) ->
                    val v = value(k)
                    val color = when {
                        v < 0 -> Color.Gray
                        v <= 20 -> Color(0xFFF87171)
                        else -> Color(0xFF4ADE80)
                    }
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (v >= 0) "$v%" else "--",
                            style = TextStyle(
                                color = ColorProvider(color),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = label,
                            style = TextStyle(color = ColorProvider(Color.LightGray), fontSize = 11.sp)
                        )
                    }
                }
            }
        }
    }
}

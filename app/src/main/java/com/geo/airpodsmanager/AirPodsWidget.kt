package com.geo.airpodsmanager

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

class AirPodsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("airpods_prefs", Context.MODE_PRIVATE)
        val left = prefs.getInt("left", -1)
        val right = prefs.getInt("right", -1)
        val case = prefs.getInt("case", -1)

        fun fmt(v: Int) = if (v >= 0) "$v%" else "--"

        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF1E1E24))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Alignment.CenterHorizontally
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "L", style = TextStyle(color = ColorProvider(Color.LightGray)))
                    Text(text = fmt(left), style = TextStyle(color = ColorProvider(Color.White)))
                }
                Spacer(modifier = GlanceModifier.width(16.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "R", style = TextStyle(color = ColorProvider(Color.LightGray)))
                    Text(text = fmt(right), style = TextStyle(color = ColorProvider(Color.White)))
                }
                Spacer(modifier = GlanceModifier.width(16.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Estuche", style = TextStyle(color = ColorProvider(Color.LightGray)))
                    Text(text = fmt(case), style = TextStyle(color = ColorProvider(Color(0xFF4ADE80))))
                }
            }
        }
    }
}

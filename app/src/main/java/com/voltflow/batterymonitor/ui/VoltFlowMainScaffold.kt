package com.voltflow.batterymonitor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltflow.batterymonitor.ui.screens.DesignScreen
import com.voltflow.batterymonitor.ui.screens.DetailsScreen
import com.voltflow.batterymonitor.ui.screens.HistoryScreen
import com.voltflow.batterymonitor.ui.screens.SettingsScreen
import com.voltflow.batterymonitor.ui.screens.UsageScreen
import com.voltflow.batterymonitor.ui.theme.Vf
import com.voltflow.batterymonitor.ui.theme.t
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel

private data class NavTab(val icon: String, val en: String, val ro: String)

private val TABS = listOf(
    NavTab("▯", "Details", "Detalii"),
    NavTab("◍", "Design", "Design"),
    NavTab("↺", "History", "Istoric"),
    NavTab("〰", "Usage", "Utilizare"),
    NavTab("⚙", "Settings", "Setări")
)

@Composable
fun VoltFlowMainScaffold(viewModel: BatteryViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = tab != 0) { tab = 0 }

    Column(
        Modifier
            .fillMaxSize()
            .background(Vf.c.bgApp)
    ) {
        // Top app bar
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("⚡", color = Vf.c.green, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                "VoltFlow",
                fontSize = 21.sp,
                fontWeight = FontWeight.Medium,
                color = Vf.c.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // Content
        val scroll = rememberScrollState()
        LaunchedEffect(tab) { scroll.scrollTo(0) }
        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = if (tab == 1) 0.dp else 16.dp)
                    .padding(top = 4.dp, bottom = 16.dp)
            ) {
                when (tab) {
                    0 -> DetailsScreen(viewModel)
                    1 -> DesignScreen(viewModel)
                    2 -> HistoryScreen(viewModel)
                    3 -> UsageScreen(viewModel)
                    else -> SettingsScreen(viewModel)
                }
            }
        }

        // Bottom navigation
        Row(
            Modifier
                .fillMaxWidth()
                .background(Vf.c.bgNav)
                .navigationBarsPadding()
                .height(74.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TABS.forEachIndexed { i, nt ->
                val active = i == tab
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { tab = i },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) Vf.c.pillActive else Vf.c.bgNav),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(nt.icon, fontSize = 16.sp, color = if (active) Vf.c.greenBright else Vf.c.textSecondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t(nt.en, nt.ro),
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) Vf.c.textPrimary else Vf.c.textSecondary
                    )
                }
            }
        }
    }
}

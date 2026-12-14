package com.voltflow.batterymonitor.ui

import android.content.Intent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.voltflow.batterymonitor.ui.aod.AodChargingActivity
import com.voltflow.batterymonitor.ui.screens.GraphsScreen
import com.voltflow.batterymonitor.ui.screens.HealthScreen
import com.voltflow.batterymonitor.ui.screens.HistoryScreen
import com.voltflow.batterymonitor.ui.screens.LiveDashboardScreen
import com.voltflow.batterymonitor.ui.screens.SettingsScreen
import com.voltflow.batterymonitor.ui.theme.AmoledBackground
import com.voltflow.batterymonitor.ui.theme.AmoledSurface
import com.voltflow.batterymonitor.ui.theme.ElectricCyan
import com.voltflow.batterymonitor.ui.theme.ElectricEmerald
import com.voltflow.batterymonitor.ui.theme.TextPrimary
import com.voltflow.batterymonitor.ui.theme.TextSecondary
import com.voltflow.batterymonitor.ui.viewmodel.BatteryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoltFlowMainScaffold(viewModel: BatteryViewModel) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    val navItems = listOf(
        "Live" to Icons.Default.Bolt,
        "Graphs" to Icons.Default.ShowChart,
        "Health" to Icons.Default.Favorite,
        "History" to Icons.Default.History,
        "Settings" to Icons.Default.Settings
    )

    Scaffold(
        containerColor = AmoledBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "VoltFlow",
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            context.startActivity(Intent(context, AodChargingActivity::class.java))
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Launch AMOLED Always-On Display",
                            tint = ElectricCyan
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AmoledBackground)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = AmoledSurface) {
                navItems.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ElectricEmerald,
                            selectedTextColor = ElectricEmerald,
                            indicatorColor = ElectricEmerald.copy(alpha = 0.16f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (selectedTab) {
            0 -> LiveDashboardScreen(viewModel = viewModel, modifier = modifier)
            1 -> GraphsScreen(viewModel = viewModel, modifier = modifier)
            2 -> HealthScreen(viewModel = viewModel, modifier = modifier)
            3 -> HistoryScreen(viewModel = viewModel, modifier = modifier)
            4 -> SettingsScreen(viewModel = viewModel, modifier = modifier)
        }
    }
}

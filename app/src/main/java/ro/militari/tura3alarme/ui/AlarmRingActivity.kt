package ro.militari.tura3alarme.ui

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.militari.tura3alarme.alarm.AlarmReceiver
import ro.militari.tura3alarme.alarm.AlarmService
import ro.militari.tura3alarme.data.ScheduleRepository

class AlarmRingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val repo = ScheduleRepository(this)
        val userFontScale = repo.getFontScale()

        val timeText = intent.getStringExtra(AlarmReceiver.EXTRA_TIME_TEXT) ?: "10:30"
        val dateText = intent.getStringExtra(AlarmReceiver.EXTRA_DATE_TEXT) ?: ""
        val shiftBadge = intent.getStringExtra(AlarmReceiver.EXTRA_SHIFT_BADGE) ?: "TURĂ"
        val title = intent.getStringExtra(AlarmReceiver.EXTRA_TITLE) ?: "Alarmă Tură"
        val message = intent.getStringExtra(AlarmReceiver.EXTRA_MESSAGE) ?: ""
        val snoozeMinutes = intent.getIntExtra(AlarmReceiver.EXTRA_SNOOZE_MINUTES, 5)

        setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * userFontScale
                )
            ) {
                AlarmRingScreen(
                    timeText = timeText,
                    dateText = dateText,
                    shiftBadge = shiftBadge,
                    title = title,
                    message = message,
                    snoozeMinutes = snoozeMinutes,
                    onSnooze = {
                        val svc = Intent(this, AlarmService::class.java).apply {
                            action = AlarmService.ACTION_SNOOZE
                            putExtra(AlarmReceiver.EXTRA_TITLE, title)
                            putExtra(AlarmReceiver.EXTRA_MESSAGE, message)
                            putExtra(AlarmReceiver.EXTRA_SHIFT_BADGE, shiftBadge)
                            putExtra(AlarmReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                        }
                        startService(svc)
                        finish()
                    },
                    onDismiss = {
                        val svc = Intent(this, AlarmService::class.java).apply {
                            action = AlarmService.ACTION_STOP
                        }
                        startService(svc)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun AlarmRingScreen(
    timeText: String,
    dateText: String,
    shiftBadge: String,
    title: String,
    message: String,
    snoozeMinutes: Int,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val bgNavy = Color(0xFF0F172A)
    val cardNavy = Color(0xFF1E293B)
    val accentYellow = Color(0xFFFACC15)
    val coralRed = Color(0xFFF43F5E)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgNavy)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = accentYellow,
            shape = CircleShape
        ) {
            Text(
                text = shiftBadge,
                color = Color(0xFF0F172A),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeText,
                color = Color.White,
                fontSize = 76.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            if (dateText.isNotBlank()) {
                Text(
                    text = dateText,
                    color = Color(0xFF94A3B8),
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Box(
            modifier = Modifier
                .size(96.dp)
                .background(accentYellow.copy(alpha = 0.15f), CircleShape)
                .border(2.dp, accentYellow.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = accentYellow,
                modifier = Modifier.size(48.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (message.isNotBlank()) {
                Surface(
                    color = cardNavy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        color = Color(0xFFE2E8F0),
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onSnooze,
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text(
                    text = "AMÂNĂ ($snoozeMinutes MIN)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = coralRed)
            ) {
                Text(
                    text = "OPREȘTE ALARMA",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

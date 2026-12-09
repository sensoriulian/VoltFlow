package ro.militari.tura3alarme

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ro.militari.tura3alarme.alarm.AlarmScheduler
import ro.militari.tura3alarme.data.ScheduleRepository
import ro.militari.tura3alarme.logic.ShiftCalculator
import ro.militari.tura3alarme.model.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = ScheduleRepository(this)
        val scheduler = AlarmScheduler(this)
        scheduler.rescheduleAllUpcoming(repository)

        setContent {
            Tura3App(repository = repository, scheduler = scheduler)
        }
    }
}

val BgNavy = Color(0xFF0F172A)
val TopBarNavy = Color(0xFF0B1120)
val CardNavy = Color(0xFF1E293B)
val CardNavyLight = Color(0xFF283548)
val AccentYellow = Color(0xFFFACC15)
val DimYellow = Color(0xFFFEF08A)
val AmiazaPink = Color(0xFFFDA4AF)
val NoapteTeal = Color(0xFF5EEAD4)
val LiberWhite = Color(0xFFF8FAFC)

val BadgeCoGreen = Color(0xFF16A34A)
val BadgeLiber1Green = Color(0xFF15803D)
val BadgeSuplOrange = Color(0xFFEA580C)

fun shiftColor(shift: ShiftType): Color = when (shift) {
    ShiftType.DIMINEATA -> DimYellow
    ShiftType.AMIAZA -> AmiazaPink
    ShiftType.NOAPTE -> NoapteTeal
    ShiftType.LIBER -> LiberWhite
}

fun overrideBadgeColor(status: DayStatusOverride): Color = when (status) {
    DayStatusOverride.CO -> BadgeCoGreen
    DayStatusOverride.LIBER_1 -> BadgeLiber1Green
    DayStatusOverride.SUPL -> BadgeSuplOrange
    DayStatusOverride.NONE -> Color.Transparent
}

fun holidayCardColor(category: HolidayCategory): Color = when (category) {
    HolidayCategory.CHRISTMAS -> Color(0xFF14532D)
    HolidayCategory.NEW_YEAR -> Color(0xFF312E81)
    HolidayCategory.NATIONAL -> Color(0xFF1E3A8A)
    HolidayCategory.EASTER -> Color(0xFF701A75)
    HolidayCategory.RELIGIOUS -> Color(0xFF4C1D95)
    HolidayCategory.SPECIAL -> Color(0xFF7C2D12)
}

@Composable
fun Tura3App(repository: ScheduleRepository, scheduler: AlarmScheduler) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var fontScaleMultiplier by remember { mutableFloatStateOf(repository.getFontScale()) }
    var profileTitle by remember { mutableStateOf(repository.getProfileTitle()) }
    var depotName by remember { mutableStateOf(repository.getDepotName()) }
    var showHolidays by remember { mutableStateOf(repository.isShowHolidaysEnabled()) }
    var shiftHoursPerDay by remember { mutableIntStateOf(repository.getShiftHoursPerDay()) }

    var editingShiftType by remember { mutableStateOf<ShiftType?>(null) }
    var editingSpecificDate by remember { mutableStateOf<LocalDate?>(null) }
    var quickPopupDate by remember { mutableStateOf<LocalDate?>(null) }
    var showCycleEditorScreen by remember { mutableStateOf(false) }

    val activeRule = remember(refreshTrigger) {
        repository.getActiveCycleRuleForDate(LocalDate.now())
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * fontScaleMultiplier
        )
    ) {
        if (showCycleEditorScreen) {
            CycleEditorScreen(
                repository = repository,
                onBack = { showCycleEditorScreen = false },
                onApplied = {
                    scheduler.rescheduleAllUpcoming(repository)
                    refreshTrigger++
                    showCycleEditorScreen = false
                    Toast.makeText(context, "Programul și alarmele au fost actualizate!", Toast.LENGTH_LONG).show()
                }
            )
            return@CompositionLocalProvider
        }

        if (editingShiftType != null) {
            ShiftConfigScreen(
                shiftType = editingShiftType!!,
                specificDate = editingSpecificDate,
                profileTitle = profileTitle,
                repository = repository,
                onBack = {
                    editingShiftType = null
                    editingSpecificDate = null
                },
                onSaved = {
                    scheduler.rescheduleAllUpcoming(repository)
                    refreshTrigger++
                    editingShiftType = null
                    editingSpecificDate = null
                    Toast.makeText(context, "Alarmele au fost salvate și programate!", Toast.LENGTH_SHORT).show()
                }
            )
            return@CompositionLocalProvider
        }

        Scaffold(
            containerColor = BgNavy,
            topBar = {
                Surface(color = TopBarNavy) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = profileTitle,
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = depotName,
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Surface(
                                color = CardNavy,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { showCycleEditorScreen = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Ciclu: ${activeRule.formattedPattern()}",
                                        color = AccentYellow,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Modifică ciclul",
                                        tint = AccentYellow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            color = AccentYellow.copy(alpha = 0.15f),
                            shape = CircleShape,
                            modifier = Modifier.clickable { showCycleEditorScreen = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = AccentYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Program", color = AccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = TopBarNavy) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        label = { Text("Calendar", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentYellow,
                            selectedTextColor = AccentYellow,
                            indicatorColor = CardNavy,
                            unselectedIconColor = Color(0xFF94A3B8),
                            unselectedTextColor = Color(0xFF94A3B8)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Alarm, contentDescription = null) },
                        label = { Text("Alarme", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentYellow,
                            selectedTextColor = AccentYellow,
                            indicatorColor = CardNavy,
                            unselectedIconColor = Color(0xFF94A3B8),
                            unselectedTextColor = Color(0xFF94A3B8)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Setări", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentYellow,
                            selectedTextColor = AccentYellow,
                            indicatorColor = CardNavy,
                            unselectedIconColor = Color(0xFF94A3B8),
                            unselectedTextColor = Color(0xFF94A3B8)
                        )
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                when (selectedTab) {
                    0 -> CalendarTab(
                        repository = repository,
                        refreshTrigger = refreshTrigger,
                        onDayClick = { date -> quickPopupDate = date }
                    )
                    1 -> AlarmsOverviewTab(
                        profileTitle = profileTitle,
                        repository = repository,
                        refreshTrigger = refreshTrigger,
                        onConfigureShift = { shift ->
                            editingSpecificDate = null
                            editingShiftType = shift
                        }
                    )
                    2 -> SettingsTab(
                        scheduler = scheduler,
                        repository = repository,
                        refreshTrigger = refreshTrigger,
                        fontScaleMultiplier = fontScaleMultiplier,
                        onFontScaleChanged = { newScale ->
                            fontScaleMultiplier = newScale
                            repository.setFontScale(newScale)
                        },
                        showHolidays = showHolidays,
                        onShowHolidaysChanged = { enabled ->
                            showHolidays = enabled
                            repository.setShowHolidaysEnabled(enabled)
                            refreshTrigger++
                        },
                        shiftHoursPerDay = shiftHoursPerDay,
                        onShiftHoursChanged = { newHours ->
                            shiftHoursPerDay = newHours
                            repository.setShiftHoursPerDay(newHours)
                            refreshTrigger++
                        },
                        currentProfileTitle = profileTitle,
                        currentDepotName = depotName,
                        onSaveProfileAndDepot = { newTitle, newDepot ->
                            repository.setProfileTitle(newTitle)
                            repository.setDepotName(newDepot)
                            profileTitle = repository.getProfileTitle()
                            depotName = repository.getDepotName()
                            scheduler.rescheduleAllUpcoming(repository)
                            refreshTrigger++
                            Toast.makeText(context, "Depoul și numele au fost salvate!", Toast.LENGTH_SHORT).show()
                        },
                        onOpenCycleEditor = { showCycleEditorScreen = true },
                        onImported = {
                            fontScaleMultiplier = repository.getFontScale()
                            profileTitle = repository.getProfileTitle()
                            depotName = repository.getDepotName()
                            showHolidays = repository.isShowHolidaysEnabled()
                            shiftHoursPerDay = repository.getShiftHoursPerDay()
                            scheduler.rescheduleAllUpcoming(repository)
                            refreshTrigger++
                        },
                        onResetCycle = {
                            repository.resetCycleRulesToDefault()
                            scheduler.rescheduleAllUpcoming(repository)
                            refreshTrigger++
                            Toast.makeText(context, "Program resetat la 1-1-2-3-3-L-L-L", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        if (quickPopupDate != null) {
            val date = quickPopupDate!!
            val info = remember(date, refreshTrigger) { repository.getDayScheduleInfo(date) }
            var pendingStatus by remember(date) { mutableStateOf(info.override) }
            var personalNoteInput by remember(date) { mutableStateOf(info.personalNote) }
            var selectedOvertimeShift by remember(date) {
                mutableStateOf(repository.getOvertimeShiftForDate(date) ?: ShiftType.DIMINEATA)
            }

            val monthName = date.month.getDisplayName(TextStyle.FULL, Locale("ro", "RO"))
                .replaceFirstChar { it.uppercase() }

            AlertDialog(
                onDismissRequest = { quickPopupDate = null },
                containerColor = CardNavy,
                title = {
                    Column {
                        Text(
                            text = "${date.dayOfMonth} $monthName ${date.year}",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tură ciclu: ${info.baseShift.fullName} (${info.baseShift.hoursLabel})",
                            color = shiftColor(info.baseShift),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (info.holiday != null) {
                            val h = info.holiday
                            Surface(
                                color = holidayCardColor(h.category),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AccentYellow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = h.emoji, fontSize = 24.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = h.name,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = h.subtitle,
                                            color = Color(0xFFE2E8F0),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Pontaj calendaristic exact 00:00 - 24:00 pe această zi
                        Surface(
                            color = BgNavy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Pontaj calendaristic (00:00 – 24:00):",
                                    color = AccentYellow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "• Ore lucrate în această zi: ${info.calendarHoursWorked}h",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (info.isFestiveOrWeekendCalendarDay)
                                        "• Festive & Weekend (00:00–24:00): ${info.calendarFestiveWeekendHours}h"
                                    else
                                        "• Zi lucrătoare obișnuită (Luni–Vineri)",
                                    color = if (info.isFestiveOrWeekendCalendarDay) NoapteTeal else Color(0xFF94A3B8),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        OutlinedTextField(
                            value = personalNoteInput,
                            onValueChange = { personalNoteInput = it },
                            singleLine = true,
                            label = { Text("Notiță personală (ex. Uitate la dep)", color = Color(0xFF94A3B8), fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.EditNote, contentDescription = null, tint = AccentYellow)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = AccentYellow
                            )
                        )

                        Text(
                            text = "Alege statusul zilei:",
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusChoiceButton(
                                label = "Normal",
                                isSelected = pendingStatus == DayStatusOverride.NONE,
                                activeColor = AccentYellow,
                                activeTextColor = BgNavy,
                                onClick = { pendingStatus = DayStatusOverride.NONE },
                                modifier = Modifier.weight(1f)
                            )
                            StatusChoiceButton(
                                label = "CO",
                                isSelected = pendingStatus == DayStatusOverride.CO,
                                activeColor = BadgeCoGreen,
                                activeTextColor = Color.White,
                                onClick = { pendingStatus = DayStatusOverride.CO },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusChoiceButton(
                                label = "Liber1",
                                isSelected = pendingStatus == DayStatusOverride.LIBER_1,
                                activeColor = BadgeLiber1Green,
                                activeTextColor = Color.White,
                                onClick = { pendingStatus = DayStatusOverride.LIBER_1 },
                                modifier = Modifier.weight(1f)
                            )
                            StatusChoiceButton(
                                label = "Supl.",
                                isSelected = pendingStatus == DayStatusOverride.SUPL,
                                activeColor = BadgeSuplOrange,
                                activeTextColor = Color.White,
                                onClick = { pendingStatus = DayStatusOverride.SUPL },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (pendingStatus == DayStatusOverride.SUPL && info.baseShift == ShiftType.LIBER) {
                            Surface(
                                color = BgNavy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Alarme pentru tura suplimentară:",
                                        color = AccentYellow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(ShiftType.DIMINEATA, ShiftType.AMIAZA, ShiftType.NOAPTE).forEach { st ->
                                            val sel = selectedOvertimeShift == st
                                            FilterChip(
                                                selected = sel,
                                                onClick = { selectedOvertimeShift = st },
                                                label = { Text(st.shortName, fontSize = 11.sp, maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = AccentYellow,
                                                    selectedLabelColor = BgNavy,
                                                    labelColor = Color.White
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            color = BgNavy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                        ) {
                            val confirmMsg = when (pendingStatus) {
                                DayStatusOverride.CO ->
                                    "Confirmi concediu (CO) pe ${date.dayOfMonth} $monthName? Alarmele de tură din această zi vor fi oprite automat."
                                DayStatusOverride.LIBER_1 ->
                                    "Confirmi Liber1 pe ${date.dayOfMonth} $monthName? Alarmele de tură din această zi vor fi oprite automat."
                                DayStatusOverride.SUPL ->
                                    if (info.baseShift == ShiftType.LIBER)
                                        "Confirmi ore suplimentare (Supl.) pe ${date.dayOfMonth} $monthName cu alarme de ${selectedOvertimeShift.fullName}?"
                                    else
                                        "Confirmi ore suplimentare (Supl.) pe ${date.dayOfMonth} $monthName? Alarmele de tură rămân active."
                                DayStatusOverride.NONE ->
                                    "Salvezi modificările pentru ${date.dayOfMonth} $monthName (${info.baseShift.fullName})?"
                            }
                            Text(
                                text = confirmMsg,
                                color = Color(0xFFE2E8F0),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        TextButton(
                            onClick = {
                                repository.setPersonalNoteForDate(date, personalNoteInput)
                                quickPopupDate = null
                                editingSpecificDate = date
                                editingShiftType = info.effectiveAlarmShift
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Default.Alarm, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Modifică orele de alarmă ale zilei (${info.activeAlarms.size} active)",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val otShift = if (pendingStatus == DayStatusOverride.SUPL && info.baseShift == ShiftType.LIBER) {
                                selectedOvertimeShift
                            } else null
                            repository.setDayOverrideStatus(date, pendingStatus, otShift)
                            repository.setPersonalNoteForDate(date, personalNoteInput)
                            scheduler.rescheduleAllUpcoming(repository)
                            refreshTrigger++
                            quickPopupDate = null
                            Toast.makeText(context, "Salvat pentru ${date.dayOfMonth} $monthName!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentYellow),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = BgNavy, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CONFIRMĂ", color = BgNavy, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { quickPopupDate = null }) {
                        Text("Anulează", color = Color(0xFF94A3B8))
                    }
                }
            )
        }
    }
}

@Composable
fun StatusChoiceButton(
    label: String,
    isSelected: Boolean,
    activeColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isSelected) activeColor else BgNavy,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(46.dp)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color.White else Color(0xFF334155),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (isSelected) activeTextColor else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CalendarTab(
    repository: ScheduleRepository,
    refreshTrigger: Int,
    onDayClick: (LocalDate) -> Unit
) {
    var currentMonth by remember {
        val now = LocalDate.now()
        mutableStateOf(if (now.year >= 2026) YearMonth.of(now.year, now.month) else YearMonth.of(2026, 12))
    }

    val monthUpperName = remember(currentMonth) {
        currentMonth.month.getDisplayName(TextStyle.FULL, Locale("ro", "RO")).uppercase(Locale("ro", "RO"))
    }

    val monthTitle = remember(currentMonth) {
        val m = currentMonth.month.getDisplayName(TextStyle.FULL, Locale("ro", "RO"))
            .replaceFirstChar { it.uppercase() }
        "$m ${currentMonth.year}"
    }

    val summary = remember(currentMonth, refreshTrigger) {
        repository.getMonthlyPontajSummary(currentMonth)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardNavy, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Luna anterioară", tint = Color.White)
            }
            Text(
                text = monthTitle,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Luna următoare", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val weekDays = listOf("Luni", "Marți", "Mier", "Joi", "Vin", "Sâm", "Dum")
        Row(modifier = Modifier.fillMaxWidth()) {
            weekDays.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    color = if (idx >= 5) AmiazaPink else Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val firstDayOfMonth = currentMonth.atDay(1)
        val leadingEmptyCells = firstDayOfMonth.dayOfWeek.value - 1
        val totalDays = currentMonth.lengthOfMonth()
        val totalCells = ((leadingEmptyCells + totalDays + 6) / 7) * 7
        val today = LocalDate.now()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (row in 0 until (totalCells / 7)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNumber = cellIndex - leadingEmptyCells + 1
                        if (dayNumber in 1..totalDays) {
                            val date = currentMonth.atDay(dayNumber)
                            val info = remember(date, refreshTrigger) { repository.getDayScheduleInfo(date) }
                            val bg = shiftColor(info.baseShift)
                            val isToday = date == today
                            val hasOverride = info.override != DayStatusOverride.NONE

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .then(
                                        if (isToday) Modifier.border(2.5.dp, Color(0xFFEF4444), RoundedCornerShape(8.dp))
                                        else Modifier
                                    )
                                    .clickable { onDayClick(date) }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(horizontal = 3.dp, vertical = 2.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dayNumber.toString(),
                                            color = BgNavy,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (info.holiday != null) {
                                                Text(
                                                    text = info.holiday.emoji,
                                                    fontSize = 11.sp,
                                                    maxLines = 1
                                                )
                                            } else if (info.personalNote.isNotEmpty()) {
                                                Icon(
                                                    imageVector = Icons.Default.StickyNote2,
                                                    contentDescription = null,
                                                    tint = Color(0xFF1D4ED8),
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                            if (info.activeAlarms.isNotEmpty()) {
                                                Icon(
                                                    imageVector = Icons.Default.Notifications,
                                                    contentDescription = null,
                                                    tint = BgNavy,
                                                    modifier = Modifier.size(10.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = info.baseShift.shortName,
                                        color = BgNavy,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                }

                                if (hasOverride) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .background(overrideBadgeColor(info.override)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = info.override.cellBadgeText,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardNavy.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // CARD SUMAR LUNĂ (Varianta B: 00:00 - 24:00, exact ca în poza aprobată)
        // =========================================================================
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SUMAR LUNĂ • $monthUpperName ${currentMonth.year}",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                Text(
                    text = "🌙 Ore de noapte: ${summary.nightHoursTotal}h (${summary.nightShiftsCount} ture)",
                    color = NoapteTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "🎉 Festive & Weekend (00:00–24:00): ${summary.festiveWeekendHours}h (${summary.festiveWeekendDaysCount} zile)",
                    color = AccentYellow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val suplSuffix = if (summary.suplDays > 0) " • Supl.: ${summary.suplDays}" else ""
                Text(
                    text = "📊 Normă: ${summary.normalWorkHours}h (${summary.normalWorkDays} ture) • CO: ${summary.coDays} zile • Liber1: ${summary.liber1Days} zile$suplSuffix",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CycleEditorScreen(
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onApplied: () -> Unit
) {
    val currentRule = remember { repository.getActiveCycleRuleForDate(LocalDate.now()) }
    var patternCode by remember { mutableStateOf(currentRule.patternCode) }

    var anchorDay by remember { mutableIntStateOf(currentRule.anchorDate.dayOfMonth) }
    var anchorMonth by remember { mutableIntStateOf(currentRule.anchorDate.monthValue) }
    var anchorYear by remember { mutableIntStateOf(currentRule.anchorDate.year) }

    var scopeMode by remember { mutableIntStateOf(1) }
    var targetMonth by remember { mutableIntStateOf(12) }
    var targetMonthYear by remember { mutableIntStateOf(2026) }
    var startYear by remember { mutableIntStateOf(2026) }
    var endYear by remember { mutableIntStateOf(2028) }

    val safeAnchorDate = remember(anchorDay, anchorMonth, anchorYear) {
        val ym = YearMonth.of(anchorYear, anchorMonth)
        LocalDate.of(anchorYear, anchorMonth, anchorDay.coerceIn(1, ym.lengthOfMonth()))
    }

    val parsedShifts = remember(patternCode) {
        ShiftCalculator.parsePattern(patternCode)
    }

    Scaffold(
        containerColor = BgNavy,
        topBar = {
            Surface(color = TopBarNavy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Înapoi", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "Modificare Program / Ciclu",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Setează secvența (ex. 11233LLL) și generează automat",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(color = CardNavy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. SECVENȚA PROGRAMULUI (${patternCode.length} zile în ciclu):",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    OutlinedTextField(
                        value = patternCode,
                        onValueChange = { input ->
                            val filtered = input.uppercase().filter { it in listOf('1', '2', '3', 'L') }
                            if (filtered.length <= 24) {
                                patternCode = filtered
                            }
                        },
                        singleLine = true,
                        label = { Text("Cod ciclu (1, 2, 3, L)", color = Color(0xFF94A3B8)) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AccentYellow
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickButtons = listOf(
                            Triple("1", "Dim", DimYellow),
                            Triple("2", "Amz", AmiazaPink),
                            Triple("3", "Npt", NoapteTeal),
                            Triple("L", "Lib", LiberWhite)
                        )
                        quickButtons.forEach { (code, label, bg) ->
                            Button(
                                onClick = { if (patternCode.length < 24) patternCode += code },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = bg)
                            ) {
                                Text("+$code ($label)", color = BgNavy, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (patternCode.isNotEmpty()) patternCode = patternCode.dropLast(1) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Șterge", color = Color.White, fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { patternCode = "" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Golește tot", color = AmiazaPink, fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    if (patternCode.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            parsedShifts.forEachIndexed { idx, (shift, _) ->
                                Surface(
                                    color = shiftColor(shift),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("Z${idx + 1}", color = BgNavy.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(shift.code, color = BgNavy, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(color = CardNavy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "2. DATA DE ÎNCEPUT (Ziua 1 din secvență):",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Alege data calendaristică în care începe prima poziție (${parsedShifts.firstOrNull()?.first?.fullName ?: "Dimineață"}):",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StepperBox(
                            label = "Zi",
                            valueText = anchorDay.toString(),
                            onMinus = {
                                val maxD = YearMonth.of(anchorYear, anchorMonth).lengthOfMonth()
                                anchorDay = if (anchorDay <= 1) maxD else anchorDay - 1
                            },
                            onPlus = {
                                val maxD = YearMonth.of(anchorYear, anchorMonth).lengthOfMonth()
                                anchorDay = if (anchorDay >= maxD) 1 else anchorDay + 1
                            },
                            modifier = Modifier.weight(1f)
                        )
                        val monthShort = LocalDate.of(2026, anchorMonth, 1).month
                            .getDisplayName(TextStyle.SHORT, Locale("ro", "RO"))
                            .replaceFirstChar { it.uppercase() }
                        StepperBox(
                            label = "Lună",
                            valueText = monthShort,
                            onMinus = { anchorMonth = if (anchorMonth <= 1) 12 else anchorMonth - 1 },
                            onPlus = { anchorMonth = if (anchorMonth >= 12) 1 else anchorMonth + 1 },
                            modifier = Modifier.weight(1f)
                        )
                        StepperBox(
                            label = "An",
                            valueText = anchorYear.toString(),
                            onMinus = { if (anchorYear > 2025) anchorYear-- },
                            onPlus = { if (anchorYear < 2035) anchorYear++ },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TextButton(
                        onClick = {
                            val today = LocalDate.now()
                            anchorDay = today.dayOfMonth
                            anchorMonth = today.monthValue
                            anchorYear = today.year
                        }
                    ) {
                        Icon(Icons.Default.Today, contentDescription = null, tint = AccentYellow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Setează data de azi (${LocalDate.now()})", color = AccentYellow, fontSize = 13.sp)
                    }
                }
            }

            Surface(color = CardNavy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "3. GENEREAZĂ AUTOMAT PROGRAMUL PE:",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Surface(
                        color = if (scopeMode == 0) CardNavyLight else BgNavy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (scopeMode == 0) 2.dp else 1.dp,
                                color = if (scopeMode == 0) AccentYellow else Color(0xFF334155),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { scopeMode = 0 }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = scopeMode == 0,
                                    onClick = { scopeMode = 0 },
                                    colors = RadioButtonDefaults.colors(selectedColor = AccentYellow)
                                )
                                Text("Toată luna selectată", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            if (scopeMode == 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val mName = LocalDate.of(targetMonthYear, targetMonth, 1).month
                                    .getDisplayName(TextStyle.FULL, Locale("ro", "RO"))
                                    .replaceFirstChar { it.uppercase() }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StepperBox(
                                        label = "Luna",
                                        valueText = mName,
                                        onMinus = { targetMonth = if (targetMonth <= 1) 12 else targetMonth - 1 },
                                        onPlus = { targetMonth = if (targetMonth >= 12) 1 else targetMonth + 1 },
                                        modifier = Modifier.weight(1.3f)
                                    )
                                    StepperBox(
                                        label = "Anul",
                                        valueText = targetMonthYear.toString(),
                                        onMinus = { if (targetMonthYear > 2026) targetMonthYear-- },
                                        onPlus = { if (targetMonthYear < 2035) targetMonthYear++ },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = if (scopeMode == 1) CardNavyLight else BgNavy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (scopeMode == 1) 2.dp else 1.dp,
                                color = if (scopeMode == 1) AccentYellow else Color(0xFF334155),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { scopeMode = 1 }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = scopeMode == 1,
                                    onClick = { scopeMode = 1 },
                                    colors = RadioButtonDefaults.colors(selectedColor = AccentYellow)
                                )
                                Text("Un interval de ani (ex. 2026 – 2028)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            if (scopeMode == 1) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StepperBox(
                                        label = "Din anul",
                                        valueText = startYear.toString(),
                                        onMinus = { if (startYear > 2026) startYear-- },
                                        onPlus = {
                                            if (startYear < 2035) {
                                                startYear++
                                                if (endYear < startYear) endYear = startYear
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StepperBox(
                                        label = "Până în anul",
                                        valueText = endYear.toString(),
                                        onMinus = { if (endYear > startYear) endYear-- },
                                        onPlus = { if (endYear < 2035) endYear++ },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val sanitized = ShiftCalculator.sanitizePatternCode(patternCode)
                    val (validFrom, validTo, desc) = if (scopeMode == 0) {
                        val ym = YearMonth.of(targetMonthYear, targetMonth)
                        val mName = ym.month.getDisplayName(TextStyle.FULL, Locale("ro", "RO"))
                            .replaceFirstChar { it.uppercase() }
                        Triple(ym.atDay(1), ym.atEndOfMonth(), "Luna $mName $targetMonthYear")
                    } else {
                        Triple(
                            LocalDate.of(startYear, 1, 1),
                            LocalDate.of(endYear, 12, 31),
                            "Anii $startYear – $endYear"
                        )
                    }
                    val newRule = CycleRule(
                        patternCode = sanitized,
                        anchorDate = safeAnchorDate,
                        validFrom = validFrom,
                        validTo = validTo,
                        scopeDescription = desc
                    )
                    repository.addOrApplyCycleRule(newRule)
                    onApplied()
                },
                enabled = patternCode.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = AccentYellow)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = BgNavy)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "GENEREAZĂ PROGRAMUL & ALARMELE",
                    color = BgNavy,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun StepperBox(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BgNavy,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onMinus, modifier = Modifier.size(28.dp)) {
                    Text("-", color = AccentYellow, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = valueText,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onPlus, modifier = Modifier.size(28.dp)) {
                    Text("+", color = AccentYellow, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AlarmsOverviewTab(
    profileTitle: String,
    repository: ScheduleRepository,
    refreshTrigger: Int,
    onConfigureShift: (ShiftType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Configurare Alarme • $profileTitle",
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Apasă pe o tură pentru a adăuga sau modifica alarmele de trezire și task-urile pe tabletă.",
            color = Color(0xFF94A3B8),
            fontSize = 13.sp
        )

        ShiftType.entries.forEach { shift ->
            val rules = remember(shift, refreshTrigger) { repository.getTemplateForShift(shift) }
            val activeCount = rules.count { it.enabled }
            val bg = shiftColor(shift)

            Surface(
                color = bg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onConfigureShift(shift) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${shift.fullName} (${shift.hoursLabel})",
                                color = BgNavy,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$activeCount alarme active",
                                color = BgNavy.copy(alpha = 0.75f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editează",
                            tint = BgNavy
                        )
                    }

                    if (rules.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        rules.take(4).forEach { rule ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rule.formattedTime(),
                                    color = BgNavy,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "• ${rule.title}",
                                    color = BgNavy.copy(alpha = 0.85f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftConfigScreen(
    shiftType: ShiftType,
    specificDate: LocalDate?,
    profileTitle: String,
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val initialRules = remember(shiftType, specificDate) {
        if (specificDate != null) repository.getRawRulesForDate(specificDate)
        else repository.getTemplateForShift(shiftType)
    }

    var rules by remember { mutableStateOf(initialRules) }
    var editingRule by remember { mutableStateOf<AlarmRule?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }
    var showMultiplySheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BgNavy,
        topBar = {
            Surface(color = TopBarNavy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Înapoi", tint = Color.White)
                        }
                        Column {
                            Text(
                                text = "Configurare: ${shiftType.fullName}",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$profileTitle • ${shiftType.hoursLabel}",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(onClick = { showMultiplySheet = true }) {
                        Text(
                            text = "Salvare",
                            color = AccentYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val preShift = rules.filter { it.category == AlarmCategory.PRE_SHIFT }
                val tabletTasks = rules.filter { it.category == AlarmCategory.TABLET_TASK }

                item {
                    Text(
                        text = "ALARME PREGĂTIRE (Înainte de tură)",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                if (preShift.isEmpty()) {
                    item {
                        Text("Nicio alarmă de pregătire setată.", color = Color(0xFF64748B), fontSize = 13.sp)
                    }
                } else {
                    items(preShift, key = { it.id }) { rule ->
                        AlarmRuleRow(
                            rule = rule,
                            onToggle = { enabled ->
                                rules = rules.map { if (it.id == rule.id) it.copy(enabled = enabled) else it }
                            },
                            onEdit = { editingRule = rule },
                            onDelete = { rules = rules.filterNot { it.id == rule.id } }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "TASK-URI PE TABLETĂ (În timpul programului)",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Alarme multiple setate după ora de intrare",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }

                if (tabletTasks.isEmpty()) {
                    item {
                        Text("Niciun task pe tabletă adăugat încă.", color = Color(0xFF64748B), fontSize = 13.sp)
                    }
                } else {
                    items(tabletTasks, key = { it.id }) { rule ->
                        AlarmRuleRow(
                            rule = rule,
                            onToggle = { enabled ->
                                rules = rules.map { if (it.id == rule.id) it.copy(enabled = enabled) else it }
                            },
                            onEdit = { editingRule = rule },
                            onDelete = { rules = rules.filterNot { it.id == rule.id } }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { isAddingNew = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentYellow),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, AccentYellow)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = AccentYellow)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Adaugă Alarmă / Task Tabletă",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
        }
    }

    if (isAddingNew || editingRule != null) {
        AddOrEditAlarmDialog(
            shiftType = shiftType,
            existingRule = editingRule,
            onDismiss = {
                isAddingNew = false
                editingRule = null
            },
            onConfirm = { savedRule ->
                rules = if (editingRule != null) {
                    rules.map { if (it.id == savedRule.id) savedRule else it }
                } else {
                    rules + savedRule
                }
                isAddingNew = false
                editingRule = null
            }
        )
    }

    if (showMultiplySheet) {
        val targetDate = specificDate ?: LocalDate.now()
        var selectedOption by remember { mutableIntStateOf(if (specificDate != null) 0 else 2) }

        ModalBottomSheet(
            onDismissRequest = { showMultiplySheet = false },
            containerColor = CardNavy
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Multiplică setările – ${shiftType.fullName}",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Aplică pe intervalul:", color = AccentYellow, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))

                val monthName = targetDate.month.getDisplayName(TextStyle.FULL, Locale("ro", "RO"))
                    .replaceFirstChar { it.uppercase() }

                val options = listOf(
                    "Doar această zi (${targetDate.dayOfMonth} $monthName ${targetDate.year})",
                    "Toată luna ($monthName ${targetDate.year})",
                    "Toți anii (2026 – 2030)"
                )

                options.forEachIndexed { index, label ->
                    val isSelected = selectedOption == index
                    Surface(
                        color = if (isSelected) CardNavyLight else BgNavy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) AccentYellow else Color(0xFF334155),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedOption = index }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedOption = index },
                                colors = RadioButtonDefaults.colors(selectedColor = AccentYellow)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ℹ Ocolește automat zilele Libere, CO și Liber1",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val scope = when (selectedOption) {
                            0 -> ApplyScope.OnlyThisDay(targetDate)
                            1 -> ApplyScope.WholeMonth(targetDate.year, targetDate.monthValue, shiftType)
                            else -> ApplyScope.WholeYear(shiftType)
                        }
                        repository.applyRulesWithScope(rules, scope)
                        showMultiplySheet = false
                        onSaved()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentYellow)
                ) {
                    Text(
                        text = when (selectedOption) {
                            0 -> "APLICĂ PE ACEASTĂ ZI"
                            1 -> "APLICĂ PE TOATĂ LUNA"
                            else -> "APLICĂ PE TOȚI ANII"
                        },
                        color = BgNavy,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun AlarmRuleRow(
    rule: AlarmRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = CardNavy,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = rule.formattedTime(),
                color = if (rule.enabled) Color.White else Color(0xFF64748B),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.title,
                    color = if (rule.enabled) Color.White else Color(0xFF64748B),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                if (rule.message.isNotBlank()) {
                    Text(
                        text = rule.message,
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (rule.cycleDayFilter != CycleDayFilter.BOTH_DAYS) {
                    Text(
                        text = rule.cycleDayFilter.label,
                        color = AccentYellow,
                        fontSize = 11.sp
                    )
                }
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFF14B8A6)
                )
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Editează", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Șterge", tint = Color(0xFFF43F5E), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditAlarmDialog(
    shiftType: ShiftType,
    existingRule: AlarmRule?,
    onDismiss: () -> Unit,
    onConfirm: (AlarmRule) -> Unit
) {
    var category by remember { mutableStateOf(existingRule?.category ?: AlarmCategory.TABLET_TASK) }
    var cycleDayFilter by remember { mutableStateOf(existingRule?.cycleDayFilter ?: CycleDayFilter.BOTH_DAYS) }
    var title by remember { mutableStateOf(existingRule?.title ?: "Pornire task-uri tabletă") }
    var message by remember { mutableStateOf(existingRule?.message ?: "Intră în aplicația de pe tabletă și pornește task-urile") }
    val snoozeMinutes = existingRule?.snoozeMinutes ?: 5

    val defaultHour = existingRule?.hour ?: when (shiftType) {
        ShiftType.DIMINEATA -> 10
        ShiftType.AMIAZA -> 16
        ShiftType.NOAPTE -> 0
        ShiftType.LIBER -> 9
    }
    val defaultMinute = existingRule?.minute ?: 30
    val timePickerState = rememberTimePickerState(initialHour = defaultHour, initialMinute = defaultMinute, is24Hour = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardNavy,
        title = {
            Text(
                text = if (existingRule == null) "Adaugă Alarmă Nouă" else "Editează Alarma",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Tip alarmă:", color = AccentYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlarmCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentYellow,
                                selectedLabelColor = BgNavy,
                                labelColor = Color.White
                            )
                        )
                    }
                }

                Text("2. Selectează ora:", color = AccentYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimeInput(state = timePickerState)
                }

                Text("3. Denumire modificabilă:", color = AccentYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AccentYellow
                    )
                )

                Text("4. Mesaj afișat la declanșare:", color = AccentYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AccentYellow
                    )
                )

                if (shiftType != ShiftType.LIBER) {
                    Text("5. Zilele din ciclu:", color = AccentYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CycleDayFilter.entries.forEach { f ->
                            FilterChip(
                                selected = cycleDayFilter == f,
                                onClick = { cycleDayFilter = f },
                                label = {
                                    Text(
                                        when (f) {
                                            CycleDayFilter.BOTH_DAYS -> "Ambele"
                                            CycleDayFilter.DAY_1_ONLY -> "Ziua 1"
                                            CycleDayFilter.DAY_2_ONLY -> "Ziua 2"
                                        },
                                        fontSize = 11.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentYellow,
                                    selectedLabelColor = BgNavy,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rule = AlarmRule(
                        id = existingRule?.id ?: java.util.UUID.randomUUID().toString(),
                        hour = timePickerState.hour,
                        minute = timePickerState.minute,
                        title = title.ifBlank { "Alarmă Tură" },
                        message = message,
                        category = category,
                        cycleDayFilter = cycleDayFilter,
                        snoozeMinutes = snoozeMinutes,
                        enabled = existingRule?.enabled ?: true
                    )
                    onConfirm(rule)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentYellow)
            ) {
                Text("ADAUGĂ ÎN LISTĂ", color = BgNavy, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anulează", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
fun SettingsTab(
    scheduler: AlarmScheduler,
    repository: ScheduleRepository,
    refreshTrigger: Int,
    fontScaleMultiplier: Float,
    onFontScaleChanged: (Float) -> Unit,
    showHolidays: Boolean,
    onShowHolidaysChanged: (Boolean) -> Unit,
    shiftHoursPerDay: Int,
    onShiftHoursChanged: (Int) -> Unit,
    currentProfileTitle: String,
    currentDepotName: String,
    onSaveProfileAndDepot: (String, String) -> Unit,
    onOpenCycleEditor: () -> Unit,
    onResetCycle: () -> Unit,
    onImported: () -> Unit = {}
) {
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(repository.exportAllToJson().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Setările au fost exportate!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Eroare la export: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            } catch (e: Exception) { null }
            if (text != null && repository.importAllFromJson(text)) {
                onImported()
                Toast.makeText(context, "Setările au fost importate și alarmele reprogramate!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Fișier invalid – nu s-a importat nimic.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val cycleRules = remember(refreshTrigger) { repository.getCycleRules() }

    var editableTitle by remember(currentProfileTitle) { mutableStateOf(currentProfileTitle) }
    var editableDepot by remember(currentDepotName) { mutableStateOf(currentDepotName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Setări Program și Alarme",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Pontaj Calendaristic (00:00 – 24:00)",
                    color = AccentYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "Calculează automat orele de noapte (8h/tură) și orele festive & weekend strict pe intervalul 00:00 – 24:00 (2h înainte de miezul nopții + 6h dimineața):",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ore per tură:", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (shiftHoursPerDay > 4) onShiftHoursChanged(shiftHoursPerDay - 1) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("-", color = AccentYellow, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Text("${shiftHoursPerDay}h", color = AccentYellow, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        OutlinedButton(
                            onClick = { if (shiftHoursPerDay < 12) onShiftHoursChanged(shiftHoursPerDay + 1) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("+", color = AccentYellow, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF334155))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Sărbători legale & zile festive",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Afișează pictograma sărbătorii în calendar și include zilele legale în calculul 00:00–24:00.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = showHolidays,
                        onCheckedChange = onShowHolidaysChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BadgeCoGreen
                        )
                    )
                }
            }
        }

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FormatSize, contentDescription = null, tint = AccentYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mărire scris peste tot",
                            color = AccentYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Surface(
                        color = AccentYellow,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${(fontScaleMultiplier * 100).roundToInt()}%",
                            color = BgNavy,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "Trage bara spre dreapta pentru a mări textul în calendar, alarme și mesaje:",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("A", color = Color(0xFF94A3B8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = fontScaleMultiplier,
                        onValueChange = { onFontScaleChanged(it) },
                        valueRange = 0.85f..1.45f,
                        steps = 11,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = AccentYellow,
                            activeTrackColor = AccentYellow,
                            inactiveTrackColor = BgNavy
                        )
                    )
                    Text("A", color = AccentYellow, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onFontScaleChanged(1.0f) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Normal (100%)", color = Color.White, fontSize = 12.sp, maxLines = 1)
                    }
                    Button(
                        onClick = { onFontScaleChanged(1.25f) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = CardNavyLight)
                    ) {
                        Text("Mare (125%)", color = AccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Business, contentDescription = null, tint = AccentYellow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Depou & Identificare Tură",
                        color = AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Text(
                    text = "Personalizează numele depoului și tura (util și pentru colegii din alte depouri):",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )

                OutlinedTextField(
                    value = editableDepot,
                    onValueChange = { editableDepot = it },
                    singleLine = true,
                    label = { Text("Nume Depou / Unitate", color = Color(0xFF94A3B8)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AccentYellow
                    )
                )

                OutlinedTextField(
                    value = editableTitle,
                    onValueChange = { editableTitle = it },
                    singleLine = true,
                    label = { Text("Tură & Nume (ex. Tura 3 - Iulian)", color = Color(0xFF94A3B8)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AccentYellow
                    )
                )

                Button(
                    onClick = { onSaveProfileAndDepot(editableTitle, editableDepot) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentYellow),
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = BgNavy)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SALVEAZĂ DEPOUL ȘI NUMELE", color = BgNavy, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Program & Rotație Ture (Ciclu)",
                    color = AccentYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Modifică secvența (ex. 11233LLL) și generează automat calendarul pe toată luna sau pe un interval de ani.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )

                cycleRules.forEach { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgNavy, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.formattedPattern(), color = AccentYellow, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Start: ${rule.anchorDate} • ${rule.scopeDescription}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        }
                    }
                }

                Button(
                    onClick = onOpenCycleEditor,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentYellow),
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.EditCalendar, contentDescription = null, tint = BgNavy)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("MODIFICĂ PROGRAMUL (11233LLL)", color = BgNavy, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                if (cycleRules.size > 1 || cycleRules.firstOrNull()?.id != "default_tura3") {
                    OutlinedButton(
                        onClick = onResetCycle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Resetează la 1-1-2-3-3-L-L-L implicit", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                }
            }
        }

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Backup setări",
                    color = AccentYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Salvează programul, alarmele, CO-urile și notițele într-un fișier. Îl poți importa după reinstalare sau pe alt telefon.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { exportLauncher.launch("ProgramTure-backup-${LocalDate.now()}.json") },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentYellow),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, tint = BgNavy)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("EXPORT", color = BgNavy, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = AccentYellow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("IMPORT", color = AccentYellow, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Test rapid pe telefon",
                    color = AccentYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Programează o alarmă de probă peste 5 secunde ca să vezi exact cum sună și cum afișează mesajul pentru tabletă.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )
                Button(
                    onClick = {
                        scheduler.scheduleTestAlarmInSeconds(5, currentDepotName)
                        Toast.makeText(context, "Alarma de test va suna în 5 secunde!", Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentYellow),
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = BgNavy)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("TESTEAZĂ ALARMA ACUM (5 SEC)", color = BgNavy, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        Surface(
            color = CardNavy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Permisiuni Android importante",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Pentru ca alarma să sune la minutul exact și când ecranul este blocat, verifică aceste două setări:",
                    color = Color(0xFF94A3B8),
                    fontSize = 13.sp
                )

                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("1. Permite Alarme Exacte", color = Color.White)
                }

                OutlinedButton(
                    onClick = {
                        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                        if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        } else {
                            Toast.makeText(context, "Optimizarea bateriei este deja dezactivată!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("2. Dezactivează Economisire Baterie", color = Color.White)
                }
            }
        }
    }
}

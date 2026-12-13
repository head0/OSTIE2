package ostie.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ostie.core.app.SkyPill
import ostie.core.grid.LatLon
import ostie.core.sky.NoTime
import ostie.core.sky.Passage
import ostie.core.sky.SkyDay
import ostie.core.sky.clockText
import ostie.core.sky.offsetText
import ostie.core.sky.skyDay
import java.util.Calendar
import java.util.TimeZone

data class SkyChoice(
    val pills: Set<SkyPill>,
    val huntingOffset: Int,
)

data class SkyPlace(
    val at: LatLon,
    /** The phone's position, or else the crosshair's place. */
    val atMe: Boolean,
)

/** The local midnights around today, then tomorrow, in the phone's time zone (a day may have 23 or 25 h). */
private fun midnights(): List<Long> {
    val day = Calendar.getInstance()
    day.set(Calendar.HOUR_OF_DAY, 0)
    day.set(Calendar.MINUTE, 0)
    day.set(Calendar.SECOND, 0)
    day.set(Calendar.MILLISECOND, 0)
    return List(3) { day.timeInMillis.also { day.add(Calendar.DAY_OF_MONTH, 1) } }
}

private fun clock(at: Long) = clockText(at, TimeZone.getDefault().getOffset(at) / 1000)

/** The pills chosen in Settings; touching one opens the sheet with today and tomorrow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkyPills(
    choice: SkyChoice,
    place: SkyPlace?,
    side: Alignment.Horizontal,
    modifier: Modifier = Modifier,
) {
    if (choice.pills.isEmpty() || place == null) return
    // Looked at every minute, so that the pills change day at midnight.
    val days by produceState(midnights()) {
        while (true) {
            delay(60_000)
            value = midnights()
        }
    }
    val sky = remember(place.at, days) { (0..1).map { skyDay(place.at, days[it], days[it + 1]) } }
    var open by rememberSaveable { mutableStateOf(false) }
    val pills = SkyPill.entries.filter { it in choice.pills }
    Column(modifier, horizontalAlignment = side) {
        // The sheet takes the pills' place: a landscape screen has no height for both.
        if (open) {
            BackHandler { open = false }
            // Clear of the buttons at the bottom right.
            val clear = if (side == Alignment.End) Modifier.padding(end = 16.dp) else Modifier
            SkySheet(pills, sky, choice.huntingOffset, place.atMe, clear) { open = false }
        } else {
            // Beside the readout in landscape: no wider than what it leaves.
            val room = (LocalConfiguration.current.screenWidthDp - 300).dp
            FlowRow(
                if (side == Alignment.End) Modifier.widthIn(max = room) else Modifier,
                horizontalArrangement = Arrangement.spacedBy(6.dp, side),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pills.forEach { Pill(it, sky[0], choice.huntingOffset) { open = true } }
            }
        }
    }
}

@Composable
private fun Pill(
    pill: SkyPill,
    today: SkyDay,
    offset: Int,
    onClick: () -> Unit,
) {
    val value = value(pill, today, offset)
    val text =
        when (pill) {
            SkyPill.SUNRISE -> "↑ $value"
            SkyPill.SUNSET -> "↓ $value"
            SkyPill.END_OF_DAYLIGHT -> stringResource(R.string.sky_dusk_short, value)
            SkyPill.HUNTING_LIGHT -> stringResource(R.string.sky_hunting_value, value)
            SkyPill.MOON -> "☾ $value"
        }
    // An arrow says little to a screen reader.
    val spoken = stringResource(pillLabel(pill)) + " " + value
    BasicText(
        text,
        style = smallStyle().copy(color = Look.palette.ink, fontWeight = FontWeight.Bold),
        modifier =
            Modifier
                .shadow(3.dp, Look.CORNERS)
                .background(Look.palette.panel, Look.CORNERS)
                .clickable(onClick = onClick)
                .semantics { contentDescription = spoken }
                .padding(horizontal = 9.dp, vertical = 6.dp),
    )
}

/** What a sun or moon line says for one day. */
@Composable
private fun value(
    pill: SkyPill,
    day: SkyDay,
    offset: Int,
): String =
    when (pill) {
        SkyPill.SUNRISE -> time(day.sun.rises, day.sun, R.string.sky_polar_day, R.string.sky_polar_night)
        SkyPill.SUNSET -> time(day.sun.sets, day.sun, R.string.sky_polar_day, R.string.sky_polar_night)
        SkyPill.END_OF_DAYLIGHT ->
            time(day.twilight.sets, day.twilight, R.string.sky_no_night, R.string.sky_no_daylight)
        SkyPill.HUNTING_LIGHT -> {
            val light = day.huntingLight(offset)
            val from = time(light.rises, light, R.string.sky_polar_day, R.string.sky_polar_night)
            if (light.noTime != NoTime.NONE_TODAY) {
                from
            } else {
                from + "–" + time(light.sets, light, R.string.sky_polar_day, R.string.sky_polar_night)
            }
        }
        SkyPill.MOON -> "${day.moonLit} %"
    }

/** A time, or what the core says there is instead. */
@Composable
private fun time(
    at: Long?,
    passage: Passage,
    upAllDay: Int,
    downAllDay: Int,
): String =
    when {
        at != null -> clock(at)
        passage.noTime == NoTime.UP_ALL_DAY -> stringResource(upAllDay)
        passage.noTime == NoTime.DOWN_ALL_DAY -> stringResource(downAllDay)
        else -> stringResource(R.string.sky_none)
    }

/** Today and tomorrow, for what is shown as pills. */
@Composable
private fun SkySheet(
    pills: List<SkyPill>,
    days: List<SkyDay>,
    offset: Int,
    atMe: Boolean,
    modifier: Modifier,
    onClose: () -> Unit,
) {
    val style = smallStyle().copy(color = Look.palette.ink)
    val bold = style.copy(fontWeight = FontWeight.Bold)

    @Composable
    fun line(
        label: String,
        today: String,
        tomorrow: String,
        values: TextStyle = style,
    ) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(label, style = bold, modifier = Modifier.width(96.dp))
        BasicText(today, style = values, modifier = Modifier.width(82.dp))
        BasicText(tomorrow, style = values, modifier = Modifier.width(82.dp))
    }
    Column(
        modifier
            .shadow(6.dp, Look.CORNERS)
            .background(Look.palette.panel, Look.CORNERS)
            .clickable(onClick = onClose)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        line("", stringResource(R.string.sky_today), stringResource(R.string.sky_tomorrow), bold)
        pills.forEach { pill ->
            val label = stringResource(pillLabel(pill))
            val name = if (pill == SkyPill.HUNTING_LIGHT) "$label ${offsetText(offset)}" else label
            line(name, value(pill, days[0], offset), value(pill, days[1], offset))
            if (pill == SkyPill.MOON) {
                val phases = stringArrayResource(R.array.moon_phases)
                line("", phases[days[0].moonPhase.ordinal], phases[days[1].moonPhase.ordinal])
                val (today, tomorrow) =
                    days.map { time(it.moon.rises, it.moon, R.string.sky_moon_up, R.string.sky_moon_down) }
                line(stringResource(R.string.sky_moonrise), today, tomorrow)
                val (down, next) =
                    days.map { time(it.moon.sets, it.moon, R.string.sky_moon_up, R.string.sky_moon_down) }
                line(stringResource(R.string.sky_moonset), down, next)
            }
        }
        val note = if (atMe) R.string.sky_at_me else R.string.sky_at_crosshair
        // As wide as the three columns, or the note would widen the sheet over the readout.
        BasicText(stringResource(note), style = style, modifier = Modifier.width(276.dp))
    }
}

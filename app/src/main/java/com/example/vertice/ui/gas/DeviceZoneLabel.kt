package com.example.vertice.ui.gas

import java.time.*
import java.util.*

fun deviceZoneLabel(zone: ZoneId, now: Instant, locale: Locale = Locale.getDefault()): String {
    val name = TimeZone.getTimeZone(zone.id).getDisplayName(zone.rules.isDaylightSavings(now), TimeZone.LONG, locale)
    val offset = zone.rules.getOffset(now).id.let { if (it == "Z") "+00:00" else it }
    return "${zone.id} · $name (UTC$offset)"
}

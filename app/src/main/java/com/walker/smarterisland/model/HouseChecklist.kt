/*
 * Smarter Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.walker.smarterisland.model

import org.json.JSONObject
import java.util.Locale

/** One row of the Walker Info house checklist: a group an eye should check, its first bad item and how bad. */
data class HouseChecklistRow(
    val label: String,
    val okDetail: String,
    /** First bad item's name, null when the group is fine. */
    val badName: String? = null,
    /** That item's status text (Walker Info wording), null when fine. */
    val badLabel: String? = null,
    /** Walker Info severity of the bad item: 1 warning, 2 danger. */
    val severity: Int = 0
) {
    val isBad: Boolean get() = badName != null
}

/** Walker Info's house checklist distilled for the island: smoke/CO, doors & locks and water/leaks (no batteries). */
data class HouseChecklist(
    val rows: List<HouseChecklistRow>,
    val savedAt: Long = 0L
) {
    /** Height the tap-to-open checklist body needs: vertical padding plus one row per group. */
    val contentHeightDp: Float
        get() = HOUSE_BODY_VERTICAL_PADDING_DP * 2 + rows.size * HOUSE_ROW_HEIGHT_DP

    val toCheck: Int get() = rows.count { it.isBad }
    val anyDanger: Boolean get() = rows.any { it.severity == 2 }

    fun summaryText(): String = if (toCheck == 0) "Secured" else "$toCheck to check"
}

object HouseChecklistParser {

    private data class Group(val key: String, val label: String, val okDetail: String)

    private val GROUPS = listOf(
        Group("Smoke & CO (X-Sense)", "Smoke & CO", "No alarms detected"),
        Group("Doors & locks", "Doors & locks", "Closed & locked"),
        Group("Water & leaks", "Water & leaks", "Dry")
    )

    private data class Item(val entityId: String, val name: String, val state: String, val unit: String, val group: String)

    /** Parses Walker Info's cached snapshot (the `house_json` payload). Null when there is no house data in it. */
    fun parse(json: String): HouseChecklist? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val house = root.optJSONArray("house") ?: return null
        if (house.length() == 0) return null
        val items = ArrayList<Item>()
        for (i in 0 until house.length()) {
            val item = house.optJSONObject(i) ?: continue
            items += Item(
                entityId = item.optString("entity_id"),
                name = item.optString("name").ifBlank { item.optString("entity_id") },
                state = item.optString("state"),
                unit = item.optString("unit"),
                group = item.optString("group")
            )
        }
        if (items.isEmpty()) return null
        val rows = GROUPS.map { group ->
            val bad = items.firstOrNull { it.group == group.key && isBad(group.key, it) }
            if (bad == null) {
                HouseChecklistRow(label = group.label, okDetail = group.okDetail)
            } else {
                val (label, severity) = labelOf(bad)
                HouseChecklistRow(group.label, group.okDetail, bad.name, label, severity)
            }
        }
        return HouseChecklist(rows, savedAt = root.optLong("savedAt"))
    }

    private fun isBad(group: String, item: Item): Boolean {
        if (item.state.isBlank() || item.state == "unknown" || item.state == "unavailable") return false
        return when (group) {
            "Smoke & CO (X-Sense)" ->
                (item.entityId.contains("alarm_status") && item.state == "on") ||
                    (item.entityId.contains("life_end") && item.state == "on") ||
                    labelOf(item).second in 1..2
            "Water & leaks" -> item.state == "on"
            else -> labelOf(item).second in 1..2
        }
    }

    /** Mirrors Walker Info's houseStatusLabel severities for the three checklist groups (0 ok, 1 warning, 2 danger). */
    private fun labelOf(item: Item): Pair<String, Int> {
        val state = item.state
        if (state.isBlank() || state == "unknown" || state == "unavailable") return "Unavailable" to 3
        return when (item.group) {
            "Smoke & CO (X-Sense)" -> when {
                item.entityId.contains("alarm_status") ->
                    if (state == "on") "Alarm detected!" to 2 else "No alarm" to 0
                item.entityId.contains("connected") ->
                    if (state == "on") "Connected" to 0 else "Disconnected" to 1
                item.entityId.contains("mute") || item.entityId.contains("silenced") ->
                    if (state == "on") "Silenced / muted" to 1 else "Not muted" to 0
                item.entityId.contains("life_end") ->
                    if (state == "on") "End-of-life warning" to 2 else "OK" to 0
                item.entityId.endsWith("battery") -> batteryLabel(state)
                else -> (state + if (item.unit.isBlank()) "" else " ${item.unit}") to 0
            }
            "Doors & locks" -> when {
                item.entityId.startsWith("lock.") -> when (state.lowercase(Locale.ROOT)) {
                    "locked" -> "Locked" to 0
                    "unlocked" -> "Unlocked" to 3
                    "jammed" -> "Jammed!" to 2
                    else -> state.replaceFirstChar { it.uppercase() } to 3
                }
                item.entityId.contains("door_lock_status") ->
                    if (state == "on") "Locked" to 0 else "Unlocked" to 3
                item.entityId.startsWith("binary_sensor.") ->
                    if (state == "on") "Open" to 1 else "Closed" to 0
                else -> {
                    val open = state.contains("open", ignoreCase = true)
                    state.replaceFirstChar { it.uppercase() } to if (open) 1 else 0
                }
            }
            "Water & leaks" ->
                if (state == "on") "Water detected!" to 2 else "Dry" to 0
            else -> state to 3
        }
    }

    private fun batteryLabel(state: String): Pair<String, Int> {
        val level = state.toDoubleOrNull() ?: return state to 3
        val text = if (level % 1.0 == 0.0) level.toInt().toString()
            else String.format(Locale.ROOT, "%.1f", level)
        return when {
            level < 20 -> "Low · $text%" to 2
            level < 35 -> "$text% · getting low" to 1
            else -> "$text%" to 0
        }
    }
}

/** Row height of the checklist body in the widget island (see HouseIslandBody). */
const val HOUSE_ROW_HEIGHT_DP = 34f

/** Vertical padding above/below the checklist rows in the widget island. */
const val HOUSE_BODY_VERTICAL_PADDING_DP = 10f

/*
 * Smarter Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.walker.smarterisland.model

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseChecklistTest {

    private fun item(entityId: String, name: String, state: String, group: String, unit: String = ""): JSONObject =
        JSONObject()
            .put("entity_id", entityId)
            .put("name", name)
            .put("state", state)
            .put("group", group)
            .put("unit", unit)

    private fun snapshot(vararg items: JSONObject, savedAt: Long = 42L): String =
        JSONObject()
            .put("savedAt", savedAt)
            .put("house", JSONArray(items.toList()))
            .toString()

    private val securedItems = arrayOf(
        item("sensor.smoke_alarm_status", "Smoke Alarm", "off", "Smoke & CO (X-Sense)"),
        item("sensor.smoke_connected", "Smoke Alarm", "on", "Smoke & CO (X-Sense)"),
        item("binary_sensor.front_door", "Front Door", "off", "Doors & locks"),
        item("lock.front_door", "Front Door", "locked", "Doors & locks"),
        item("binary_sensor.kitchen_leak", "Kitchen Leak", "off", "Water & leaks")
    )

    @Test
    fun securedWhenEveryGroupIsFine() {
        val parsed = HouseChecklistParser.parse(snapshot(*securedItems))
        assertNotNull(parsed)
        assertEquals(42L, parsed!!.savedAt)
        // 3 rows at 34dp allowance plus 10dp padding top and bottom, so the tap island must be at least this tall.
        assertEquals(122f, parsed.contentHeightDp, 0.001f)
        assertEquals(listOf("Smoke & CO", "Doors & locks", "Water & leaks"), parsed.rows.map { it.label })
        assertEquals(0, parsed.toCheck)
        assertFalse(parsed.anyDanger)
        assertEquals("Secured", parsed.summaryText())
        assertEquals("No alarms detected", parsed.rows[0].okDetail)
        assertEquals("Closed & locked", parsed.rows[1].okDetail)
        assertEquals("Dry", parsed.rows[2].okDetail)
    }

    @Test
    fun openDoorIsOneToCheck() {
        val parsed = HouseChecklistParser.parse(
            snapshot(
                *securedItems,
                item("binary_sensor.back_door", "Back Door", "on", "Doors & locks")
            )
        )!!
        assertEquals(1, parsed.toCheck)
        assertFalse(parsed.anyDanger)
        assertEquals("1 to check", parsed.summaryText())
        val row = parsed.rows[1]
        assertTrue(row.isBad)
        assertEquals("Back Door", row.badName)
        assertEquals("Open", row.badLabel)
        assertEquals(1, row.severity)
    }

    @Test
    fun waterDetectedIsDanger() {
        val parsed = HouseChecklistParser.parse(
            snapshot(
                *securedItems,
                item("binary_sensor.basement_leak", "Basement Leak", "on", "Water & leaks")
            )
        )!!
        assertEquals(1, parsed.toCheck)
        assertTrue(parsed.anyDanger)
        assertEquals("Water detected!", parsed.rows[2].badLabel)
    }

    @Test
    fun smokeAlarmIsDanger() {
        val parsed = HouseChecklistParser.parse(
            snapshot(
                item("sensor.smoke_alarm_status", "Smoke Alarm", "on", "Smoke & CO (X-Sense)"),
                item("binary_sensor.front_door", "Front Door", "off", "Doors & locks"),
                item("binary_sensor.kitchen_leak", "Kitchen Leak", "off", "Water & leaks")
            )
        )!!
        assertTrue(parsed.anyDanger)
        assertEquals("Alarm detected!", parsed.rows[0].badLabel)
    }

    @Test
    fun batteriesGroupIsIgnored() {
        val parsed = HouseChecklistParser.parse(
            snapshot(
                *securedItems,
                item("binary_sensor.smoke_battery_low", "Smoke Alarm", "on", "Batteries"),
                item("sensor.phone_battery", "Phone", "5", "Batteries", "%")
            )
        )!!
        assertEquals(0, parsed.toCheck)
        assertEquals(3, parsed.rows.size)
    }

    @Test
    fun unavailableItemsAreNotBad() {
        val parsed = HouseChecklistParser.parse(
            snapshot(
                item("binary_sensor.front_door", "Front Door", "unavailable", "Doors & locks"),
                item("binary_sensor.kitchen_leak", "Kitchen Leak", "unknown", "Water & leaks")
            )
        )!!
        assertEquals(0, parsed.toCheck)
    }

    @Test
    fun missingHouseDataIsNull() {
        assertNull(HouseChecklistParser.parse("{}"))
        assertNull(HouseChecklistParser.parse(snapshot()))
        assertNull(HouseChecklistParser.parse("not json"))
    }
}

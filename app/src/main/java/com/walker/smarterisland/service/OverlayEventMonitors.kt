/*
 * Smarter Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.walker.smarterisland.service

import android.content.Context
import com.walker.smarterisland.data.INotificationRepository
import com.walker.smarterisland.data.SmartIslandSettings
import com.walker.smarterisland.model.IslandEvent
import com.walker.smarterisland.util.ConnectivityEventMonitor
import com.walker.smarterisland.util.DeviceStateEventMonitor
import com.walker.smarterisland.util.HotspotStateMonitor
import com.walker.smarterisland.util.TransferSpeedMonitor
import com.walker.smarterisland.util.VolumeEventMonitor
import com.walker.smarterisland.util.WiredDeviceEventMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

internal class OverlayEventMonitors(
    private val context: Context,
    private val scope: CoroutineScope,
    private val repository: INotificationRepository,
    private val settings: () -> SmartIslandSettings,
    private val shadeOpen: StateFlow<Boolean>,
    private val isVolumeCardExpanded: () -> Boolean = { false }
) {
    private var connectivity: ConnectivityEventMonitor? = null
    private var wiredDevice: WiredDeviceEventMonitor? = null
    private var deviceState: DeviceStateEventMonitor? = null
    private var hotspot: HotspotStateMonitor? = null
    private var transferSpeed: TransferSpeedMonitor? = null
    private var volume: VolumeEventMonitor? = null

    fun start() {
        connectivity = ConnectivityEventMonitor(
            context = context,
            scope = scope,
            repository = repository,
            settingsProvider = settings,
            shadeOpen = shadeOpen
        ).also { it.start() }

        hotspot = HotspotStateMonitor(
            context = context,
            scope = scope,
            repository = repository,
            settingsProvider = settings
        ).also { it.start() }

        wiredDevice = WiredDeviceEventMonitor(
            context = context,
            scope = scope,
            repository = repository,
            settingsProvider = settings
        ).also { it.start() }

        deviceState = DeviceStateEventMonitor(
            context = context,
            scope = scope,
            repository = repository,
            settingsProvider = settings,
            shadeOpen = shadeOpen
        ).also { it.start() }

        volume = VolumeEventMonitor(
            context = context,
            scope = scope,
            repository = repository,
            settingsProvider = settings,
            shadeOpen = shadeOpen,
            isVolumeCardExpanded = isVolumeCardExpanded
        ).also { it.start() }

        transferSpeed = TransferSpeedMonitor(
            context = context,
            scope = scope,
            repository = repository,
            enabled = {
                val s = settings()
                s.enabled && s.detectTransfersBySpeed &&
                    (s.isEventEnabled(IslandEvent.DOWNLOAD.id) ||
                        s.isEventEnabled(IslandEvent.UPLOAD.id))
            }
        ).also { it.start() }
    }

    fun onVolumeKeyPressed(keyCode: Int) {
        volume?.onVolumeKeyPressed(keyCode)
    }

    fun stop() {
        connectivity?.stop()
        connectivity = null
        wiredDevice?.stop()
        wiredDevice = null
        deviceState?.stop()
        deviceState = null
        hotspot?.stop()
        hotspot = null
        transferSpeed?.stop()
        transferSpeed = null
        volume?.stop()
        volume = null
    }
}

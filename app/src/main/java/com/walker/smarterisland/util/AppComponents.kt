/*
 * Smarter Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.walker.smarterisland.util

/**
 * Class names of the app's manifest components, so this layer can address them without importing the service,
 * receiver or activity classes. `AppComponentsTest` pins each name to its class
 */
object AppComponents {
    const val MAIN_ACTIVITY = "com.walker.smarterisland.MainActivity"
    const val OVERLAY_SERVICE = "com.walker.smarterisland.service.SmartIslandOverlayService"
    const val LISTENER_SERVICE = "com.walker.smarterisland.service.SmartIslandNotificationListenerService"
    const val TIMER_RECEIVER = "com.walker.smarterisland.receiver.TimerActionReceiver"
    const val STOPWATCH_RECEIVER = "com.walker.smarterisland.receiver.StopwatchActionReceiver"
}

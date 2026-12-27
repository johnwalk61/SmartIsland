/*
 * Smarter Island — Walker Info house checklist bridge
 * Licensed under the GNU GPL v3 License (see LICENSE).
 * Reads Walker Info's exported house snapshot
 * (content://com.walker.walkerinfo.data, call "house_json") instead of
 * fetching Home Assistant data itself.
 */

package com.walker.smarterisland.util

import android.content.Context
import android.net.Uri
import com.walker.smarterisland.model.HouseChecklist
import com.walker.smarterisland.model.HouseChecklistParser

/** House checklist from Walker Info's shared provider. Its READ_DATA permission is normal-level, so no prompt. */
object WalkerInfoHouse {
    const val PACKAGE = "com.walker.walkerinfo"
    const val PERMISSION = "com.walker.walkerinfo.permission.READ_DATA"

    private val URI: Uri = Uri.parse("content://com.walker.walkerinfo.data")

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    }.getOrDefault(false)

    /** Blocking provider call; call from a background dispatcher. Null when unavailable or unreadable. */
    fun fetch(context: Context): HouseChecklist? = runCatching {
        if (!isInstalled(context)) return@runCatching null
        val bundle = context.contentResolver.call(URI, "house_json", null, null) ?: return@runCatching null
        val text = bundle.getString("json") ?: return@runCatching null
        HouseChecklistParser.parse(text)
    }.getOrNull()
}

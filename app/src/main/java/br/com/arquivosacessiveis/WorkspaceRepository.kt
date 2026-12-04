package br.com.arquivosacessiveis

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.util.Locale
import kotlin.math.ceil

/**
 * Persistent model for Android Space desktop pages and dock.
 *
 * The desktop is sparse: only pages containing at least one app are exposed.
 * Empty pages are never persisted or shown. The hard limit is five pages.
 */
data class DesktopApp(
    val packageName: String,
    val page: Int,
    val position: Int,
    val manuallyAdded: Boolean = false
)

data class WorkspaceSnapshot(
    val pages: List<List<DesktopApp>>,
    val dock: List<String>,
    val pageCount: Int,
    val pageCapacity: Int
)

class WorkspaceRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val packageManager = context.packageManager

    fun snapshot(): WorkspaceSnapshot {
        val apps = readApps()
        val dock = readDock().filter(::isLaunchable).distinct().take(MAX_DOCK_ITEMS)
        val pages = (0 until MAX_PAGES).map { page ->
            apps.filter { it.page == page }.sortedBy { it.position }
        }.filter { it.isNotEmpty() }
        val count = requiredPageCount(apps.size)
        return WorkspaceSnapshot(pages, dock, count, PAGE_CAPACITY)
    }

    /**
     * First-run setup: select common communication, browser, phone and camera
     * apps when available. Remaining desktop slots are intentionally left open
     * for the user; the app drawer remains the source for manual additions.
     */
    fun initializeIfNeeded(launchablePackages: List<String>) {
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return
        val available = launchablePackages.distinct().filter(::isLaunchable)
        val collator = Collator.getInstance(Locale("pt", "BR"))
        // Prioritize familiar everyday apps, then complete the first two pages
        // alphabetically. Pages 3–5 are created only as the user adds apps.
        val preferredPackages = listOf(
            "com.google.android.dialer", "com.android.dialer", "com.motorola.dialer",
            "com.google.android.apps.messaging", "com.android.messaging", "com.motorola.messaging",
            "com.android.chrome", "com.google.android.GoogleCamera", "com.android.camera2",
            "com.motorola.camera3", "com.google.android.contacts", "com.android.contacts",
            "com.google.android.apps.maps", "com.google.android.gm", "com.whatsapp",
            "com.google.android.youtube", "com.android.settings"
        )
        val alphabetical = available.sortedWith(compareBy(collator) { appLabel(it) })
        val ordered = (preferredPackages.filter { it in available } + alphabetical)
            .distinct().take(PAGE_CAPACITY * INITIAL_PAGES)
        writeApps(ordered.mapIndexed { index, pkg ->
            DesktopApp(pkg, index / PAGE_CAPACITY, index % PAGE_CAPACITY, false)
        })
        val preferredDock = listOf(
            "com.google.android.dialer", "com.android.dialer",
            "com.google.android.apps.messaging", "com.android.messaging",
            "com.android.chrome", "com.google.android.GoogleCamera",
            "com.android.camera2"
        ).filter { it in available }
        val dock = (preferredDock + ordered).distinct().take(DEFAULT_DOCK_ITEMS)
        writeDock(dock)
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    fun addToDesktop(packageName: String): Boolean {
        if (!isLaunchable(packageName)) return false
        val current = readApps().toMutableList()
        if (current.any { it.packageName == packageName }) return true
        if (current.size >= PAGE_CAPACITY * MAX_PAGES) return false
        val nextPage = (0 until MAX_PAGES).firstOrNull { page ->
            current.count { it.page == page } < PAGE_CAPACITY
        } ?: return false
        val nextPosition = current.count { it.page == nextPage }
        current += DesktopApp(packageName, nextPage, nextPosition, true)
        writeApps(current)
        return true
    }

    fun removeFromDesktop(packageName: String) {
        val remaining = readApps().filterNot { it.packageName == packageName }
            .sortedWith(compareBy<DesktopApp> { it.page }.thenBy { it.position })
        writeApps(remaining.mapIndexed { index, app ->
            app.copy(page = index / PAGE_CAPACITY, position = index % PAGE_CAPACITY)
        })
    }

    fun moveToPage(packageName: String, targetPage: Int): Boolean {
        val apps = readApps().toMutableList()
        if (targetPage !in 0 until requiredPageCount(apps.size)) return false
        val moving = apps.firstOrNull { it.packageName == packageName } ?: return false
        val targetItems = apps.filter { it.page == targetPage && it.packageName != packageName }
        if (targetItems.size >= PAGE_CAPACITY) return false
        val remaining = apps.filterNot { it.packageName == packageName }
        writeApps(remaining + moving.copy(page = targetPage, position = targetItems.size))
        return true
    }

    fun moveBefore(packageName: String, targetPackage: String): Boolean {
        if (packageName == targetPackage) return true
        val apps = readApps()
        val moving = apps.firstOrNull { it.packageName == packageName } ?: return false
        val target = apps.firstOrNull { it.packageName == targetPackage } ?: return false
        val targetItems = apps.count { it.page == target.page }
        if (moving.page != target.page && targetItems >= PAGE_CAPACITY) return false

        val groups = apps.groupBy { it.page }.toSortedMap()
            .mapValues { (_, pageApps) -> pageApps.sortedBy { it.position }.toMutableList() }
            .toMutableMap()
        groups[moving.page]?.removeAll { it.packageName == packageName }
        val destination = groups.getOrPut(target.page) { mutableListOf() }
        val targetIndex = destination.indexOfFirst { it.packageName == targetPackage }
        if (targetIndex < 0) return false
        destination.add(targetIndex, moving.copy(page = target.page))
        val reordered = groups.entries.flatMap { (page, pageApps) ->
            pageApps.mapIndexed { position, app -> app.copy(page = page, position = position) }
        }
        writeApps(reordered)
        return true
    }

    fun pinToDock(packageName: String): Boolean {
        if (!isLaunchable(packageName)) return false
        val dock = readDock().filterNot { it == packageName }.toMutableList()
        if (dock.size >= MAX_DOCK_ITEMS) return false
        dock += packageName
        writeDock(dock)
        return true
    }

    fun unpinFromDock(packageName: String) {
        writeDock(readDock().filterNot { it == packageName })
    }

    fun reorderDock(packageNames: List<String>) {
        writeDock(packageNames.filter(::isLaunchable).distinct().take(MAX_DOCK_ITEMS))
    }

    fun requiredPageCount(appCount: Int): Int =
        if (appCount <= 0) 0 else ceil(appCount.toDouble() / PAGE_CAPACITY).toInt().coerceAtMost(MAX_PAGES)

    private fun readApps(): List<DesktopApp> {
        val array = try { JSONArray(prefs.getString(KEY_APPS, "[]")) } catch (_: Exception) { JSONArray() }
        val result = mutableListOf<DesktopApp>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val pkg = item.optString("package").trim()
            if (pkg.isBlank() || !isLaunchable(pkg)) continue
            result += DesktopApp(
                pkg,
                item.optInt("page", 0).coerceIn(0, MAX_PAGES - 1),
                item.optInt("position", i).coerceAtLeast(0),
                item.optBoolean("manual", false)
            )
        }
        return result.distinctBy { it.packageName }
            .sortedWith(compareBy<DesktopApp> { it.page }.thenBy { it.position })
            .take(PAGE_CAPACITY * MAX_PAGES)
    }

    private fun writeApps(apps: List<DesktopApp>) {
        val unique = apps.distinctBy { it.packageName }.take(PAGE_CAPACITY * MAX_PAGES)
        val normalized = unique.groupBy { it.page.coerceIn(0, MAX_PAGES - 1) }
            .toSortedMap()
            .values
            .flatMapIndexed { pageIndex, pageApps ->
                pageApps.sortedBy { it.position }.take(PAGE_CAPACITY)
                    .mapIndexed { position, app -> app.copy(page = pageIndex, position = position) }
            }
        val array = JSONArray()
        normalized.forEach { app ->
            array.put(JSONObject()
                .put("package", app.packageName)
                .put("page", app.page)
                .put("position", app.position)
                .put("manual", app.manuallyAdded))
        }
        prefs.edit().putString(KEY_APPS, array.toString()).apply()
    }

    private fun readDock(): List<String> {
        val array = try { JSONArray(prefs.getString(KEY_DOCK, "[]")) } catch (_: Exception) { JSONArray() }
        return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
    }

    private fun writeDock(packages: List<String>) {
        val array = JSONArray()
        packages.distinct().take(MAX_DOCK_ITEMS).forEach(array::put)
        prefs.edit().putString(KEY_DOCK, array.toString()).apply()
    }

    private fun isLaunchable(packageName: String): Boolean =
        try { packageManager.getLaunchIntentForPackage(packageName) != null } catch (_: Exception) { false }

    private fun appLabel(packageName: String): String =
        try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString() }
        catch (_: Exception) { packageName }

    companion object {
        const val PAGE_CAPACITY = 12
        const val MAX_PAGES = 5
        const val MAX_DOCK_ITEMS = 5
        private const val DEFAULT_DOCK_ITEMS = 4
        private const val INITIAL_PAGES = 2
        private const val PREFS = "android_space_workspace"
        private const val KEY_APPS = "desktop_apps_v1"
        private const val KEY_DOCK = "dock_apps_v1"
        private const val KEY_INITIALIZED = "workspace_initialized_v1"
    }
}

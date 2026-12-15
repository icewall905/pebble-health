package org.tdgs.ph

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.tdgs.ph.widget.RefreshWorker
import java.util.Locale

/**
 * In-app language choice: "" follows the system, otherwise "de" or "en".
 * Android 13+ keeps the choice in the system per-app language setting; older versions keep it in
 * SharedPreferences and apply it by wrapping the base context of the application and activities.
 */
object Lang {
    private const val PREFS = "language"
    private const val KEY = "tag"
    private val supported = setOf("de", "en")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun current(context: Context): String =
        if (Build.VERSION.SDK_INT >= 33) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) "" else locales[0].language.takeIf { it in supported } ?: ""
        } else {
            context.getSharedPreferences(PREFS, 0).getString(KEY, "")?.takeIf { it in supported } ?: ""
        }

    /** Applies the choice. The caller recreates its activity below Android 13; the system does it on 13+. */
    fun set(context: Context, tag: String) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 33) {
            app.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            app.getSharedPreferences(PREFS, 0).edit().putString(KEY, tag).apply()
            val locale = if (tag.isEmpty()) Resources.getSystem().configuration.locales[0] else Locale(tag)
            Locale.setDefault(locale)
            Str.init(localized(app, locale))
        }
        // Redraw the widget in the new language once the new resources are in place.
        scope.launch { kotlinx.coroutines.delay(500); RefreshWorker.updateWidgets(app) }
    }

    /** For attachBaseContext below Android 13. Later versions are handled by the system. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = current(base)
        if (tag.isEmpty()) return base
        val locale = Locale(tag)
        Locale.setDefault(locale)
        return localized(base, locale)
    }

    private fun localized(base: Context, locale: Locale): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

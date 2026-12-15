package org.tdgs.ph

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/** String lookup for code that has no Compose or Context at hand (formatters, widget, notifications). */
object Str {
    private lateinit var app: Context

    fun init(context: Context) {
        app = context.applicationContext
    }

    // JVM unit tests run without a Context; they only need a placeholder instead of a crash.
    fun get(@StringRes id: Int, vararg args: Any): String =
        if (::app.isInitialized) app.getString(id, *args) else "string#$id"

    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        if (::app.isInitialized) app.resources.getQuantityString(id, count, *args) else "plural#$id"
}

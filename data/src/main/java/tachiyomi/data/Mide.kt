package tachiyomi.data

import android.util.Log
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Only for the test build of #25: picks a variant with `adb shell setprop` and logs the queries that run. */
object Mide {

    val indexReadsLibrary: Boolean by lazy { property("indice") == "library" }

    val libraryInterval: Duration by lazy { (property("espera").toLongOrNull() ?: 1000L).milliseconds }

    private val logsEveryQuery: Boolean by lazy { property("sql") == "1" }

    fun log(message: String) {
        try {
            Log.i("MinfusMide", message)
        } catch (_: RuntimeException) {
            // Unit tests have no Android log
        }
    }

    fun counting(driver: SqlDriver): SqlDriver = if (logsEveryQuery) CountingDriver(driver) else driver

    private fun property(name: String): String {
        return try {
            ProcessBuilder("getprop", "debug.minfus.$name").start().inputStream.bufferedReader().readText().trim()
        } catch (_: IOException) {
            ""
        }
    }

    private class CountingDriver(private val driver: SqlDriver) : SqlDriver by driver {
        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<R> {
            log("sql=$identifier")
            return driver.executeQuery(identifier, sql, mapper, parameters, binders)
        }
    }
}

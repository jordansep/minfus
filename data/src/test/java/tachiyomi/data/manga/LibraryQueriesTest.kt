package tachiyomi.data.manga

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.data.DatabaseBindings
import tachiyomi.data.track.TrackRepositoryImpl
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryQueriesTest {

    private val driver = CountingDriver()
    private val database = DatabaseBindings.providesDatabase(driver)
    private val repository = MangaRepositoryImpl(database)

    private fun TestScope.write(vararg tables: String) {
        driver.notifyListeners(*tables)
        runCurrent()
    }

    @Test
    fun `saving chapters or history doesn't read again what the title index uses`() = runTest {
        backgroundScope.launch { repository.getFavoritesAsFlow().collect {} }
        backgroundScope.launch { TrackRepositoryImpl(database).getTracksAsFlow().collect {} }
        runCurrent()

        write("chapter")
        write("history")

        // The first read of the works and that of their tracks
        driver.queries shouldBe 2
    }

    @Test
    fun `changing a work reads the saved works again`() = runTest {
        backgroundScope.launch { repository.getFavoritesAsFlow().collect {} }
        runCurrent()

        write("manga")

        driver.queries shouldBe 2
    }

    @Test
    fun `a change after a quiet spell reads the library at once`() = runTest {
        backgroundScope.launch { repository.getLibraryMangaAsFlow().collect {} }
        advanceTimeBy(1.minutes)

        write("chapter")

        driver.queries shouldBe 2
    }

    @Test
    fun `changes in a row share one last read of the library`() = runTest {
        backgroundScope.launch { repository.getLibraryMangaAsFlow().collect {} }
        advanceTimeBy(1.minutes)

        repeat(4) {
            write("chapter", "manga")
            advanceTimeBy(100.milliseconds)
        }
        advanceTimeBy(1.minutes)

        // The one on opening, the first change and the last one
        driver.queries shouldBe 3
    }
}

/** An empty database that counts the queries it runs. */
private class CountingDriver : SqlDriver {

    var queries = 0
        private set

    private val listenersByTable = mutableMapOf<String, MutableSet<Query.Listener>>()

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> {
        queries++
        return mapper(EmptyCursor)
    }

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
        queryKeys.forEach { listenersByTable.getOrPut(it, ::mutableSetOf).add(listener) }
    }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {
        queryKeys.forEach { listenersByTable[it]?.remove(listener) }
    }

    override fun notifyListeners(vararg queryKeys: String) {
        queryKeys.flatMap { listenersByTable[it].orEmpty() }.distinct().forEach { it.queryResultsChanged() }
    }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> = error("Nothing is written here")

    override fun newTransaction(): QueryResult<Transacter.Transaction> = error("Nothing is written here")

    override fun currentTransaction(): Transacter.Transaction? = null

    override fun close() = Unit
}

private object EmptyCursor : SqlCursor {
    override fun next(): QueryResult<Boolean> = QueryResult.Value(false)
    override fun getString(index: Int): String? = null
    override fun getLong(index: Int): Long? = null
    override fun getBytes(index: Int): ByteArray? = null
    override fun getDouble(index: Int): Double? = null
    override fun getBoolean(index: Int): Boolean? = null
}

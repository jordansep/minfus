package tachiyomi.data

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transform
import tachiyomi.core.common.util.lang.pausedWhileUnsubscribed
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration

fun <T : Any> Query<T>.subscribeToList(
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<List<T>> = asFlow().pausedWhileUnsubscribed().mapToList(context)

/**
 * Like [subscribeToList], but leaves at least [interval] between runs. The first change after a quiet spell runs the
 * query at once; those arriving during the wait share a single run at its end, so the last one is never missed.
 */
fun <T : Any> Query<T>.subscribeToListEvery(
    interval: Duration,
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<List<T>> = asFlow()
    .pausedWhileUnsubscribed()
    // asFlow keeps only the latest change while this waits
    .transform { query ->
        emit(query)
        delay(interval)
    }
    .mapToList(context)

fun <T : Any> Query<T>.subscribeToOne(
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<T> = asFlow().pausedWhileUnsubscribed().mapToOne(context)

fun <T : Any> Query<T>.subscribeToOneOrNull(
    context: CoroutineContext = EmptyCoroutineContext,
): Flow<T?> = asFlow().pausedWhileUnsubscribed().mapToOneOrNull(context)

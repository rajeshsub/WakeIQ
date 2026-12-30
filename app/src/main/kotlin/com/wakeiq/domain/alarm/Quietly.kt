package com.wakeiq.domain.alarm

import kotlinx.coroutines.CancellationException
import timber.log.Timber

/** Runs one step of many. When it fails, the others must still happen, or nobody is woken. */
internal inline fun <T> quietly(what: String, block: () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    Timber.e(e, "Could not $what")
    null
}

package com.xalitoria.util.kotlin

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Emits once every [interval] milliseconds; [interval] is read again each cycle, so a reloaded setting takes effect at once. */
fun ticks(interval: () -> Long): Flow<Unit> = flow {
    while (true) {
        delay(interval().coerceAtLeast(1L))
        emit(Unit)
    }
}

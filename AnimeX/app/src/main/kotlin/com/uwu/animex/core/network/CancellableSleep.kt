package com.uwu.animex.core.network

import okhttp3.Call

/**
 * Tidur dalam potongan pendek agar thread dispatcher OkHttp cepat dilepas begitu
 * call dibatalkan (user pindah layar) atau callTimeout habis. Thread.sleep biasa
 * tidak bangun saat call.cancel(), jadi thread bisa tertahan sampai 60 detik.
 * Pemanggil tetap harus memeriksa isCanceled() setelah fungsi ini kembali.
 */
@Throws(InterruptedException::class)
internal fun Call.sleepCancellable(totalMs: Long) {
    if (totalMs <= 0L) return
    val deadline = System.nanoTime() + totalMs * 1_000_000L
    while (!isCanceled()) {
        val leftMs = (deadline - System.nanoTime()) / 1_000_000L
        if (leftMs <= 0L) return
        Thread.sleep(minOf(leftMs, SLICE_MS))
    }
}

private const val SLICE_MS = 200L

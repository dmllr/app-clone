package com.eillance.appclone.probe

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** What components report back to the checks that started them. */
object Signals {
    private val queues = ConcurrentHashMap<String, LinkedBlockingQueue<String>>()

    private fun queue(name: String) = queues.getOrPut(name) { LinkedBlockingQueue() }

    fun send(name: String, value: String) {
        queue(name).add(value)
    }

    fun await(name: String, seconds: Long = 8): String =
        queue(name).poll(seconds, TimeUnit.SECONDS) ?: error("no signal from $name")
}

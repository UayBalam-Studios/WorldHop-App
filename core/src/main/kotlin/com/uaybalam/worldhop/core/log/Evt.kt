package com.uaybalam.worldhop.core.log

data class Evt(val name: String, val args: List<Pair<String, Any?>>) {
    operator fun get(key: String): Any? = args.firstOrNull { it.first == key }?.second

    fun format(): String = EvtFormat.format(name, *args.toTypedArray())
}

fun evt(name: String, vararg args: Pair<String, Any?>) = Evt(name, args.toList())

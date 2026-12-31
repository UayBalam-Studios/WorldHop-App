package com.uaybalam.worldhop.core.keys

data class KeySlot(
    val kind: ApiKind,
    val set: Boolean = false,
    val shown: String? = null,
    val generation: Int = 0,
    val check: KeyCheckResult? = null,
    val checkedAtMs: Long? = null,
    val searchesLeft: Int? = null,
    val unreadable: Boolean = false,
) {
    val needsCheck: Boolean get() = set && (check == null || check.retries)

    fun saved(shown: String, outcome: KeyCheckOutcome?, nowMs: Long): KeySlot =
        KeySlot(
            kind = kind,
            set = true,
            shown = shown,
            generation = generation + 1,
            check = outcome?.result,
            checkedAtMs = outcome?.let { nowMs },
            searchesLeft = outcome?.searchesLeft,
        )

    fun removed(): KeySlot = KeySlot(kind = kind, generation = generation + 1)

    fun lost(): KeySlot = KeySlot(kind = kind, generation = generation + 1, unreadable = true)

    fun checked(askedGeneration: Int, outcome: KeyCheckOutcome, nowMs: Long): KeySlot =
        if (askedGeneration != generation || !set) this else copy(check = outcome.result, checkedAtMs = nowMs, searchesLeft = outcome.searchesLeft)

    override fun toString(): String =
        "KeySlot(kind=${kind.code}, set=$set, generation=$generation, check=${check?.code}, searchesLeft=$searchesLeft, unreadable=$unreadable)"
}

package yenru0.yrkaier.nue.namu.ai

class TokenMeter {
    private var doneInput = 0L
    private var doneOutput = 0L
    private var input = 0L
    private var ascii = 0L
    private var other = 0L
    private var shownAt = 0L

    fun start(request: String): SummaryEvent.Tokens {
        input = estimate(request)
        return now()
    }

    fun input(actual: Long): SummaryEvent.Tokens {
        if (actual > 0) input = actual
        return now()
    }

    fun receive(part: String): SummaryEvent.Tokens? {
        val plain = part.count { it.code < 128 }
        ascii += plain
        other += part.length - plain
        val time = System.nanoTime() / 1_000_000
        if (time - shownAt < 100) return null
        shownAt = time
        return now()
    }

    fun finish(actualInput: Long, actualOutput: Long): SummaryEvent.Tokens {
        doneInput += if (actualInput > 0) actualInput else input
        doneOutput += if (actualOutput > 0) actualOutput else count(ascii, other)
        input = 0
        ascii = 0
        other = 0
        return now()
    }

    private fun now() = SummaryEvent.Tokens(doneInput + input, doneOutput + count(ascii, other))

    companion object {
        fun estimate(text: String): Long = text.count { it.code < 128 }.let { count(it.toLong(), (text.length - it).toLong()) }

        private fun count(ascii: Long, other: Long) = (ascii + 3) / 4 + other * 4 / 5
    }
}

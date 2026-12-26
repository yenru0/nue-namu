package yenru0.yrkaier.nue.namu.summary

import android.content.Context

class BackgroundWork(private val context: Context) {
    private var running = 0

    suspend fun <T> run(work: suspend () -> T): T {
        if (running++ == 0) SummaryService.start(context)
        try {
            return work()
        } finally {
            if (--running == 0) SummaryService.stop(context)
        }
    }
}

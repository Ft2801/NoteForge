package com.noteforge.app.util

import java.text.SimpleDateFormat
import java.util.*

object MassiveNoteGenerator {

    /**
     * Generates a realistic structured massive note (~120KB to 1MB+) with 3,000 lines
     * containing system metrics, architecture specs, and log entries.
     */
    fun generateMassiveNoteContent(lineCount: Int = 3000): String {
        val sb = StringBuilder(lineCount * 120)
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        val random = Random(42)

        sb.append("# NOTELOG BENCHMARK DATASET - MASSIVE NOTE DEMO\n")
        sb.append("# Generato per testare la persistenza ad alte prestazioni, streaming I/O e esportazione\n")
        sb.append("# Target righe: $lineCount | Timestamp: ${dateFormat.format(Date())}\n")
        sb.append("--------------------------------------------------------------------------------\n\n")

        val modules = listOf("AUTH_SERVICE", "PAYMENT_GATEWAY", "SYNC_WORKER", "CACHE_STORE", "DATABASE_ROUTER", "STORAGE_BLOB")
        val levels = listOf("INFO", "DEBUG", "WARN", "PERF", "TRACE")
        val actions = listOf(
            "Transaction committed successfully",
            "Streaming chunk processed in 1.42ms",
            "Buffer cache hit ratio at 98.4%",
            "Replication lag: 12ms across 3 replicas",
            "Handshake completed with peer node TLSv1.3",
            "Garbage collection pause: 2.1ms (G1 parallel)",
            "Worker thread pool active: 16/32 idle: 16",
            "Disk write throughput sustained at 450 MB/s",
            "Index reorganization complete for table 'metrics_timeseries'"
        )

        for (i in 1..lineCount) {
            val timestamp = dateFormat.format(Date(System.currentTimeMillis() - (lineCount - i) * 1000L))
            val level = levels[i % levels.size]
            val module = modules[(i * 3) % modules.size]
            val action = actions[random.nextInt(actions.size)]
            val latency = (random.nextDouble() * 25.0).let { String.format(Locale.US, "%.2f", it) }
            val traceId = UUID.nameUUIDFromBytes("trace_$i".toByteArray()).toString().take(12)

            sb.append("[$timestamp] [$level] [$module] [trace=$traceId] $action (latency=${latency}ms, seq=$i)\n")

            // Every 50 lines add a JSON payload block
            if (i % 50 == 0) {
                sb.append("    Payload { \"event\": \"checkpoint\", \"line\": $i, \"memory_used_mb\": ${128 + (i % 256)}, \"status\": \"OPTIMAL\" }\n")
            }
        }

        sb.append("\n--------------------------------------------------------------------------------\n")
        sb.append("# END OF LOG STREAM - VERIFICA COMPLETATA CON SUCCESSO\n")

        return sb.toString()
    }
}

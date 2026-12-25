package com.example.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.SavingEntryEntity
import java.io.File

object CsvExporter {

    fun buildCsvContent(entries: List<SavingEntryEntity>): String {
        val sorted = entries.sortedBy { it.savedAtMillis }
        val sb = StringBuilder()
        sb.appendLine("Amount (INR),Saved Date & Time,Note,Cumulative Total (INR)")
        var runningTotal = 0
        for (entry in sorted) {
            runningTotal += entry.amount
            val escapedNote = escapeCsv(entry.note)
            val formattedDate = CurrencyFormatter.formatCsvTimestamp(entry.savedAtMillis)
            sb.appendLine("${entry.amount},\"$formattedDate\",$escapedNote,$runningTotal")
        }
        return sb.toString()
    }

    fun writeCsvToUri(context: Context, uri: Uri, entries: List<SavingEntryEntity>): Result<Int> {
        return runCatching {
            val content = buildCsvContent(entries)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination file")
            entries.size
        }
    }

    fun createShareableCsvUri(context: Context, entries: List<SavingEntryEntity>): Result<Uri> {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "365_money_challenge_${CurrencyFormatter.formatExportDateTag()}.csv"
            val file = File(exportDir, fileName)
            file.writeText(buildCsvContent(entries), Charsets.UTF_8)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }

    fun defaultFileName(): String {
        return "365_money_challenge_${CurrencyFormatter.formatExportDateTag()}.csv"
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}

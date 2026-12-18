package com.chandra.practice.deviceinfo.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.chandra.practice.deviceinfo.data.model.DeviceInfoItem
import com.chandra.practice.deviceinfo.data.model.DiagnosticResult
import com.chandra.practice.deviceinfo.data.model.DiagnosticTest
import com.chandra.practice.deviceinfo.data.model.InfoCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Builds shareable reports from already-loaded category data: a PNG "spec card" and a JSON dump.
 * Network details and copyable identifiers (Android ID, addresses) are always left out, so a
 * report is safe to post publicly.
 */
object ReportSharer {

    private val SPEC_ROWS = listOf(
        InfoCategory.OVERVIEW to listOf("Manufacturer", "Model", "OS Version", "Security Patch"),
        InfoCategory.CPU_HARDWARE to listOf("Chipset", "Processor Cores", "Architecture"),
        InfoCategory.MEMORY_STORAGE to listOf("Total RAM", "Total Storage"),
        InfoCategory.DISPLAY to listOf("Resolution", "Refresh Rate"),
    )

    private fun publicItems(items: List<DeviceInfoItem>) = items.filter { !it.copyable }

    fun buildJson(appName: String, report: Map<InfoCategory, List<DeviceInfoItem>>): String {
        val root = JSONObject().put("generatedBy", appName).put("generatedAt", System.currentTimeMillis())
        report.filterKeys { it != InfoCategory.NETWORK }.forEach { (category, items) ->
            val arr = JSONArray()
            publicItems(items).forEach { arr.put(JSONObject().put("label", it.label).put("value", it.value)) }
            root.put(category.title, arr)
        }
        return root.toString(2)
    }

    suspend fun shareJson(context: Context, appName: String, report: Map<InfoCategory, List<DeviceInfoItem>>) {
        val file = withContext(Dispatchers.IO) {
            File(context.cacheDir, "reports").apply { mkdirs() }.resolve("DeviceInfo_report.json")
                .also { it.writeText(buildJson(appName, report)) }
        }
        share(context, file, "application/json", "$appName report (JSON)")
    }

    suspend fun shareImage(context: Context, appName: String, report: Map<InfoCategory, List<DeviceInfoItem>>) {
        val file = withContext(Dispatchers.Default) {
            val bmp = renderCard(appName, report)
            File(context.cacheDir, "reports").apply { mkdirs() }.resolve("DeviceInfo_card.png")
                .also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        share(context, file, "image/png", "$appName specs")
    }

    suspend fun shareCheckupImage(context: Context, appName: String, headline: String, tests: List<DiagnosticTest>) {
        val file = withContext(Dispatchers.Default) {
            val bmp = renderCheckup(appName, headline, tests)
            File(context.cacheDir, "reports").apply { mkdirs() }.resolve("DeviceInfo_checkup.png")
                .also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        share(context, file, "image/png", "$appName phone checkup")
    }

    private fun renderCheckup(appName: String, headline: String, tests: List<DiagnosticTest>): Bitmap {
        val w = 1080; val rowH = 84; val headerH = 330; val footerH = 140
        val h = headerH + tests.size * rowH + footerH
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF6750A4.toInt(), 0xFF381E72.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
        p.color = Color.WHITE; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 70f
        c.drawText("Phone checkup", 64f, 130f, p)
        val failed = tests.count { it.result == DiagnosticResult.FAIL }
        p.textSize = 44f; p.color = if (failed > 0) 0xFFFFB4AB.toInt() else 0xFFB7F5C4.toInt()
        c.drawText(headline, 64f, 200f, p)
        val passed = tests.count { it.result == DiagnosticResult.PASS }
        p.typeface = Typeface.DEFAULT; p.textSize = 32f; p.color = 0xFFEADDFF.toInt()
        c.drawText("$passed passed · $failed failed · ${tests.size - passed - failed} not tested", 64f, 255f, p)
        var y = headerH.toFloat()
        p.color = 0x26FFFFFF
        c.drawRoundRect(RectF(40f, y - 20f, w - 40f, y + tests.size * rowH), 36f, 36f, p)
        tests.forEach { t ->
            p.typeface = Typeface.DEFAULT; p.textSize = 36f; p.color = Color.WHITE; p.textAlign = Paint.Align.LEFT
            c.drawText(t.id.title, 72f, y + 50f, p)
            val (label, col) = when (t.result) {
                DiagnosticResult.PASS -> "PASS" to 0xFFB7F5C4.toInt()
                DiagnosticResult.FAIL -> "FAIL" to 0xFFFFB4AB.toInt()
                DiagnosticResult.NOT_TESTED -> "NOT TESTED" to 0xFFCAC4D0.toInt()
            }
            p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 32f; p.color = col; p.textAlign = Paint.Align.RIGHT
            c.drawText(label, w - 72f, y + 50f, p); p.textAlign = Paint.Align.LEFT
            y += rowH
        }
        p.typeface = Typeface.DEFAULT; p.textSize = 30f; p.color = 0xFFEADDFF.toInt(); p.textAlign = Paint.Align.CENTER
        c.drawText("Made with $appName", w / 2f, h - 60f, p)
        return bmp
    }

    private fun share(context: Context, file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun renderCard(appName: String, report: Map<InfoCategory, List<DeviceInfoItem>>): Bitmap {
        val rows = SPEC_ROWS.flatMap { (cat, labels) ->
            val items = publicItems(report[cat].orEmpty())
            labels.mapNotNull { l -> items.firstOrNull { it.label.equals(l, true) }?.let { l to it.value } }
        }
        val w = 1080; val rowH = 96; val headerH = 300; val footerH = 140
        val h = headerH + rows.size * rowH + footerH
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF6750A4.toInt(), 0xFF381E72.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
        p.color = Color.WHITE; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 76f
        c.drawText("My phone specs", 64f, 140f, p)
        p.typeface = Typeface.DEFAULT; p.textSize = 34f; p.color = 0xFFEADDFF.toInt()
        c.drawText("Checked with $appName", 64f, 200f, p)
        var y = headerH.toFloat()
        p.color = 0x26FFFFFF
        c.drawRoundRect(RectF(40f, y - 20f, w - 40f, y + rows.size * rowH), 36f, 36f, p)
        rows.forEach { (label, value) ->
            p.typeface = Typeface.DEFAULT; p.textSize = 32f; p.color = 0xFFEADDFF.toInt()
            c.drawText(label, 72f, y + 52f, p)
            p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 36f; p.color = Color.WHITE; p.textAlign = Paint.Align.RIGHT
            var text = value
            while (p.measureText(text) > w - 480 && text.length > 4) text = text.dropLast(2)
            if (text != value) text += "…"
            c.drawText(text, w - 72f, y + 52f, p); p.textAlign = Paint.Align.LEFT
            y += rowH
        }
        p.typeface = Typeface.DEFAULT; p.textSize = 30f; p.color = 0xFFEADDFF.toInt(); p.textAlign = Paint.Align.CENTER
        c.drawText("Made with $appName", w / 2f, h - 60f, p)
        return bmp
    }
}

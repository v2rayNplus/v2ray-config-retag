package com.v2raynplus.retag

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder

class MainActivity : AppCompatActivity() {

    private data class ParsedNode(
        val rawLine: String,
        val isVmess: Boolean,
        val vmessJson: JSONObject?,
        val baseUri: String?,
        val label: String,
        val isBanner: Boolean,
        val countryCode: String,
        val flagEmoji: String
    )

    private val countryNames = mapOf(
        "DE" to "Germany", "US" to "United States", "NL" to "Netherlands",
        "GB" to "United Kingdom", "FR" to "France", "FI" to "Finland",
        "SE" to "Sweden", "TR" to "Turkey", "AE" to "UAE", "SG" to "Singapore",
        "JP" to "Japan", "CA" to "Canada", "IR" to "Iran", "CH" to "Switzerland",
        "AT" to "Austria", "IT" to "Italy", "ES" to "Spain", "PL" to "Poland",
        "NO" to "Norway", "RU" to "Russia", "IN" to "India", "KR" to "South Korea",
        "HK" to "Hong Kong", "TW" to "Taiwan", "AU" to "Australia", "BR" to "Brazil"
    )

    private val bannerKeywords = listOf(
        "daily update", "آپدیت کنید", "لیست را آپدیت", "dec30", "dey", "free"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("retag_prefs", Context.MODE_PRIVATE)
        val etNewTag = findViewById<EditText>(R.id.etNewTag)
        val etConfigs = findViewById<EditText>(R.id.etConfigs)
        val btnPaste = findViewById<Button>(R.id.btnPaste)
        val btnCopy = findViewById<Button>(R.id.btnCopy)
        val btnApply = findViewById<Button>(R.id.btnApply)
        val btnSettings = findViewById<ImageButton>(R.id.btnSettings)

        btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        btnPaste.setOnClickListener {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cb.primaryClip
            if (clip != null && clip.itemCount > 0) {
                etConfigs.setText(clip.getItemAt(0).coerceToText(this).toString())
            }
        }

        btnCopy.setOnClickListener {
            copyToClipboard(etConfigs.text.toString())
        }

        btnApply.setOnClickListener {
            val raw = etConfigs.text.toString()
            if (raw.isBlank()) {
                Toast.makeText(this, "اول کانفیگ‌ها رو بذار!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val tag = etNewTag.text.toString().trim().ifEmpty { "[v2rayNplus]" }
            val includeBanner = prefs.getBoolean("include_banner", true)
            val handleVmess = prefs.getBoolean("handle_vmess", true)
            val autoCopy = prefs.getBoolean("auto_copy", false)

            val output = processConfigs(raw, tag, includeBanner, handleVmess)
            etConfigs.setText(output)

            if (autoCopy) {
                copyToClipboard(output)
            } else {
                val count = output.lines().count { it.isNotBlank() }
                Toast.makeText(this, "$count خط آماده شد ✅", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun processConfigs(
        raw: String,
        tag: String,
        includeBanner: Boolean,
        handleVmess: Boolean
    ): String {
        val bannerText = "$tag | Daily Update | هر روز لیست را آپدیت کنید | Free"
        val seen = HashSet<String>()
        val banners = ArrayList<ParsedNode>()
        val withCountry = ArrayList<ParsedNode>()
        val withoutCountry = ArrayList<ParsedNode>()
        val rawKept = ArrayList<String>()
        var firstNode: ParsedNode? = null

        for (line in raw.lines()) {
            val s = line.trim()
            if (s.isEmpty() || !seen.add(s)) continue

            try {
                if (handleVmess && s.startsWith("vmess://", ignoreCase = true)) {
                    val json = decodeVmess(s.substring(8))
                    val ps = json.optString("ps", "").trim()
                    val flag = extractFlag(ps)
                    val code = flagToCode(flag)
                    val node = ParsedNode(
                        rawLine = s,
                        isVmess = true,
                        vmessJson = json,
                        baseUri = null,
                        label = ps,
                        isBanner = isBanner(ps),
                        countryCode = code,
                        flagEmoji = flag
                    )
                    if (firstNode == null) firstNode = node
                    when {
                        node.isBanner -> banners.add(node)
                        code.isNotEmpty() -> withCountry.add(node)
                        else -> withoutCountry.add(node)
                    }
                } else {
                    val hashIdx = s.indexOf('#')
                    val base = if (hashIdx >= 0) s.substring(0, hashIdx) else s
                    val fragRaw = if (hashIdx >= 0) s.substring(hashIdx + 1) else ""
                    val frag = safeUrlDecode(fragRaw).trim()
                    val flag = extractFlag(frag)
                    val code = flagToCode(flag)
                    val node = ParsedNode(
                        rawLine = s,
                        isVmess = false,
                        vmessJson = null,
                        baseUri = base,
                        label = frag,
                        isBanner = isBanner(frag),
                        countryCode = code,
                        flagEmoji = flag
                    )
                    if (firstNode == null) firstNode = node
                    when {
                        node.isBanner -> banners.add(node)
                        code.isNotEmpty() -> withCountry.add(node)
                        else -> withoutCountry.add(node)
                    }
                }
            } catch (_: Exception) {
                rawKept.add(s)
            }
        }

        withCountry.sortBy { it.countryCode }

        val out = ArrayList<String>()
        val bannerSrc = banners.firstOrNull() ?: firstNode
        if (includeBanner && bannerSrc != null) {
            out.add(applyLabel(bannerSrc, bannerText, handleVmess))
        }

        val counts = HashMap<String, Int>()
        for (node in withCountry) {
            val nextIdx = (counts[node.countryCode] ?: 0) + 1
            counts[node.countryCode] = nextIdx
            val country = countryNames[node.countryCode] ?: node.countryCode
            val label = "$tag ${node.flagEmoji} $country #$nextIdx"
            out.add(applyLabel(node, label, handleVmess))
        }

        withoutCountry.forEachIndexed { idx, node ->
            val label = "$tag Global #${idx + 1}"
            out.add(applyLabel(node, label, handleVmess))
        }

        out.addAll(rawKept)
        return out.joinToString("\n")
    }

    private fun applyLabel(node: ParsedNode, label: String, handleVmess: Boolean): String {
        if (handleVmess && node.isVmess && node.vmessJson != null) {
            val copyJson = JSONObject(node.vmessJson.toString())
            copyJson.put("ps", label)
            return encodeVmess(copyJson)
        }
        val base = node.baseUri ?: node.rawLine.substringBefore('#')
        val encoded = URLEncoder.encode(label, "UTF-8")
            .replace("+", "%20")
            .replace("%5B", "[")
            .replace("%5D", "]")
        return "$base#$encoded"
    }

    private fun decodeVmess(raw: String): JSONObject {
        val norm = raw.trim().replace('-', '+').replace('_', '/')
        val padLen = (4 - norm.length % 4) % 4
        val padded = norm + "=".repeat(padLen)
        val decoded = String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
        return JSONObject(decoded)
    }

    private fun encodeVmess(json: JSONObject): String {
        val b64 = Base64.encodeToString(
            json.toString().toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        return "vmess://$b64"
    }

    private fun safeUrlDecode(input: String): String =
        try {
            URLDecoder.decode(input, "UTF-8")
        } catch (_: Exception) {
            input
        }

    private fun isBanner(text: String): Boolean {
        val t = safeUrlDecode(text).lowercase()
        return bannerKeywords.any { t.contains(it) }
    }

    private fun extractFlag(text: String): String {
        val decoded = safeUrlDecode(text)
        val regex = Regex("[\\U0001F1E6-\\U0001F1FF]{2}")
        return regex.findAll(decoded).lastOrNull()?.value ?: ""
    }

    private fun flagToCode(flag: String): String {
        if (flag.length < 4) return ""
        val cp1 = flag.codePointAt(0)
        val cp2 = flag.codePointAt(2)
        if (cp1 !in 0x1F1E6..0x1F1FF || cp2 !in 0x1F1E6..0x1F1FF) return ""
        val c1 = (cp1 - 0x1F1E6 + 'A'.code).toChar()
        val c2 = (cp2 - 0x1F1E6 + 'A'.code).toChar()
        return "$c1$c2"
    }

    private fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("retag_configs", text))
        Toast.makeText(this, "کپی شد 📋", Toast.LENGTH_SHORT).show()
    }
}

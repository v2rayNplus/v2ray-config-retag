package com.v2raynplus.retag

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Switch
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val prefs = getSharedPreferences("retag_prefs", Context.MODE_PRIVATE)
        val swAutoCopy = findViewById<Switch>(R.id.swAutoCopy)
        val swBanner = findViewById<Switch>(R.id.swBanner)
        val swHandleVmess = findViewById<Switch>(R.id.swHandleVmess)

        swAutoCopy.isChecked = prefs.getBoolean("auto_copy", false)
        swBanner.isChecked = prefs.getBoolean("include_banner", true)
        swHandleVmess.isChecked = prefs.getBoolean("handle_vmess", true)

        swAutoCopy.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("auto_copy", isChecked).apply()
        }
        swBanner.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("include_banner", isChecked).apply()
        }
        swHandleVmess.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("handle_vmess", isChecked).apply()
        }

        findViewById<Button>(R.id.btnChannel).setOnClickListener {
            openUrl("https://t.me/v2raynplus")
        }
        findViewById<Button>(R.id.btnGroup).setOnClickListener {
            openUrl("https://t.me/V2RAYNPLUS_GP")
        }
        findViewById<Button>(R.id.btnWebsite).setOnClickListener {
            openUrl("https://v2raynplus.github.io/")
        }
        findViewById<Button>(R.id.btnBack).setOnClickListener {
            finish()
        }
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

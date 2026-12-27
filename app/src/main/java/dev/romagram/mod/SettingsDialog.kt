package dev.romagram.mod

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.graphics.Color
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File

object SettingsDialog {
    fun show(activity: Activity, onRescan: () -> Unit, onRestart: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return
        val pad = dp(activity, 16)
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(activity, 8), pad, dp(activity, 8))
        }
        val initialEnabled = RomagramPrefs.toggles.associate {
            it.key to RomagramPrefs.isEnabled(it.key, it.defaultValue)
        }
        val initialQuality = RomagramPrefs.getFeedQuality()
        fun hasChanges(): Boolean =
            RomagramPrefs.getFeedQuality() != initialQuality ||
                RomagramPrefs.toggles.any {
                    RomagramPrefs.isEnabled(it.key, it.defaultValue) != initialEnabled[it.key]
                }

        for (spec in RomagramPrefs.toggles) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(activity, 8), 0, dp(activity, 8))
            }
            val labels = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            labels.addView(TextView(activity).apply {
                text = spec.title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(typeface, Typeface.BOLD)
            })
            labels.addView(TextView(activity).apply {
                text = spec.summary
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                alpha = 0.72f
            })
            val sw = Switch(activity).apply {
                isChecked = RomagramPrefs.isEnabled(spec.key, spec.defaultValue)
                setOnCheckedChangeListener { _, checked ->
                    if (RomagramPrefs.isEnabled(spec.key, spec.defaultValue) != checked) {
                        RomagramPrefs.setEnabled(spec.key, checked)
                        if (checked) {
                            RomagramHook.syncFeatureHooks(activity.classLoader)
                        }
                    }
                }
            }
            row.addView(labels)
            row.addView(sw)
            row.setOnClickListener { sw.toggle() }
            container.addView(row)
        }

        // Feed post quality selector
        val qualityRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(activity, 10), 0, dp(activity, 10))
        }
        val qualityLabels = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        qualityLabels.addView(TextView(activity).apply {
            text = "Feed post quality"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
        })
        val currentQuality = RomagramPrefs.feedQuality()
        val qualitySummary = TextView(activity).apply {
            text = currentQuality.summary
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            alpha = 0.72f
        }
        qualityLabels.addView(qualitySummary)
        val qualityValue = TextView(activity).apply {
            text = currentQuality.title
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.END
            setPadding(dp(activity, 10), 0, 0, 0)
        }
        qualityRow.addView(qualityLabels)
        qualityRow.addView(qualityValue)
        qualityRow.setOnClickListener {
            val current = RomagramPrefs.feedQuality()
            val options = FeedQuality.entries
            val titles = options.map { "${it.title} — ${it.summary}" }.toTypedArray()
            AlertDialog.Builder(activity)
                .setTitle("Feed post quality")
                .setSingleChoiceItems(titles, current.ordinal) { dialog, which ->
                    val selected = options[which]
                    RomagramPrefs.setFeedQuality(selected.key)
                    qualitySummary.text = selected.summary
                    qualityValue.text = selected.title
                    dialog.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        container.addView(qualityRow)

        container.addView(TextView(activity).apply {
            text = "Changes take effect after Instagram restarts"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            alpha = 0.62f
            setPadding(0, dp(activity, 4), 0, dp(activity, 6))
        })

        val scroll = ScrollView(activity).apply { addView(container) }
        val logo = ImageView(activity).apply {
            setImageBitmap(BrandAssets.logoWide())
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(activity, 4), dp(activity, 10), dp(activity, 4), dp(activity, 2))
        }
        val night = (activity.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val title = TextView(activity).apply {
            text = settingsHeader(activity)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (night) Color.rgb(245, 245, 245) else Color.rgb(38, 38, 38))
            setPadding(dp(activity, 4), 0, dp(activity, 4), dp(activity, 4))
        }
        val titleColumn = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(logo, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            addView(title, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            addView(TextView(activity).apply {
                text = "v" + BuildConfig.VERSION_NAME
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (night) Color.rgb(196, 196, 196) else Color.rgb(110, 110, 110))
                setPadding(dp(activity, 4), 0, dp(activity, 4), dp(activity, 4))
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        val titleBox = FrameLayout(activity).apply {
            addView(titleColumn, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ))
        }
        val dialog = AlertDialog.Builder(activity)
            .setCustomTitle(titleBox)
            .setView(scroll)
            .setNeutralButton("Diagnostics") { _, _ -> showDiagnostics(activity, onRescan) }
            .setNegativeButton("MobileConfig") { _, _ -> showMobileConfig(activity) }
            .setPositiveButton("Close", null)
            .create()
        dialog.setOnDismissListener {
            if (hasChanges()) {
                RomagramHook.syncFeatureHooks(activity.classLoader)
                onRestart()
            }
        }
        dialog.show()
    }

    private fun showDiagnostics(activity: Activity, onRescan: () -> Unit) {
        if (DexTargets.lastReport.isEmpty()) {
            DexTargets.loadCachedIfAvailable(activity)
        }
        val sb = StringBuilder()
        sb.append("Romagram ").append(BuildConfig.VERSION_NAME)
            .append(" (").append(BuildConfig.VERSION_CODE).append(")\n")
        sb.append("Package: ").append(activity.packageName).append('\n')
        sb.append("Feed quality: ").append(RomagramPrefs.feedQuality().title).append('\n')
        sb.append(RomagramHook.runtimeStats()).append('\n')
        val report = DexTargets.lastReport
        if (report.isEmpty()) {
            sb.append("DexKit scan is on-demand (saves startup CPU and battery).\n")
            sb.append("Tap Rescan to run diagnostics.\n")
        } else {
            for (entry in report) {
                sb.append('\n').append("[").append(entry.name).append("] ")
                    .append(entry.descriptors.size).append(" cached\n")
                entry.descriptors.take(3).forEach { sb.append(" • ").append(it).append('\n') }
            }
        }
        AlertDialog.Builder(activity)
            .setTitle("DexKit Diagnostics")
            .setMessage(sb.toString())
            .setNeutralButton("Rescan") { _, _ ->
                RomagramPrefs.clearDexCache()
                onRescan()
                Toast.makeText(activity, "DexKit rescan started", Toast.LENGTH_SHORT).show()
            }
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showMobileConfig(activity: Activity) {
        val file = File(activity.filesDir, "mobileconfig/mc_overrides.json")
        val content = if (file.exists() && file.length() > 0) {
            file.readText().take(4000)
        } else {
            "No mc_overrides.json found yet at:\n${file.absolutePath}"
        }
        val b = AlertDialog.Builder(activity)
            .setTitle("MobileConfig Overrides")
            .setMessage(content)
            .setPositiveButton("OK", null)
        if (file.exists()) {
            b.setNegativeButton("Reset") { _, _ ->
                file.delete()
                Toast.makeText(activity, "mc_overrides.json deleted", Toast.LENGTH_SHORT).show()
            }
        }
        b.show()
    }

    private fun settingsHeader(activity: Activity): String {
        val locales = activity.resources.configuration.locales
        val lang = if (!locales.isEmpty) locales.get(0).language
        else java.util.Locale.getDefault().language
        return when (lang.lowercase(java.util.Locale.US)) {
            "ru" -> "Настройки Romagram"
            "uk" -> "Налаштування Romagram"
            "kk" -> "Romagram параметрлері"
            "de" -> "Romagram-Einstellungen"
            "fr" -> "Paramètres Romagram"
            "es" -> "Ajustes de Romagram"
            "tr" -> "Romagram ayarları"
            "pt" -> "Configurações do Romagram"
            else -> "Romagram settings"
        }
    }

    private fun dp(activity: Activity, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            activity.resources.displayMetrics
        ).toInt()
}

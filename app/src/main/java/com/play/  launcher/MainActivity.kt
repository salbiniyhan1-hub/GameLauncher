package com.play.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class App(val name: String, val pkg: String, val cls: String, val icon: Drawable, val auto: String)

class Skin(val name: String, val top: String, val bottom: String, val a: String, val b: String)

class MainActivity : Activity() {
    private val skins = listOf(
        Skin("Neon Arcade", "#0D1033", "#4A1466", "#35E0FF", "#FF4FA3"),
        Skin("Ocean", "#031B2E", "#0B5563", "#5CFFD1", "#4DA8FF"),
        Skin("Sunset", "#2B0F3A", "#A23B4A", "#FFC857", "#FF6B6B"),
        Skin("Black Gold", "#000000", "#2A210C", "#FFD700", "#F5E6A8"))

    private val prefs by lazy { getSharedPreferences("folders", MODE_PRIVATE) }
    private val skin get() = skins[prefs.getInt("_skin", 0)]
    private var apps = listOf<App>()
    private lateinit var grid: GridView
    private lateinit var search: EditText
    private var folder: AlertDialog? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun color(c: String) = Color.parseColor(c)

    private fun box(fill: String, radius: Int, stroke: String? = null) = GradientDrawable().apply {
        setColor(color(fill))
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(2), color(stroke))
    }

    private fun text(value: String, size: Float, tint: String = "#FFFFFF") = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color(tint))
        gravity = Gravity.CENTER
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        apps = load()
        build()
    }

    override fun onResume() {
        super.onResume()
        apps = load()
        show()
    }

    override fun onPause() {
        super.onPause()
        folder?.dismiss()
    }

    @Deprecated("Home screen stays open")
    override fun onBackPressed() = search.setText("")

    private fun build() {
        window.statusBarColor = color(skin.top)
        window.navigationBarColor = color(skin.bottom)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(color(skin.top), color(skin.bottom)))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(12))
            background = box("#1FFFFFFF", 28, skin.a)
        }
        card.addView(TextClock(this).apply {
            format12Hour = "h:mm"
            format24Hour = "HH:mm"
            textSize = 58f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            setTextColor(Color.WHITE)
            setShadowLayer(dp(10).toFloat(), 0f, 0f, color(skin.a))
            gravity = Gravity.CENTER
        })
        card.addView(TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"
            format24Hour = "EEEE, d MMMM"
            textSize = 14f
            setTextColor(color(skin.b))
            gravity = Gravity.CENTER
        })

        search = EditText(this).apply {
            hint = "🔍  Search apps"
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            background = box("#26FFFFFF", 24)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) = show()
            })
        }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(search, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(text("⚙", 24f, skin.a).apply {
            background = box("#26FFFFFF", 24)
            setOnClickListener { menu() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { leftMargin = dp(8) })

        grid = GridView(this).apply {
            numColumns = 4
            verticalSpacing = dp(16)
            isVerticalScrollBarEnabled = false
            setPadding(0, dp(16), 0, dp(16))
        }

        val dock = LinearLayout(this).apply {
            setPadding(dp(6), dp(8), dp(6), dp(8))
            background = box("#33FFFFFF", 30, skin.b)
        }
        val links = listOf(
            "📞" to Intent(Intent.ACTION_DIAL),
            "💬" to Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            "🌐" to Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            "📷" to Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        for ((symbol, intent) in links) dock.addView(text(symbol, 28f).apply {
            setOnClickListener { launch(intent) }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))

        root.addView(card)
        root.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(dock)
        setContentView(root)
        show()
    }

    private fun menu() {
        AlertDialog.Builder(this).setTitle("PlayDeck")
            .setItems(arrayOf("🎨  Change theme", "🏠  Set as default launcher")) { _, i ->
                if (i == 0) themes() else launch(Intent(Settings.ACTION_HOME_SETTINGS))
            }.show()
    }

    private fun themes() {
        AlertDialog.Builder(this).setTitle("Theme")
            .setItems(skins.map { it.name }.toTypedArray()) { _, i ->
                prefs.edit().putInt("_skin", i).apply()
                build()
            }.show()
    }

    private fun launch(intent: Intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't open that on this phone", Toast.LENGTH_SHORT).show()
        }
    }

    private fun load(): List<App> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                val pkg = it.activityInfo.packageName
                val name = it.loadLabel(packageManager).toString()
                App(name, pkg, it.activityInfo.name, it.loadIcon(packageManager),
                    sort(it.activityInfo.applicationInfo, pkg, name))
            }
            .sortedBy { it.name.lowercase() }
    }

    @Suppress("DEPRECATION")
    private fun sort(info: ApplicationInfo, pkg: String, name: String): String {
        val video = listOf("youtube", "netflix", "hotstar", "primevideo", "avod", "spotify",
            "jiocinema", "zee5", "sonyliv", "sunnxt", "twitch", "mxtech", "music", "video")
        return when {
            info.category == ApplicationInfo.CATEGORY_GAME ||
                info.flags and ApplicationInfo.FLAG_IS_GAME != 0 -> "Games"
            info.category == ApplicationInfo.CATEGORY_VIDEO ||
                info.category == ApplicationInfo.CATEGORY_AUDIO ||
                name.equals("Astro GO", true) ||
                video.any { pkg.contains(it) } -> "Entertainment"
            else -> "Home"
        }
    }

    private fun place(app: App) = prefs.getString(app.pkg, app.auto)!!

    private fun show() {
        val query = search.text.toString().trim()
        val items: List<Any> = if (query.isEmpty())
            listOf<Any>("Games", "Entertainment") + apps.filter { place(it) == "Home" }
        else apps.filter { it.name.contains(query, true) }
        grid.adapter = adapter(items)
    }

    private fun adapter(items: List<Any>) = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(i: Int) = items[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val item = items[i]
            val app = item as? App
            val cell = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val icon: View = if (app != null) ImageView(this@MainActivity).apply {
                setImageDrawable(app.icon)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = box("#1FFFFFFF", 20)
            } else text(if (item == "Games") "🎮" else "🎬", 28f).apply {
                background = box("#44FFFFFF", 20, if (item == "Games") skin.a else skin.b)
            }
            val title = app?.name ?: "$item (${apps.count { place(it) == item }})"
            val label = text(title, 12f).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, 0)
            }
            cell.addView(icon, LinearLayout.LayoutParams(dp(62), dp(62)))
            cell.addView(label, LinearLayout.LayoutParams(-1, -2))
            cell.setOnClickListener {
                if (app != null) launch(Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(ComponentName(app.pkg, app.cls)))
                else openFolder(item as String)
            }
            if (app != null) cell.setOnLongClickListener { move(app); true }
            return cell
        }
    }

    private fun openFolder(name: String) {
        val inside = apps.filter { place(it) == name }
        val view = GridView(this).apply {
            numColumns = 3
            verticalSpacing = dp(18)
            setPadding(dp(12), dp(18), dp(12), dp(18))
            adapter = adapter(inside)
        }
        folder = AlertDialog.Builder(this).setTitle(name).setView(view).create().apply {
            if (inside.isEmpty()) setMessage("Long-press an app to move it here.")
            window?.setBackgroundDrawable(box("#F2161830", 28, if (name == "Games") skin.a else skin.b))
            show()
        }
    }

    private fun move(app: App) {
        val places = arrayOf("Home", "Games", "Entertainment")
        AlertDialog.Builder(this).setTitle("Move ${app.name} to")
            .setItems(places) { _, i ->
                prefs.edit().putString(app.pkg, places[i]).apply()
                folder?.dismiss()
                show()
            }.show()
    }
}

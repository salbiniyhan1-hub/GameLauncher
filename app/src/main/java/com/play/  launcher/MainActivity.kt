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
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class App(val name: String, val pkg: String, val cls: String, val icon: Drawable, val auto: String)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("folders", MODE_PRIVATE) }
    private var apps = listOf<App>()
    private lateinit var grid: GridView
    private lateinit var search: EditText
    private var folder: AlertDialog? = null

    private val cyan = Color.parseColor("#35E0FF")
    private val pink = Color.parseColor("#FF4FA3")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(color: String, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(Color.parseColor(color))
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(2), stroke)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(14), dp(14), dp(14), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#151A3A"), Color.parseColor("#3A1757")))
        }
        val clock = TextClock(this).apply {
            format12Hour = "h:mm"
            format24Hour = "HH:mm"
            textSize = 56f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        search = EditText(this).apply {
            hint = "Search apps"
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            background = box("#33FFFFFF", 22)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) = show()
            })
        }
        grid = GridView(this).apply {
            numColumns = 4
            verticalSpacing = dp(18)
            setPadding(0, dp(18), 0, dp(18))
        }
        root.addView(clock)
        root.addView(search)
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        load()
        show()
    }

    override fun onPause() {
        super.onPause()
        folder?.dismiss()
    }

    @Deprecated("Home screen stays open")
    override fun onBackPressed() = search.setText("")

    private fun load() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                val info = it.activityInfo.applicationInfo
                val pkg = it.activityInfo.packageName
                App(it.loadLabel(packageManager).toString(), pkg, it.activityInfo.name,
                    it.loadIcon(packageManager), sort(info, pkg))
            }
            .sortedBy { it.name.lowercase() }
    }

    @Suppress("DEPRECATION")
    private fun sort(info: ApplicationInfo, pkg: String): String {
        val video = listOf("youtube", "netflix", "hotstar", "primevideo", "avod", "spotify",
            "jiocinema", "zee5", "sonyliv", "sunnxt", "twitch", "mxtech", "music", "video")
        return when {
            info.category == ApplicationInfo.CATEGORY_GAME ||
                info.flags and ApplicationInfo.FLAG_IS_GAME != 0 -> "Games"
            info.category == ApplicationInfo.CATEGORY_VIDEO ||
                info.category == ApplicationInfo.CATEGORY_AUDIO ||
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
            } else TextView(this@MainActivity).apply {
                text = if (item == "Games") "🎮" else "🎬"
                textSize = 28f
                gravity = Gravity.CENTER
                background = box("#44FFFFFF", 18, if (item == "Games") cyan else pink)
            }
            val label = TextView(this@MainActivity).apply {
                text = app?.name ?: item as String
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, 0)
            }
            cell.addView(icon, LinearLayout.LayoutParams(dp(60), dp(60)))
            cell.addView(label, LinearLayout.LayoutParams(-1, -2))
            cell.setOnClickListener {
                if (app != null) open(app) else openFolder(item as String)
            }
            if (app != null) cell.setOnLongClickListener { move(app); true }
            return cell
        }
    }

    private fun open(app: App) {
        startActivity(Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.pkg, app.cls))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
            window?.setBackgroundDrawable(box("#F0191D3D", 28, if (name == "Games") cyan else pink))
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

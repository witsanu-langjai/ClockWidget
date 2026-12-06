package com.lungjai.customclockwidget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.*
import kotlin.concurrent.thread

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateAppWidget(context, appWidgetManager, appWidgetId)
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    companion object {
        private const val PREFS_NAME = "ClockWidgetPrefs"

        private val randomQuotes = arrayOf(
            "☕ อย่าลืมดื่มน้ำสะอาดระหว่างวันนะ เดี๋ยวคอแห้ง สมองจะไม่แล่นเอา!",
            "🪙 อัปเดต: ช่วงนี้ราคาทองคำผันผวน ใครมีทองเก็บไว้ลองเช็กราคาดูนะ!",
            "😎 วัยรุ่นตอนปลาย อย่างเราต้องสู้ต่อไป อายุเป็นเพียงตัวเลข ความเท่สิของจริง!",
            "💦 เตรียมตัวให้พร้อม! เทศกาลสำคัญและวันหยุดยาวกำลังจะมาถึง วางแผนพักผ่อนกันหรือยัง?",
            "🔋 ชาร์จแบตแท็บเล็ตและปากกาแล้ว อย่าลืมชาร์จพลังให้ตัวเองด้วยนะ",
            "🌙 พักสายตาจากหน้าจอทุกๆ 20 นาที มองออกไปไกลๆ ช่วยถนอมสายตาได้เยอะเลย",
            "🌤️ อากาศเปลี่ยนแปลงบ่อย ดูแลสุขภาพด้วยนะครับ ถ้าร้อนก็เปิดแอร์ ถ้าหนาวก็ห่มผ้า",
            "🚀 วันนี้จะเป็นวันที่ดี มีเรื่องให้ยิ้มได้แน่นอน เชื่อลุงสิ!",
            "🥗 มื้อเย็นนี้อย่าลืมทานผักผลไม้บ้างนะ ร่างกายจะได้แข็งแรงอยู่ยาวๆ",
            "📝 ถ้านั่งนานเกินไปแล้ว ลองลุกขึ้นมายืดเส้นยืดสาย ขยับแข้งขยับขาสัก 2 นาทีดูครับ"
        )

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val is24Hour = prefs.getBoolean("is24Hour_$appWidgetId", true)
            val themeColor = prefs.getString("themeColor_$appWidgetId", "GREEN_GOLD") ?: "GREEN_GOLD"
            val customNote = prefs.getString("customNote_$appWidgetId", "") ?: ""
            val lastTemp = prefs.getString("lastTemp", "--°C") ?: "--°C"

            val views = RemoteViews(context.packageName, R.layout.widget_clock)

            if (is24Hour) {
                views.setCharSequence(R.id.text_clock, "setFormat24Hour", "HH:mm")
                views.setCharSequence(R.id.text_clock, "setFormat12Hour", "HH:mm")
            } else {
                views.setCharSequence(R.id.text_clock, "setFormat24Hour", "hh:mm a")
                views.setCharSequence(R.id.text_clock, "setFormat12Hour", "hh:mm a")
            }

            val calendar = Calendar.getInstance()
            val thaiMonths = arrayOf(
                "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
                "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
            )
            val thaiDays = arrayOf("อาทิตย์", "จันทร์", "อังคาร", "พุธ", "พฤหัสบดี", "ศุกร์", "เสาร์")
            val dayName = thaiDays[calendar.get(Calendar.DAY_OF_WEEK) - 1]
            val dayNum = calendar.get(Calendar.DAY_OF_MONTH)
            val monthName = thaiMonths[calendar.get(Calendar.MONTH)]
            val buddhistYear = calendar.get(Calendar.YEAR) + 543
            views.setTextViewText(R.id.text_date, "วัน$dayName $dayNum $monthName $buddhistYear")

            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val tabletBat = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val chargingIcon = if (bm.isCharging) "⚡" else ""
            val penBatText = getPenBatteryText(context)
            views.setTextViewText(R.id.text_info, "🌡️ $lastTemp   🔋 $tabletBat%$chargingIcon$penBatText")

            val marqueeText = if (customNote.isNotBlank()) {
                "📌 เตือนความจำ: $customNote"
            } else {
                val runners = arrayOf("🏃‍♂️💨", "🐈💨", "🚗💨", "🛸✨", "🦖💨", "🛵💨")
                val minute = calendar.get(Calendar.MINUTE)
                val runner = runners[minute % runners.size]
                if (dayNum == 1 || dayNum == 16) {
                    val rand = Random()
                    val lucky2 = String.format("%02d", rand.nextInt(100))
                    val lucky3 = String.format("%03d", rand.nextInt(1000))
                    "$runner 🎰 วันนี้วันหวยออก! แนวทางเลขเด็ดงวดนี้: $lucky2 - $lucky3 (ขอให้เฮงๆ รวยๆ นะครับ!)"
                } else {
                    "$runner ${randomQuotes[minute % randomQuotes.size]}"
                }
            }
            views.setTextViewText(R.id.text_marquee, marqueeText)
            views.setBoolean(R.id.text_marquee, "setSelected", true)

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            val clockSize = minOf(minWidth * 0.24f, minHeight * 0.42f).coerceIn(32f, 120f)
            val subSize = minOf(minWidth * 0.055f, minHeight * 0.11f).coerceIn(12f, 24f)

            views.setTextViewTextSize(R.id.text_clock, TypedValue.COMPLEX_UNIT_SP, clockSize)
            views.setTextViewTextSize(R.id.text_date, TypedValue.COMPLEX_UNIT_SP, subSize)
            views.setTextViewTextSize(R.id.text_info, TypedValue.COMPLEX_UNIT_SP, subSize)
            views.setTextViewTextSize(R.id.text_marquee, TypedValue.COMPLEX_UNIT_SP, (subSize * 1.15f).coerceIn(14f, 26f))

            val (bgColor, clockColor, dateColor, infoColor) = when (themeColor) {
                "GREEN_GOLD" -> arrayOf("#CC143326", "#FFD700", "#E8F5E9", "#FFD700")
                "DARK_MINIMAL" -> arrayOf("#CC121212", "#FFFFFF", "#CBD5E1", "#38BDF8")
                "LIGHT_CLEAN" -> arrayOf("#E6FFFFFF", "#1E293B", "#475569", "#0284C7")
                "OCEAN_BLUE" -> arrayOf("#CC0C2D48", "#7DD3FC", "#E0F2FE", "#38BDF8")
                "SUNSET_ORANGE" -> arrayOf("#CC431407", "#FDBA74", "#FFEDD5", "#FB923C")
                "CYBER_PURPLE" -> arrayOf("#CC2E1065", "#F0ABFC", "#FAE8FF", "#22D3EE")
                "ROSE_GOLD" -> arrayOf("#CC4C0519", "#FECDD3", "#FFE4E6", "#FDA4AF")
                else -> arrayOf("#00000000", "#FFFFFF", "#FFFFFF", "#FFFFFF")
            }
            views.setInt(R.id.widget_root, "setBackgroundColor", Color.parseColor(bgColor))
            views.setTextColor(R.id.text_clock, Color.parseColor(clockColor))
            views.setTextColor(R.id.text_date, Color.parseColor(dateColor))
            views.setTextColor(R.id.text_info, Color.parseColor(infoColor))
            views.setTextColor(R.id.text_marquee, Color.parseColor(dateColor))

            val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context, appWidgetId, configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
            fetchTemperature(context)
        }

        private fun getPenBatteryText(context: Context): String {
            return try {
                val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val adapter = btManager?.adapter ?: return ""
                val devices = adapter.bondedDevices ?: return ""
                for (device in devices) {
                    val name = device.name ?: ""
                    if (name.contains("Pen", ignoreCase = true) || name.contains("Stylus", ignoreCase = true) || name.contains("Pencil", ignoreCase = true)) {
                        val method = device.javaClass.getMethod("getBatteryLevel")
                        val level = method.invoke(device) as? Int ?: -1
                        if (level in 0..100) return "   🖊️ $level%"
                    }
                }
                ""
            } catch (e: Exception) {
                ""
            }
        }

        private fun fetchTemperature(context: Context) {
            thread {
                try {
                    val url = URL("https://api.open-meteo.com/v1/forecast?latitude=18.57&longitude=99.00&current_weather=true")
                    val conn = url.openConnection() as HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.connectTimeout = 5000
                    conn.readTimeout = 5000

                    if (conn.responseCode == 200) {
                        val response = conn.inputStream.bufferedReader().readText()
                        val temp = JSONObject(response).getJSONObject("current_weather").getDouble("temperature")
                        val tempStr = "${Math.round(temp)}°C"
                        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit().putString("lastTemp", tempStr).apply()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}

class WidgetConfigActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 100)
            }
        }

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        scroll.addView(layout)

        val title = TextView(this).apply {
            text = "⚙️ ตั้งค่า Widget นาฬิกา"
            textSize = 22f
            setPadding(0, 0, 0, 32)
        }
        layout.addView(title)

        val switch24H = Switch(this).apply {
            text = "แสดงเวลาแบบ 24 ชั่วโมง"
            isChecked = true
            textSize = 18f
            setPadding(0, 16, 0, 32)
        }
        layout.addView(switch24H)

        val themeLabel = TextView(this).apply {
            text = "เลือกธีมสี:"
            textSize = 16f
        }
        layout.addView(themeLabel)

        val themeNames = arrayOf(
            "เขียว-ทอง (หรูหรา)", "ดำมินิมอล", "ขาวสะอาดตา", "ฟ้าน้ำทะเล",
            "ส้มพระอาทิตย์ตก", "ม่วงไซเบอร์", "โรสโกลด์", "พื้นหลังใส"
        )
        val themeKeys = arrayOf(
            "GREEN_GOLD", "DARK_MINIMAL", "LIGHT_CLEAN", "OCEAN_BLUE",
            "SUNSET_ORANGE", "CYBER_PURPLE", "ROSE_GOLD", "TRANSPARENT"
        )
        val themeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@WidgetConfigActivity, android.R.layout.simple_spinner_dropdown_item, themeNames)
        }
        layout.addView(themeSpinner)

        val noteLabel = TextView(this).apply {
            text = "\nโน้ตเตือนความจำ (เว้นว่าง = สุ่มคำคม/ใบ้หวย):"
            textSize = 16f
        }
        layout.addView(noteLabel)

        val noteInput = EditText(this).apply {
            hint = "เช่น อย่าลืมกินน้ำ หรือ เข้ากะ 23:00"
        }
        layout.addView(noteInput)

        val saveBtn = Button(this).apply {
            text = "บันทึกและอัปเดต Widget"
            setPadding(0, 32, 0, 32)
        }
        layout.addView(saveBtn)

        setContentView(scroll)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        saveBtn.setOnClickListener {
            val prefs = getSharedPreferences("ClockWidgetPrefs", Context.MODE_PRIVATE).edit()
            prefs.putBoolean("is24Hour_$appWidgetId", switch24H.isChecked)
            prefs.putString("themeColor_$appWidgetId", themeKeys[themeSpinner.selectedItemPosition])
            prefs.putString("customNote_$appWidgetId", noteInput.text.toString())
            prefs.apply()

            val appWidgetManager = AppWidgetManager.getInstance(this)
            ClockWidgetProvider.updateAppWidget(this, appWidgetManager, appWidgetId)

            val resultValue = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            setResult(RESULT_OK, resultValue)
            finish()
        }
    }
}

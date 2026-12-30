package ir.tasvirpak.app

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var pickButton: Button
    private lateinit var processButton: Button
    private var selectedUri: Uri? = null

    companion object { private const val PICK_IMAGE = 4101 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(48, 12, 105)
        window.navigationBarColor = Color.rgb(48, 12, 105)
        buildScreen()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(26), dp(20), dp(20))
            setBackgroundColor(Color.rgb(249, 246, 255))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(22), dp(16), dp(24))
            setBackgroundColor(Color.rgb(76, 29, 149))
        }
        header.addView(label("تصویری‌نو", 30f, Color.WHITE, true), matchWrap())
        header.addView(label("پردازش سریع تصاویر؛ با حفظ کیفیت", 14f, Color.WHITE), matchWrap())
        page.addView(header, matchWrap())
        page.addView(space(22))

        val intro = label("▧
یک تصویر انتخاب کنید
از گالری گوشی خود عکس موردنظر را انتخاب کنید", 19f, Color.rgb(65, 25, 130), true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(22), dp(12), dp(22))
            setBackgroundColor(Color.rgb(239, 231, 255))
        }
        page.addView(intro, matchWrap())
        page.addView(space(14))

        pickButton = actionButton("▣   انتخاب تصویر از گالری", Color.rgb(101, 53, 190)) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            }
            startActivityForResult(intent, PICK_IMAGE)
        }
        page.addView(pickButton, matchWrap())
        page.addView(space(12))

        val settingsTitle = label("⚙   تنظیمات پردازش", 18f, Color.rgb(65, 25, 130), true)
        page.addView(settingsTitle, matchWrap())
        page.addView(label("✓   حذف متادیتای شخصی و اطلاعات مکانی
✓   ذخیره با نام تصادفی و یکتا
✓   پردازش آفلاین روی گوشی", 14f, Color.rgb(60, 54, 72)).apply {
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }, matchWrap())

        processButton = actionButton("✦   پردازش و ذخیره تصویر", Color.rgb(76, 29, 149)) {
            selectedUri?.let { processImage(it) } ?: Toast.makeText(this, "ابتدا یک تصویر انتخاب کنید", Toast.LENGTH_SHORT).show()
        }
        processButton.isEnabled = false
        page.addView(processButton, matchWrap())
        progress = ProgressBar(this).apply { visibility = View.GONE }
        page.addView(progress, LinearLayout.LayoutParams(dp(40), dp(40)).apply { gravity = Gravity.CENTER; topMargin = dp(14) })
        status = label("هنوز تصویری انتخاب نشده است.", 14f, Color.rgb(75, 65, 90)).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(18), dp(10), dp(18))
            setBackgroundColor(Color.rgb(239, 231, 255))
        }
        page.addView(status, matchWrap())
        page.addView(space(8))
        page.addView(label("توجه: بازنویسی تصویر، برچسب هوش مصنوعی اینستاگرام را لزوماً حذف نمی‌کند.", 11f, Color.GRAY).apply { gravity = Gravity.CENTER }, matchWrap())
        setContentView(page)
    }

    private fun processImage(uri: Uri) {
        pickButton.isEnabled = false; processButton.isEnabled = false
        progress.visibility = View.VISIBLE; status.text = "در حال پردازش و ذخیره تصویر…"
        worker.execute {
            try {
                val mime = contentResolver.getType(uri)?.lowercase() ?: "image/jpeg"
                val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: throw IOException("خواندن تصویر ناموفق بود.")
                val png = mime.contains("png")
                val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val ext = if (png) "png" else "jpg"
                val name = "TasviriNo_${UUID.randomUUID()}.$ext"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
                    if (Build.VERSION.SDK_INT >= 29) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TasviriNo")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val outUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("ساخت فایل خروجی ناموفق بود.")
                try {
                    contentResolver.openOutputStream(outUri, "w")?.use { out ->
                        if (!bitmap.compress(format, 100, out)) throw IOException("ذخیره تصویر ناموفق بود.")
                        out.flush()
                    } ?: throw IOException("باز کردن فایل خروجی ناموفق بود.")
                    if (Build.VERSION.SDK_INT >= 29) {
                        contentResolver.update(outUri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                    }
                } catch (e: Exception) { contentResolver.delete(outUri, null, null); throw e }
                finally { bitmap.recycle() }
                runOnUiThread {
                    progress.visibility = View.GONE; pickButton.isEnabled = true; processButton.isEnabled = true
                    status.text = "✓ تصویر پردازش و ذخیره شد.
متادیتای شخصی از نسخه خروجی حذف شد.
$name"
                    Toast.makeText(this, "تصویر در گالری ذخیره شد", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progress.visibility = View.GONE; pickButton.isEnabled = true; processButton.isEnabled = selectedUri != null
                    status.text = "خطا در پردازش: ${e.message ?: "خطای نامشخص"}"
                }
            }
        }
        
    @Deprecated("Using activity result for Android 8 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK) {
            selectedUri = data?.data
            processButton.isEnabled = selectedUri != null
            status.text = if (selectedUri != null) "تصویر انتخاب شد. برای ادامه، پردازش و ذخیره را بزنید." else "انتخاب تصویر لغو شد."
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    private fun actionButton(textValue: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = textValue; textSize = 16f; isAllCaps = false; setTextColor(Color.WHITE)
        setBackgroundColor(color); typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { action() }
    }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    override fun onDestroy() { worker.shutdown(); super.onDestroy() }
}

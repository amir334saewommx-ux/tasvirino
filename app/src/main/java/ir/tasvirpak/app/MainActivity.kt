
package ir.tasvirpak.app

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val purple = Color.rgb(105, 55, 190)
    private val darkPurple = Color.rgb(72, 35, 140)
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var processButton: Button

    private var selectedUri: Uri? = null

    companion object {
        private const val PICK_IMAGE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = darkPurple
        window.navigationBarColor = darkPurple

        createInterface()
    }

    private fun createInterface() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(30), dp(24), dp(24))
            setBackgroundColor(Color.rgb(248, 245, 255))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val title = TextView(this).apply {
            text = "✨ تصویری‌نو"
            textSize = 30f
            setTextColor(darkPurple)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        root.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "پردازش سریع و ذخیره تصاویر"
            textSize = 16f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
        }

        root.addView(subtitle, matchWrap())

        root.addView(space(35))

        val icon = TextView(this).apply {
            text = "🤖 🧹"
            textSize = 65f
            gravity = Gravity.CENTER
        }

        root.addView(icon, matchWrap())

        root.addView(space(25))

        val pickButton = actionButton(
            "🖼️   انتخاب تصویر از گالری",
            purple
        ) {
            openGallery()
        }

        root.addView(pickButton, matchWrap())

        root.addView(space(15))

        processButton = actionButton(
            "⚡   پردازش و ذخیره تصویر",
            darkPurple
        ) {
            processImage()
        }

        processButton.isEnabled = false

        root.addView(processButton, matchWrap())

        root.addView(space(25))

        progress = ProgressBar(this).apply {
            visibility = View.GONE
        }

        root.addView(progress)

        status = TextView(this).apply {
            text = "لطفاً یک تصویر انتخاب کنید"
            textSize = 15f
            setTextColor(darkPurple)
            gravity = Gravity.CENTER
        }

        root.addView(status, matchWrap())

        root.addView(space(35))

        val footer = TextView(this).apply {
            text = "تصویری‌نو | نسخه ۱.۰"
            textSize = 12f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
        }

        root.addView(footer, matchWrap())

        setContentView(root)
    }

    private fun openGallery() {

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        startActivityForResult(intent, PICK_IMAGE)
    }

    @Deprecated("Using activity result for Android 8 compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == PICK_IMAGE &&
            resultCode == RESULT_OK
        ) {
            selectedUri = data?.data

            processButton.isEnabled = selectedUri != null

            status.text = "تصویر انتخاب شد. آماده پردازش است."
        }
    }

    private fun processImage() {

        val uri = selectedUri ?: return

        processButton.isEnabled = false
        progress.visibility = View.VISIBLE
        status.text = "در حال پردازش تصویر..."

        worker.execute {

            try {

                val input = contentResolver.openInputStream(uri)
                    ?: throw Exception("خواندن تصویر ناموفق بود")

                val bitmap = input.use {
                    BitmapFactory.decodeStream(it)
                } ?: throw Exception("تصویر قابل خواندن نیست")

                val filename =
                    "TasviriNo_${UUID.randomUUID()}.jpg"

                val values = android.content.ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")

                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "Pictures/TasviriNo"
                        )
                        put(
                            MediaStore.Images.Media.IS_PENDING,
                            1
                        )
                    }
                }

                val outputUri = contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: throw Exception("ساخت فایل خروجی ناموفق بود")

                try {

                    val output = contentResolver.openOutputStream(
                        outputUri,
                        "w"
                    ) ?: throw Exception("ذخیره تصویر ناموفق بود")

                    output.use {
                        if (!bitmap.compress(
                                Bitmap.CompressFormat.JPEG,
                                95,
                                it
                            )
                        ) {
                            throw Exception("فشرده‌سازی تصویر ناموفق بود")
                        }

                        it.flush()
                    }

                    if (android.os.Build.VERSION.SDK_INT >= 29) {

                        contentResolver.update(
                            outputUri,
                            android.content.ContentValues().apply {
                                put(
                                    MediaStore.Images.Media.IS_PENDING,
                                    0
                                )
                            },
                            null,
                            null
                        )
                    }

                } catch (e: Exception) {
                    contentResolver.delete(outputUri, null, null)
                    throw e
                }

                bitmap.recycle()

                runOnUiThread {

                    progress.visibility = View.GONE
                    processButton.isEnabled = true

                    status.text =
                        "✓ تصویر با موفقیت پردازش و ذخیره شد"

                    Toast.makeText(
                        this,
                        "تصویر در گالری ذخیره شد",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } catch (e: Exception) {

                runOnUiThread {

                    progress.visibility = View.GONE
                    processButton.isEnabled = true

                    status.text =
                        "خطا در پردازش: ${e.message ?: "خطای نامشخص"}"
                }
            }
        }
    }

    private fun actionButton(
        textValue: String,
        color: Int,
        action: () -> Unit
    ): Button {

        return Button(this).apply {
            text = textValue
            textSize = 16f
            isAllCaps = false

            setTextColor(Color.WHITE)
            setBackgroundColor(color)

            typeface = Typeface.DEFAULT_BOLD

            setPadding(
                dp(12),
                dp(12),
                dp(12),
                dp(12)
            )

            setOnClickListener {
                action()
            }
        }
    }

    private fun space(height: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                1,
                dp(height)
            )
        }
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    private fun matchWrap(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}

package com.example.middlecrop

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Bitmap.CompressFormat
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

class EditorActivity : AppCompatActivity() {
    private lateinit var cropStitchView: CropStitchView
    private lateinit var tvInfo: TextView
    private lateinit var btnSave: Button
    private lateinit var btnReset: Button
    private var bitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        cropStitchView = findViewById(R.id.cropStitchView)
        tvInfo = findViewById(R.id.tvInfo)
        btnSave = findViewById(R.id.btnSave)
        btnReset = findViewById(R.id.btnReset)

        val imageUri = intent.getStringExtra("image_uri")
        if (imageUri == null) {
            Toast.makeText(this, "No image URI provided", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadImage(Uri.parse(imageUri))

        btnSave.setOnClickListener { saveStitchedImage() }
        btnReset.setOnClickListener {
            cropStitchView.resetCrop()
            tvInfo.text = getString(R.string.drag_lines)
        }
    }

    private fun loadImage(uri: Uri) {
        try {
            val source = if (uri.scheme == "content") {
                MediaStore.Images.Media.getBitmap(contentResolver, uri)
            } else {
                BitmapFactory.decodeFile(uri.path)
            }
            if (source == null) {
                Toast.makeText(this, "Could not decode image", Toast.LENGTH_LONG).show()
                finish()
                return
            }
            bitmap = source
            cropStitchView.setBitmap(source)
            tvInfo.text = getString(R.string.drag_lines)
        } catch (e: Exception) {
            Toast.makeText(this, "Failed to load image: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun saveStitchedImage() {
        val bmp = bitmap
        if (bmp == null) {
            Toast.makeText(this, "Error: No image loaded", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val top = cropStitchView.cropTop
            val bottom = cropStitchView.cropBottom
            val height = bmp.height
            val width = bmp.width

            val t = top.coerceIn(0f, height.toFloat()).toInt()
            val bt = bottom.coerceIn(t.toFloat(), height.toFloat()).toInt()

            val bandHeight = bt - t
            val remaining = height - bandHeight
            if (remaining <= 0) {
                Toast.makeText(this, "Selected band covers the whole image", Toast.LENGTH_SHORT).show()
                return
            }

            val result = Bitmap.createBitmap(width, remaining, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)

            // Top part
            canvas.drawBitmap(bmp, Rect(0, 0, width, t), Rect(0, 0, width, t), null)
            // Bottom part stitched directly below top part
            canvas.drawBitmap(
                bmp,
                Rect(0, bt, width, height),
                Rect(0, t, width, t + (height - bt)),
                null
            )

            val filename = "Stitched_${System.currentTimeMillis()}.png"
            var saved = false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MiddleCrop")
                }
                val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                if (imageUri != null) {
                    resolver.openOutputStream(imageUri).use { out ->
                        if (out != null) {
                            result.compress(CompressFormat.PNG, 100, out)
                            saved = true
                        }
                    }
                }
            } else {
                val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val appDir = File(imagesDir, "MiddleCrop")
                if (!appDir.exists()) appDir.mkdirs()
                val imageFile = File(appDir, filename)
                FileOutputStream(imageFile).use { out ->
                    result.compress(CompressFormat.PNG, 100, out)
                    saved = true
                }
                // Broadcast to gallery scanner
                sendBroadcast(Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(imageFile)))
            }

            if (saved) {
                Toast.makeText(this, "Saved to Gallery (Pictures/MiddleCrop)", Toast.LENGTH_LONG).show()
                finish()
            } else {
                Toast.makeText(this, "Failed to save image", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            Toast.makeText(this, "Save error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }
}
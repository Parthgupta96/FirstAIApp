package com.parth.firstaiapp

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Turns a recorded [GraphicsLayer] into a PNG in the cache folder and opens the share sheet.
 * Used by the roast card and the interview scorecard.
 */
suspend fun shareImage(context: Context, layer: GraphicsLayer, fileName: String) {
    val bitmap = layer.toImageBitmap().asAndroidBitmap()
    // Disk work goes to the IO thread pool so the UI doesn't stutter.
    val file = withContext(Dispatchers.IO) {
        // Must match the folder in res/xml/file_paths.xml. Same name each time: the old one is replaced.
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        File(dir, fileName).also { file ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    // Other apps can't read our private files. FileProvider gives them a content:// link instead,
    // which only works for the apps we grant it to.
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri) // Lets the share sheet show a preview of the image.
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share)))
}

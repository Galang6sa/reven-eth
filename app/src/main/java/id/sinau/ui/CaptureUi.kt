package id.sinau.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/**
 * Foto papan tulis/slide → catatan. Membuka kamera (tanpa izin kamera: lewat app Kamera HP);
 * kalau tidak ada app kamera, membuka galeri. Hasilnya dikirim ke AI lalu muncul usulan catatan.
 */
@Composable
fun rememberBoardCapture(vm: AppViewModel, nav: Nav, courseId: Int?): () -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Uri?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.photoToNote(uri, courseId)
            nav.ai(null)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pending
        if (ok && u != null) {
            vm.photoToNote(u, courseId)
            nav.ai(null)
        }
    }
    return {
        val dir = File(ctx.getExternalFilesDir(null), "capture").apply { mkdirs() }
        val f = File(dir, "papan_${System.currentTimeMillis()}.jpg")
        val uri = runCatching { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f) }.getOrNull()
        pending = uri
        try {
            if (uri != null) camera.launch(uri) else gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
}

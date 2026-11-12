package cat.tecnocampus.bloodbag.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable fun rememberQrScanner(onResult: (String) -> Unit, onCancelled: () -> Unit = {}): () -> Unit {
    val currentResult by rememberUpdatedState(onResult)
    val currentCancelled by rememberUpdatedState(onCancelled)
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let(currentResult) ?: currentCancelled()
    }
    return { launcher.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
        .setPrompt("Escaneja un QR de Bloodbag").setBeepEnabled(false).setOrientationLocked(false)) }
}

@Composable fun QrDialog(title: String, payload: String, note: String, onDismiss: () -> Unit, extra: (@Composable () -> Unit)? = null) {
    val qr = remember(payload) {
        val bits = QRCodeWriter().encode(payload,BarcodeFormat.QR_CODE,720,720,mapOf(EncodeHintType.MARGIN to 4))
        Bitmap.createBitmap(720,720,Bitmap.Config.ARGB_8888).apply {
            setPixels(IntArray(720*720) { i -> if (bits[i%720,i/720]) android.graphics.Color.BLACK else android.graphics.Color.WHITE },0,720,0,0,720,720)
        }.asImageBitmap()
    }
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color.White, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(qr,"QR de Bloodbag",Modifier.fillMaxWidth().height(224.dp).background(Color.White))
            Text(note,fontSize = 12.sp)
            extra?.invoke()
        }
    }, confirmButton = { TextButton(onDismiss) { Text("Tanca") } })
}

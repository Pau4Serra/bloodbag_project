package cat.tecnocampus.bloodbag.domain

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.*
import org.junit.Test

class QrTokensTest {
    private val code = "0123456789ABCDEF0123456789ABCDEF"
    @Test fun tokensRejectObsoleteFormatsAndNeverCarryPointsOrPrivileges() {
        assertEquals(code,QrTokens.code(QrTokens.donation(code)))
        assertEquals("student123",QrTokens.studentId(QrTokens.student("student123")))
        for (bad in listOf("bloodbag://demo-donation/v1/$code","https://evil.test/$code",QrTokens.donation(code)+"?points=999",QrTokens.donation(code)+"#admin")) {
            assertThrows(IllegalArgumentException::class.java) { QrTokens.code(bad) }
        }
        assertThrows(IllegalArgumentException::class.java) { QrTokens.studentId("bloodbag://demo-student/v1/abc") }
        assertThrows(IllegalArgumentException::class.java) { QrTokens.studentId("bloodbag://student/v1/abc/def") }
    }
    @Test fun generatedQrActuallyDecodesToTheOriginalRecipientBoundPayload() {
        val payload = QrTokens.donation(code)
        val matrix = QRCodeWriter().encode(payload,BarcodeFormat.QR_CODE,400,400)
        val source = RGBLuminanceSource(400,400,IntArray(160000) { i -> if (matrix[i%400,i/400]) -16777216 else -1 })
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals(payload,decoded)
        assertEquals(code,QrTokens.code(decoded))
    }
}

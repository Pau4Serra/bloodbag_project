package cat.tecnocampus.bloodbag

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import cat.tecnocampus.bloodbag.ui.CloudHome
import cat.tecnocampus.bloodbag.ui.CloudProfile
import cat.tecnocampus.bloodbag.data.FirebaseSnapshot
import cat.tecnocampus.bloodbag.domain.Profile
import cat.tecnocampus.bloodbag.domain.ProfileState
import cat.tecnocampus.bloodbag.domain.ProfileStatus
import cat.tecnocampus.bloodbag.ui.BloodbagTheme
import cat.tecnocampus.bloodbag.ui.ShareInvitationDialog
import cat.tecnocampus.bloodbag.ui.SharedInvitation
import cat.tecnocampus.bloodbag.data.LiveCampaign
import com.google.firebase.Timestamp
import org.junit.Rule
import cat.tecnocampus.bloodbag.ui.writeStoryImage
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.Date

@RunWith(AndroidJUnit4::class)
class StoryImageTest {
    @get:Rule val compose = createComposeRule()
    @Test fun exportsNormalAndMaximumLengthCampaignsWithoutOverflow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val campaigns = listOf(
            "story-preview.png" to "Donació de sang al TecnoCampus",
            "story-preview-long.png" to "W".repeat(100)
        )
        val start = Timestamp(Date.from(Instant.parse("2026-12-02T09:00:00Z")))
        for ((fileName, title) in campaigns) {
            val invitation = SharedInvitation(
                LiveCampaign("preview", title, "TecnoCampus", start, start, emptyList()),
                "https://bloodbag-project.web.app/i/AAAAAAAAAAAAAAAAAAAAAA"
            )
            val png = ByteArrayOutputStream().use { output ->
                writeStoryImage(context, invitation, output)
                output.toByteArray()
            }
            val image = requireNotNull(BitmapFactory.decodeByteArray(png, 0, png.size))
            try {
                // No campaign text or decoration may invade the link sticker area.
                val stickerBackground = image.getPixel(72, 1260)
                for (y in 1260 until 1620) for (x in 72 until 1008) {
                    assertEquals("The link sticker area must stay clear", stickerBackground, image.getPixel(x, y))
                }
                val file = File(context.getExternalFilesDir(null), fileName)
                file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                assertTrue(file.length() > 0)
            } finally {
                image.recycle()
            }
        }
        val preview = mutableStateOf("dialog")
        val campaign = LiveCampaign("preview", "Donació de sang al TecnoCampus", "TecnoCampus", start, start, emptyList())
        val snapshot = FirebaseSnapshot(
            loading = false,
            profileState = ProfileState(ProfileStatus.READY, Profile("Aina Demo", "aina.demo@edu.tecnocampus.cat", "info", 2)),
            campaigns = listOf(campaign)
        )
        compose.setContent {
            BloodbagTheme {
                when (preview.value) {
                "dialog" -> ShareInvitationDialog(SharedInvitation(
                    campaign,
                    "https://bloodbag-project.web.app/i/AAAAAAAAAAAAAAAAAAAAAA"
                ), {})
                "profile" -> CloudProfile(snapshot, {}, {}, {}, {}, false, {})
                else -> CloudHome(snapshot, {}, {})
                }
            }
        }
        val dialog = compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
        File(context.getExternalFilesDir(null), "share-dialog-preview.png").outputStream().use {
            assertTrue(dialog.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.runOnIdle { preview.value = "profile" }
        compose.onNodeWithText("Tinc un codi d'invitació").performScrollTo()
        val profilePreview = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.getExternalFilesDir(null), "profile-preview.png").outputStream().use {
            assertTrue(profilePreview.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.runOnIdle { preview.value = "home" }
        val homePreview = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.getExternalFilesDir(null), "home-preview.png").outputStream().use {
            assertTrue(homePreview.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}

package dev.gaurav.cointrack

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.*
import android.content.res.Configuration
import java.io.File

abstract class NativeFlow(effectContext: CoroutineContext = EmptyCoroutineContext) {
    @OptIn(ExperimentalTestApi::class)
    @get:Rule val ui = createAndroidComposeRule<MainActivity>(effectContext = effectContext)
    protected val model get() = ViewModelProvider(ui.activity)[JournalModel::class.java]
    protected fun await(label: String) {
        ui.waitUntil(15000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }
    protected fun tap(name: String) = ui.onNodeWithText(name).performClick()
    protected fun icon(name: String) = ui.onNodeWithContentDescription(name).performClick()
    protected fun systemDark(): Boolean {
        val config = ui.activity.resources.configuration
        return config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    protected fun capture(name: String, sheet: Boolean=false) {
        ui.waitForIdle()
        if (model.draft != null || model.screen == Screen.Today) {
            val palette = model.appearance.palette(systemDark())
            ui.waitUntil(5000) {
                ui.onAllNodesWithTag("scene-${palette.edition.id}-${palette.night}", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        writeFrame(name, sheet)
    }
    protected fun render(sheet: Boolean = false): Bitmap =
        ui.runOnIdle {
            val root = ui.activity.window.decorView
            val image = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(image)
            root.draw(canvas)
            if(sheet) {
                val window=android.view.inspector.WindowInspector.getGlobalWindowViews().last { it!=root }
                window.draw(canvas)
            }
            image
        }

    protected fun writeFrame(name: String, sheet: Boolean = false): Bitmap {
        val image = render(sheet)
        val file = File("build/reports/grove/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        return image
    }

    protected fun begin() {
        await("Get started")
        ui.onNodeWithText("Get started").performScrollTo().performClick()
        await("A fresh start")
    }
}

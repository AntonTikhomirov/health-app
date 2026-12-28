package com.tikhomirov.zdorovyak.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.tikhomirov.zdorovyak.MainActivity
import java.io.File

typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

fun AppRule.has(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
fun AppRule.await(text: String) = waitUntil(15_000) { has(text) }
fun AppRule.tab(name: String) { onNode(hasContentDescription("Вкладка $name"), useUnmergedTree = true).performClick(); waitForIdle() }
fun AppRule.desc(name: String) { onNode(hasContentDescription(name)).performSemanticsAction(SemanticsActions.OnClick); waitForIdle() }
fun AppRule.vertical() = onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
fun AppRule.scrollTo(text: String, substring: Boolean = false) =
    waitUntil(15_000) { runCatching { vertical().performScrollToNode(hasText(text, substring)) }.isSuccess }
fun AppRule.tap(text: String, substring: Boolean = false) {
    onAllNodesWithText(text, substring).onFirst().performSemanticsAction(SemanticsActions.OnClick); waitForIdle()
}

/** Снимок экрана в build/screens. captureToImage в Robolectric не работает, поэтому рисуем decorView сами (нужен GraphicsMode NATIVE). */
fun AppRule.shot(name: String) {
    waitForIdle()
    runOnUiThread {
        val v = activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

package com.menash.myself.feature.learning

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.feature.learning.ui.LearningSheets
import com.menash.myself.feature.learning.ui.learningViewModel

/**
 * The quick way in: YouTube's "share" → the app opens only the video sheet over YouTube, and closes when it is
 * saved or dismissed. The widget's plus opens it with no link, for a video typed in by hand.
 */
class ShareLessonActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val shared = sharedText(intent)
        setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ShareSheet(shared, onDone = ::finish)
                }
            }
        }
    }

    private fun sharedText(intent: Intent?): String? =
        intent?.takeIf { it.action == Intent.ACTION_SEND }?.let {
            listOfNotNull(it.getStringExtra(Intent.EXTRA_SUBJECT), it.getStringExtra(Intent.EXTRA_TEXT)).joinToString(" ")
        }
}

@Composable
private fun ShareSheet(shared: String?, onDone: () -> Unit) {
    val viewModel = learningViewModel()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.add(shared) }
    LaunchedEffect(ui.editor == null) {
        if (ui.editor != null) opened = true else if (opened) onDone()
    }
    LearningSheets(ui, viewModel)
}

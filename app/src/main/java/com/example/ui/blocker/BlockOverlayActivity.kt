package com.example.ui.blocker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.StillnessDatabase
import com.example.data.model.ThemeMode
import com.example.ui.components.BreathingCircle
import com.example.ui.theme.LoraFamily
import com.example.ui.theme.StillnessTheme
import kotlinx.coroutines.delay

class BlockOverlayActivity : ComponentActivity() {

    companion object {
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_REASON_TITLE = "extra_reason_title"
        const val EXTRA_REASON_DETAIL = "extra_reason_detail"

        fun launchPreview(context: Context) {
            val intent = Intent(context, BlockOverlayActivity::class.java).apply {
                putExtra(EXTRA_APP_NAME, "Social Media")
                putExtra(EXTRA_REASON_TITLE, "Daily Limit Reached")
                putExtra(EXTRA_REASON_DETAIL, "Preview of the mindful pause shield shown when a distraction is blocked.")
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { "Distraction App" }
        val reasonTitle = intent.getStringExtra(EXTRA_REASON_TITLE).orEmpty().ifBlank { "Reclaim Your Focus" }
        val reasonDetail = intent.getStringExtra(EXTRA_REASON_DETAIL).orEmpty().ifBlank {
            "Take a slow breath before deciding what truly deserves your attention."
        }
        val quote = rememberQuote()

        setContent {
            StillnessTheme(themeMode = ThemeMode.DARK) {
                BlockShieldScreen(
                    appName = appName,
                    reasonTitle = reasonTitle,
                    reasonDetail = reasonDetail,
                    quoteText = quote.first,
                    quoteAuthor = quote.second,
                    onGoHome = {
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun rememberQuote(): Pair<String, String> {
        val list = StillnessDatabase.defaultQuotes()
        val chosen = list.random()
        return chosen.text to chosen.author
    }
}

@Composable
private fun BlockShieldScreen(
    appName: String,
    reasonTitle: String,
    reasonDetail: String,
    quoteText: String,
    quoteAuthor: String,
    onGoHome: () -> Unit,
    onDismiss: () -> Unit
) {
    var breathSecondsLeft by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        while (breathSecondsLeft > 0) {
            delay(1000L)
            breathSecondsLeft--
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = reasonTitle,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = reasonDetail,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            BreathingCircle(
                label = if (breathSecondsLeft > 0) "Pause ${breathSecondsLeft}s" else "Clear mind"
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "“$quoteText”",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = LoraFamily,
                    fontStyle = FontStyle.Italic
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "— $quoteAuthor",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(36.dp))

            Button(
                onClick = onGoHome,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("shield_back_home_button")
            ) {
                Text("Return to Home Screen")
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = onDismiss,
                enabled = breathSecondsLeft == 0,
                modifier = Modifier.testTag("shield_dismiss_button")
            ) {
                Text(if (breathSecondsLeft > 0) "Mindful pause (${breathSecondsLeft}s)" else "Close shield")
            }
        }
    }
}

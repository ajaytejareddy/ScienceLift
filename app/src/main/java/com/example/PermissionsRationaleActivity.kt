package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PreferencesRepository
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.ScienceLiftTheme
import com.example.ui.theme.ThemeMode

/**
 * Required Health Connect privacy & permissions rationale screen launched by Android
 * when the user taps ScienceLift's privacy link inside Health Connect settings.
 */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { PreferencesRepository(applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)

            ScienceLiftTheme(themeMode = themeMode) {
                Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 600.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "ScienceLift & Health Connect",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "ScienceLift uses Android Health Connect to sync recovery and activity data from wearables like WHOOP, Pixel Watch (Fitbit), and Samsung Galaxy Watch (Samsung Health).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            RationaleItemCard(
                                icon = Icons.Default.NightsStay,
                                title = "Sleep, HRV, Resting HR, SpO2 & Respiratory Rate (Read)",
                                description = "Displayed on your Dashboard and shared with ScienceLift's AI Training Coach so progressive overload and deload recommendations account for your actual recovery."
                            )
                            RationaleItemCard(
                                icon = Icons.Default.Favorite,
                                title = "Steps & Active Calories (Read)",
                                description = "Shown alongside your weekly lifting volume to help balance daily activity with your strength or fat-loss goal."
                            )
                            RationaleItemCard(
                                icon = Icons.Default.FitnessCenter,
                                title = "Workouts (Read & Write)",
                                description = "Reads recent wearable workout activity and optionally writes your completed ScienceLift lifting sessions back to Health Connect so you never have to double-log."
                            )
                            RationaleItemCard(
                                icon = Icons.Default.Lock,
                                title = "Your Privacy & Control",
                                description = "Health Connect metrics are only read when you grant permission and are never sold or used for advertising. You can revoke any individual permission at any time in Android Health Connect settings."
                            )

                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { finish() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("health_rationale_close_button")
                            ) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RationaleItemCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    val ext = LocalScienceLiftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

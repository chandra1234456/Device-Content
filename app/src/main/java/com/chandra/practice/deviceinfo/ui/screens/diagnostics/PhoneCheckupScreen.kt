package com.chandra.practice.deviceinfo.ui.screens.diagnostics

import kotlinx.coroutines.launch
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chandra.practice.deviceinfo.data.model.DiagnosticResult
import com.chandra.practice.deviceinfo.data.model.DiagnosticTestId
import kotlinx.coroutines.delay

import com.chandra.practice.deviceinfo.data.model.DiagnosticTest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneCheckupScreen(
    tests: List<DiagnosticTest>,
    onRunAutoChecks: () -> Unit,
    onOpenTest: (DiagnosticTestId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isScanning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val animatedProgress by animateFloatAsState(targetValue = progress, label = "checkupProgress")

    fun startCheckup() {
        isScanning = true
        progress = 0f
    }

    LaunchedEffect(isScanning) {
        if (isScanning) {
            val stepCount = 10
            for (i in 1..stepCount) {
                delay(200)
                progress = i / stepCount.toFloat()
            }
            onRunAutoChecks()
            isScanning = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Used Phone Checkup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Filled.HealthAndSafety,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Buying or selling a used phone?",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Run the automatic checks in one tap, then tap any row below to test it by hand (touch, display, speaker, camera...). You get a pass/fail verdict you can share.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    if (isScanning) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Checking hardware...", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Button(
                            onClick = { startCheckup() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Run Full Checkup Now")
                        }
                    }
                }
            }

            VerdictCard(tests)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Checklist (tap a row to test)",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp),
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tests) { test ->
                    val id = test.id
                    val result = test.result
                    Card(modifier = Modifier.fillMaxWidth(), onClick = { onOpenTest(id) }) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(id.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp).fillMaxWidth(0.04f))
                            Text(
                                text = id.title,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            when (result) {
                                DiagnosticResult.PASS -> Icon(Icons.Filled.CheckCircle, contentDescription = "Pass", tint = MaterialTheme.colorScheme.primary)
                                DiagnosticResult.FAIL -> Icon(Icons.Filled.Error, contentDescription = "Fail", tint = MaterialTheme.colorScheme.error)
                                DiagnosticResult.NOT_TESTED -> Icon(Icons.Filled.HourglassTop, contentDescription = "Not Tested", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerdictCard(tests: List<DiagnosticTest>) {
    val passed = tests.count { it.result == DiagnosticResult.PASS }
    val failed = tests.filter { it.result == DiagnosticResult.FAIL }
    val untested = tests.count { it.result == DiagnosticResult.NOT_TESTED }
    val (headline, container) = when {
        failed.isNotEmpty() -> "${failed.size} problem${if (failed.size > 1) "s" else ""} found" to MaterialTheme.colorScheme.errorContainer
        untested == 0 -> "All ${tests.size} checks passed" to MaterialTheme.colorScheme.primaryContainer
        else -> "$untested of ${tests.size} checks still to do" to MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Card(modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(16.dp)) {
            Text(headline, style = MaterialTheme.typography.titleMedium)
            Text(
                "$passed passed · ${failed.size} failed · $untested not tested",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    runCatching {
                        com.chandra.practice.deviceinfo.data.export.ReportSharer.shareCheckupImage(
                            context, context.getString(com.chandra.practice.deviceinfo.R.string.app_name), headline, tests,
                        )
                    }.onFailure { android.widget.Toast.makeText(context, "Couldn't create the image", android.widget.Toast.LENGTH_SHORT).show() }
                }
            }) { Text("Share as image") }
            androidx.compose.material3.OutlinedButton(onClick = {
                val body = buildString {
                    append("Phone checkup: $headline\n")
                    tests.forEach { append("- ${it.id.title}: ${when (it.result) {
                        DiagnosticResult.PASS -> "Pass"
                        DiagnosticResult.FAIL -> "FAIL"
                        DiagnosticResult.NOT_TESTED -> "Not tested"
                    }}\n") }
                    append("\nMade with Device Info")
                }
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, body) }
                context.startActivity(Intent.createChooser(send, "Share checkup result"))
            }) { Text("Share as text") }
            }
        }
    }
}

package com.codepotro.borno.kiebord.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codepotro.borno.feature.ime.translator.MlKitTranslationEngine
import com.codepotro.borno.feature.ime.translator.TranslationLanguageCatalog

@Composable
fun TranslatorSettingsScreen(
    onBack: () -> Unit
) {
    val engine = remember { MlKitTranslationEngine() }
    var downloadedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busyTag by remember { mutableStateOf<String?>(null) }
    var wifiOnly by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf("Checking downloaded language models…") }

    fun refreshModels() {
        engine.getDownloadedLanguageModels()
            .addOnSuccessListener { models ->
                downloadedTags = models.map { it.language }.toSet()
                statusMessage = "Downloaded models: ${downloadedTags.size}"
            }
            .addOnFailureListener { error ->
                statusMessage = error.localizedMessage ?: "Could not read downloaded models."
            }
    }

    LaunchedEffect(Unit) { refreshModels() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Live Translator", style = MaterialTheme.typography.headlineSmall)
        Text(
            "On-device translation powered by Google ML Kit. Language models are downloaded only when you request them or start a translation.",
            style = MaterialTheme.typography.bodyMedium
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Model download settings", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
                    Text("Download over Wi-Fi only")
                }
                Text(
                    "A language model may use around 30 MB. Wi-Fi-only is recommended to reduce mobile data use.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Text(statusMessage, style = MaterialTheme.typography.bodySmall)
        Button(onClick = { refreshModels() }, enabled = busyTag == null) {
            Text("Refresh model status")
        }

        TranslationLanguageCatalog.supported.forEach { language ->
            val isDownloaded = language.tag in downloadedTags
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(language.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            language.tag + if (isDownloaded) " • Downloaded" else " • Not downloaded",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (isDownloaded) {
                        OutlinedButton(
                            onClick = {
                                busyTag = language.tag
                                engine.deleteLanguageModel(language.tag)
                                    .addOnSuccessListener {
                                        downloadedTags = downloadedTags - language.tag
                                        statusMessage = "${language.displayName} model deleted."
                                        busyTag = null
                                    }
                                    .addOnFailureListener { error ->
                                        statusMessage = error.localizedMessage ?: "Model deletion failed."
                                        busyTag = null
                                    }
                            },
                            enabled = busyTag == null
                        ) {
                            Text(if (busyTag == language.tag) "Please wait…" else "Delete")
                        }
                    } else {
                        Button(
                            onClick = {
                                busyTag = language.tag
                                engine.downloadLanguageModel(language.tag, wifiOnly)
                                    .addOnSuccessListener {
                                        downloadedTags = downloadedTags + language.tag
                                        statusMessage = "${language.displayName} model downloaded."
                                        busyTag = null
                                    }
                                    .addOnFailureListener { error ->
                                        statusMessage = error.localizedMessage ?: "Model download failed."
                                        busyTag = null
                                    }
                            },
                            enabled = busyTag == null
                        ) {
                            Text(if (busyTag == language.tag) "Downloading…" else "Download")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Back")
        }
    }
}

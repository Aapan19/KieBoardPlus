package com.codepotro.borno.feature.ime.ui.translator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codepotro.borno.feature.ime.translator.MlKitTranslationEngine
import com.codepotro.borno.feature.ime.translator.TranslationLanguage
import com.codepotro.borno.feature.ime.translator.TranslationLanguageCatalog

@Composable
fun TranslatorPanelView(
    height: Dp,
    onClose: () -> Unit,
    onInsertText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val engine = remember { MlKitTranslationEngine() }
    var sourceTag by remember { mutableStateOf("en") }
    var targetTag by remember { mutableStateOf("bn") }
    var inputText by remember { mutableStateOf("") }
    var translatedText by remember { mutableStateOf("") }
    var isTranslating by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Enter text to translate. Models download when needed.") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .height(height)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close translator")
            OutlinedButton(onClick = onClose) { Text("Close") }
            Spacer(Modifier.weight(1f))
            Text("Live Translator", style = MaterialTheme.typography.titleMedium)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LanguagePicker(
                label = "From",
                selectedTag = sourceTag,
                onSelected = { sourceTag = it }
            )
            Icon(
                imageVector = Icons.Outlined.SwapHoriz,
                contentDescription = "Swap languages",
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            LanguagePicker(
                label = "To",
                selectedTag = targetTag,
                onSelected = { targetTag = it }
            )
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Text to translate") },
            minLines = 2,
            maxLines = 4
        )

        Button(
            onClick = {
                isTranslating = true
                translatedText = ""
                status = "Translating… language model may need to download."
                engine.translate(inputText.trim(), sourceTag, targetTag)
                    .addOnSuccessListener { result ->
                        translatedText = result
                        status = "Translation complete."
                        isTranslating = false
                    }
                    .addOnFailureListener { error ->
                        status = error.localizedMessage ?: "Translation failed. Check model download and connection."
                        isTranslating = false
                    }
            },
            enabled = inputText.isNotBlank() && !isTranslating && sourceTag != targetTag,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isTranslating) "Translating…" else "Translate")
        }

        Text(status, style = MaterialTheme.typography.bodySmall)

        if (translatedText.isNotBlank()) {
            OutlinedTextField(
                value = translatedText,
                onValueChange = { translatedText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Translation") },
                minLines = 2,
                maxLines = 4,
                readOnly = false
            )
            Button(
                onClick = { onInsertText(translatedText) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Insert into text field")
            }
        }
    }
}

@Composable
private fun LanguagePicker(
    label: String,
    selectedTag: String,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = TranslationLanguageCatalog.find(selectedTag)
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        OutlinedButton(onClick = { expanded = true }) {
            Text(selected?.displayName ?: selectedTag)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TranslationLanguageCatalog.supported.forEach { language: TranslationLanguage ->
                DropdownMenuItem(
                    text = { Text(language.displayName) },
                    onClick = {
                        onSelected(language.tag)
                        expanded = false
                    }
                )
            }
        }
    }
}

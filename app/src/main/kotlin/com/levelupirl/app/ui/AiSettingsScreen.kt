package com.levelupirl.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.levelupirl.app.container
import com.levelupirl.data.coach.AiException
import com.levelupirl.data.coach.AiProvider
import com.levelupirl.data.coach.LlmClients
import com.levelupirl.designsystem.LevelUpColors
import com.levelupirl.designsystem.PixelButton
import com.levelupirl.designsystem.PixelChoiceRow
import com.levelupirl.designsystem.PixelPanel
import com.levelupirl.designsystem.PixelTextField
import com.levelupirl.designsystem.TitleBanner
import kotlinx.coroutines.launch

/**
 * Bring your own key. The key is encrypted with the Android Keystore, never shown again
 * after saving, never logged and never included in backups.
 */
@Composable
fun AiSettingsScreen(onBack: () -> Unit) {
    val container = LocalContext.current.container
    fun savedModel(p: AiProvider?) = container.settings.current().let { if (p != null && it.aiProvider == p.name) it.aiModel else "" }
    var provider by rememberSaveable {
        mutableStateOf(container.settings.current().aiProvider?.let { n -> AiProvider.entries.firstOrNull { it.name == n } })
    }
    var model by rememberSaveable { mutableStateOf(savedModel(provider)) }
    var key by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    // Reading a key means decrypting it, so only when the provider or the key changes.
    var keyChanges by remember { mutableIntStateOf(0) }
    val hasKey = remember(provider, keyChanges) { provider?.let { container.apiKeys.get(it) != null } ?: false }

    ScreenColumn {
        TitleBanner("AI settings", Modifier.fillMaxWidth())
        PixelPanel(Modifier.fillMaxWidth()) {
            InkText("The coach and the lesson library work without AI. With your own API key, the coach can write lessons made for you.")
            InkText(
                "Your key is encrypted on this phone and only sent to the provider you choose. What a lesson request contains is shown before you send it.",
                faded = true,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        PixelPanel(Modifier.fillMaxWidth()) {
            Text("Provider", style = MaterialTheme.typography.titleMedium, color = LevelUpColors.Ink)
            PixelChoiceRow(listOf<AiProvider?>(null) + AiProvider.entries, provider, { it?.label ?: "Off" }, {
                // A model name or half-typed key belongs to one provider only.
                if (it != provider) { provider = it; model = savedModel(it); key = "" }
                status = null
            })
            provider?.let { p ->
                PixelTextField(
                    model,
                    { model = it.take(80) },
                    "Model (blank = ${p.defaultModel})",
                    Modifier.padding(top = 8.dp),
                )
                PixelTextField(
                    key,
                    { key = it.trim().take(300) },
                    if (hasKey) "API key (saved, type to replace)" else "API key (${p.keyHint})",
                    Modifier.padding(top = 8.dp),
                    secret = true,
                )
            }
        }
        status?.let { PixelPanel(Modifier.fillMaxWidth()) { InkText(it) } }
        PixelButton("Save", onClick = {
            container.settings.update { it.copy(aiProvider = provider?.name, aiModel = model) }
            provider?.let { p -> if (key.isNotBlank()) container.apiKeys.set(p, key) }
            key = ""
            keyChanges++
            status = if (provider == null) "AI is off." else "Saved."
        }, modifier = Modifier.fillMaxWidth())
        provider?.let { p ->
            PixelButton("Test connection", onClick = {
                val k = key.ifBlank { container.apiKeys.get(p) }
                if (k.isNullOrBlank()) { status = "Enter an API key first."; return@PixelButton }
                status = "Testing…"
                container.appScope.launch {
                    status = try {
                        LlmClients.create(p, k, model).complete("Reply with one short friendly sentence.", "Say hello to a new adventurer.")
                        "It works! The coach can write lessons now (remember to Save)."
                    } catch (e: AiException) {
                        e.message
                    } catch (e: Exception) {
                        "Couldn't connect: ${e.message?.take(120)}"
                    }
                }
            }, modifier = Modifier.fillMaxWidth())
            if (hasKey) PixelButton("Remove saved key", onClick = { container.apiKeys.clear(p); keyChanges++; status = "Key removed." }, modifier = Modifier.fillMaxWidth())
        }
        PixelButton("Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

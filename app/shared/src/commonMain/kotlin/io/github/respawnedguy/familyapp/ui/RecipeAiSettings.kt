package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.data.AiProvider
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.recipe_ai_claude
import io.github.respawnedguy.familyapp.resources.recipe_ai_enable
import io.github.respawnedguy.familyapp.resources.recipe_ai_explain
import io.github.respawnedguy.familyapp.resources.recipe_ai_gemini
import io.github.respawnedguy.familyapp.resources.recipe_ai_key
import io.github.respawnedguy.familyapp.resources.recipe_ai_off
import io.github.respawnedguy.familyapp.resources.recipe_ai_on
import io.github.respawnedguy.familyapp.resources.recipe_ai_unknown
import org.jetbrains.compose.resources.stringResource

/**
 * Optional cloud AI for recipes (ADR 0007, 0008). Off without a key; the key's prefix says whether it
 * is Gemini (free, reads the video) or Claude. Says plainly what leaves the phone: only the public
 * text and video of a shared post, never family data. The key is shown masked once saved.
 */
@Composable
internal fun RecipeAiSettings(savedKey: String?, model: AppModel) {
    val c = LocalFamilyColors.current
    var key by remember { mutableStateOf("") }
    Text(stringResource(Res.string.recipe_ai_explain), fontSize = 12.sp, color = c.textTertiary)
    if (savedKey != null) {
        val provider = when (AiProvider.ofKey(savedKey)) {
            AiProvider.GEMINI -> Res.string.recipe_ai_gemini
            AiProvider.CLAUDE -> Res.string.recipe_ai_claude
            null -> Res.string.recipe_ai_unknown
        }
        Text(
            stringResource(Res.string.recipe_ai_on, stringResource(provider), savedKey.takeLast(KEY_TAIL)),
            fontSize = 15.sp, color = c.text,
        )
        OutlinedButton(onClick = { model.setRecipeAiKey(null) }) { Text(stringResource(Res.string.recipe_ai_off)) }
    } else {
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text(stringResource(Res.string.recipe_ai_key)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        when {
            key.isEmpty() -> Unit
            AiProvider.ofKey(key) == null ->
                Text(stringResource(Res.string.recipe_ai_unknown), fontSize = 12.sp, color = c.textTertiary)
            else -> Button(onClick = { model.setRecipeAiKey(key); key = "" }) {
                Text(stringResource(Res.string.recipe_ai_enable))
            }
        }
    }
}

/** How much of the saved API key the settings show, so the person recognises it. */
private const val KEY_TAIL = 4

package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "−" or "+" beside a number. No inner padding: Material's 24 dp per side left the sign only 8 dp,
 * and at 200 % font size it was cut off. Grows with the font size.
 */
@Composable
internal fun StepButton(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .semantics { contentDescription = label },
        contentPadding = PaddingValues(0.dp),
    ) { Text(sign, fontSize = 20.sp) }
}

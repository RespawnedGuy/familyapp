package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton

/*
 * Material's buttons on the Fibonacci grid (Nils, 31.12.2026). Material itself is 40 dp high with
 * 24 dp at the sides; here it is 55 and 21. Use these instead of the ones from material3. They have no
 * "enabled" on purpose: a button that cannot be used is left out (Nils, 31.12.2026).
 */

private val ButtonPadding = PaddingValues(horizontal = 21.dp, vertical = 8.dp)
private val TextButtonPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = MaterialButton(
    onClick, modifier.defaultMinSize(minHeight = 55.dp),
    contentPadding = ButtonPadding, content = content,
)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonPadding,
    content: @Composable RowScope.() -> Unit,
) = MaterialOutlinedButton(
    onClick, modifier.defaultMinSize(minHeight = 55.dp),
    contentPadding = contentPadding, content = content,
)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = MaterialTextButton(onClick, modifier, contentPadding = TextButtonPadding, content = content)

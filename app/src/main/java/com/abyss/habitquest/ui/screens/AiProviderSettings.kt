package com.abyss.habitquest.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.api.AiProvider
import com.abyss.habitquest.ui.components.GlassCard
import com.abyss.habitquest.ui.theme.DarkSurface
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor
import com.abyss.habitquest.ui.theme.TertiaryColor
import com.abyss.habitquest.ui.viewmodel.AiProviderState
import com.abyss.habitquest.ui.viewmodel.ConnectionTestState
import com.abyss.habitquest.ui.viewmodel.HabitViewModel

private val SuccessGreen = Color(0xFF4CAF50)

/** Profile section where the user picks which AI powers the coach and manages API keys. */
@Composable
fun AiProviderSettings(viewModel: HabitViewModel) {
    val config by viewModel.aiConfig.collectAsState()
    val testState by viewModel.connectionTest.collectAsState()
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Psychology, contentDescription = null, tint = SecondaryColor)
            Text("AI Coach Provider", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Text(
            text = "Choose which AI writes your suggestions, reports and tips. Keys are stored only on this device and sent only to the provider you pick.",
            fontSize = 11.sp,
            color = Color.Gray,
            lineHeight = 15.sp
        )

        // Current status
        GlassCard(modifier = Modifier.fillMaxWidth(), containerColor = DarkSurface.copy(alpha = 0.6f)) {
            val active = config.activeState
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (active != null) SuccessGreen else Color.Gray)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (active != null) "Active: ${active.provider.displayName}" else "Active: Offline coach",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = active?.let { "Model: ${it.model}" }
                            ?: "Works without internet, using your own data. Add a key below for live AI.",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }
        }

        // Offline option
        ProviderRowShell(
            selected = config.active == null,
            onSelect = { viewModel.setActiveProvider(null) },
            title = "Offline coach",
            subtitle = "No key needed · free · private",
            expanded = false,
            onToggleExpand = null
        )

        config.providers.forEach { state ->
            val isExpanded = expanded == state.provider.name
            ProviderRowShell(
                selected = config.active == state.provider,
                onSelect = if (state.hasKey) ({ viewModel.setActiveProvider(state.provider) }) else null,
                title = state.provider.displayName,
                subtitle = if (state.hasKey) "Key saved · ${state.model}" else "Not set up",
                expanded = isExpanded,
                onToggleExpand = {
                    expanded = if (isExpanded) null else state.provider.name
                    viewModel.resetConnectionTest()
                }
            ) {
                ProviderEditor(
                    state = state,
                    initialKey = viewModel.getProviderKey(state.provider),
                    testState = testState,
                    onTest = { key, model -> viewModel.testConnection(state.provider, key, model) },
                    onSave = { key, model ->
                        viewModel.saveProvider(state.provider, key, model)
                        expanded = null
                    },
                    onRemove = {
                        viewModel.removeProviderKey(state.provider)
                        expanded = null
                    }
                )
            }
        }
    }
}

@Composable
private fun ProviderRowShell(
    selected: Boolean,
    onSelect: (() -> Unit)?,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggleExpand: (() -> Unit)?,
    content: @Composable () -> Unit = {}
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) PrimaryColor.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.03f))
            .border(1.dp, if (selected) PrimaryColor.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = onToggleExpand != null || onSelect != null) {
                    (onToggleExpand ?: onSelect)?.invoke()
                }
                .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                enabled = onSelect != null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = SecondaryColor,
                    unselectedColor = Color.Gray,
                    disabledUnselectedColor = Color.Gray.copy(alpha = 0.4f)
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(subtitle, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onToggleExpand != null) {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.Key,
                    contentDescription = if (expanded) "Close" else "Set up API key",
                    tint = Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) { content() }
        }
    }
}

@Composable
private fun ProviderEditor(
    state: AiProviderState,
    initialKey: String,
    testState: ConnectionTestState,
    onTest: (String, String) -> Unit,
    onSave: (String, String) -> Unit,
    onRemove: () -> Unit
) {
    val provider = state.provider
    var key by remember(provider) { mutableStateOf(initialKey) }
    var model by remember(provider) { mutableStateOf(state.model) }
    var showKey by remember(provider) { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PrimaryColor,
        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text("${provider.shortName} API key") },
            placeholder = { Text(provider.keyHint) },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showKey) "Hide key" else "Show key"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors
        )

        OutlinedTextField(
            value = model,
            onValueChange = { model = it.trim() },
            label = { Text("Model") },
            placeholder = { Text(provider.defaultModel) },
            singleLine = true,
            supportingText = {
                Text(
                    if (model == provider.defaultModel || model.isBlank()) "Default model"
                    else "Default: ${provider.defaultModel}",
                    fontSize = 10.sp
                )
            },
            trailingIcon = if (model != provider.defaultModel) {
                {
                    IconButton(onClick = { model = provider.defaultModel }) {
                        Icon(Icons.Default.Restore, contentDescription = "Use default model")
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors
        )

        Text(
            text = "Get a ${provider.shortName} key ↗",
            color = SecondaryColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { uriHandler.openUri(provider.keyPageUrl) }
        )

        // Connection test result for this provider
        when (testState) {
            is ConnectionTestState.Testing -> if (testState.provider == provider) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = SecondaryColor)
                    Text("Testing connection...", fontSize = 12.sp, color = Color.LightGray)
                }
            }
            is ConnectionTestState.Success -> if (testState.provider == provider) {
                StatusLine(Icons.Default.CheckCircle, SuccessGreen, "Connected. ${provider.shortName} replied: \"${testState.reply}\"")
            }
            is ConnectionTestState.Failed -> if (testState.provider == provider) {
                StatusLine(Icons.Default.Error, TertiaryColor, testState.message)
            }
            ConnectionTestState.Idle -> Unit
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onTest(key, model) },
                enabled = key.isNotBlank() && !(testState is ConnectionTestState.Testing),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Test", fontSize = 12.sp, color = Color.White) }
            Button(
                onClick = { onSave(key, model) },
                enabled = key.isNotBlank(),
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
            ) { Text("Save & use", fontSize = 12.sp) }
        }

        if (state.hasKey) {
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = TertiaryColor, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remove key", color = TertiaryColor, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StatusLine(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, fontSize = 12.sp, color = tint, lineHeight = 16.sp)
    }
}

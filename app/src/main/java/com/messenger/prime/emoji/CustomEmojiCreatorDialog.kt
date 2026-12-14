package com.messenger.prime.emoji

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomEmojiCreatorDialog(
    textPrimary: Color,
    textSecondary: Color,
    searchBg: Color,
    brandAccent: Color,
    onDismiss: () -> Unit,
    onCreated: (CustomEmojiItem) -> Unit
) {
    val context = LocalContext.current
    var emojiInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var keywordsInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickSuggestions = remember {
        listOf(
            "🫠", "🥹", "🫡", "🫨", "🫣", "🫰", "🫶", "❤️‍🔥",
            "🦄", "🦊", "🐉", "👾", "🤖", "👻", "💎", "🪄",
            "🚀", "🌌", "⚡", "🔥", "💯", "🎉", "🏆", "👑"
        )
    }

    val isValidEmoji = remember(emojiInput) {
        CustomEmojiManager.isValidSingleEmoji(emojiInput)
    }

    PrimeComposeBlurDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Добавить свой эмодзи",
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = textPrimary)
            )
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Preview + Emoji input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(searchBg)
                            .border(
                                width = 1.dp,
                                color = if (isValidEmoji) brandAccent else textSecondary.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (emojiInput.isNotBlank()) emojiInput.trim() else "😀",
                            style = TextStyle(
                                fontSize = 28.sp,
                                color = if (emojiInput.isNotBlank()) textPrimary else textSecondary.copy(alpha = 0.35f)
                            ),
                            textAlign = TextAlign.Center
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(searchBg)
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        if (emojiInput.isEmpty()) {
                            Text(
                                text = "Вставьте 1 смайлик с клавиатуры",
                                style = TextStyle(fontSize = 13.sp, color = textSecondary)
                            )
                        }
                        BasicTextField(
                            value = emojiInput,
                            onValueChange = {
                                emojiInput = it
                                errorText = null
                            },
                            textStyle = TextStyle(fontSize = 18.sp, color = textPrimary),
                            singleLine = true,
                            cursorBrush = SolidColor(brandAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = TextStyle(fontSize = 12.sp, color = Color(0xFFEF4444))
                    )
                }

                Text(
                    text = "Или выберите из коллекции",
                    style = TextStyle(fontSize = 12.sp, color = textSecondary)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSuggestions.forEach { suggestion ->
                        val selected = emojiInput.trim() == suggestion
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) brandAccent.copy(alpha = 0.18f) else searchBg)
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) brandAccent else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    emojiInput = suggestion
                                    errorText = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suggestion,
                                style = TextStyle(fontSize = 20.sp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Name & Keywords
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(searchBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (nameInput.isEmpty()) {
                        Text(
                            text = "Название (необязательно)",
                            style = TextStyle(fontSize = 13.sp, color = textSecondary)
                        )
                    }
                    BasicTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 24) nameInput = it },
                        textStyle = TextStyle(fontSize = 13.sp, color = textPrimary),
                        singleLine = true,
                        cursorBrush = SolidColor(brandAccent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(searchBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (keywordsInput.isEmpty()) {
                        Text(
                            text = "Ключевые слова для поиска (необязательно)",
                            style = TextStyle(fontSize = 13.sp, color = textSecondary)
                        )
                    }
                    BasicTextField(
                        value = keywordsInput,
                        onValueChange = { if (it.length <= 48) keywordsInput = it },
                        textStyle = TextStyle(fontSize = 13.sp, color = textPrimary),
                        singleLine = true,
                        cursorBrush = SolidColor(brandAccent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        actions = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                border = BorderStroke(1.dp, textSecondary.copy(alpha = 0.25f))
            ) {
                Text("Отмена", fontWeight = FontWeight.Medium)
            }
            Button(
                onClick = {
                    val created = CustomEmojiManager.addCustomEmoji(
                        context = context,
                        emojiInput = emojiInput,
                        name = nameInput,
                        keywordsRaw = keywordsInput
                    )
                    if (created != null) {
                        onCreated(created)
                    } else {
                        errorText = "Введите или выберите один смайлик (эмодзи)"
                    }
                },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brandAccent,
                    contentColor = Color.White
                )
            ) {
                Text("Добавить", fontWeight = FontWeight.Medium)
            }
        }
    )
}

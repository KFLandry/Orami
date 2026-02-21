package com.orami.ui

import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.orami.domain.model.ConversationState

@Composable
fun MainScreen(
    viewModel: ConversationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Zone état
            StateIndicator(state = uiState.state)

            // Zone texte
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Texte partiel (pendant écoute)
                if (uiState.partialText.isNotBlank()) {
                    Text(
                        text = uiState.partialText,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Dernière réponse bot
                if (uiState.lastBotResponse.isNotBlank()) {
                    Text(
                        text = uiState.lastBotResponse,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Message d'erreur
                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Invite quand idle et rien à afficher
                if (uiState.state == ConversationState.IDLE
                    && uiState.partialText.isBlank()
                    && uiState.lastBotResponse.isBlank()
                    && uiState.errorMessage == null
                ) {
                    Text(
                        text = "Appuyez sur le micro et dites\noù vous voulez aller",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Bouton micro
            MicButton(
                isListening = uiState.state == ConversationState.LISTENING,
                onClick = {
                    Log.d("OramiUI", "MicButton clicked, state=${uiState.state}")
                    viewModel.onMicClick()
                }
            )
        }
    }
}

@Composable
private fun StateIndicator(state: ConversationState) {
    val label = when (state) {
        ConversationState.IDLE -> "Prêt"
        ConversationState.LISTENING -> "Écoute…"
        ConversationState.EXTRACTING -> "Analyse…"
        ConversationState.SEARCHING -> "Recherche…"
        ConversationState.PROPOSING -> "Réponse…"
        ConversationState.NAVIGATING -> "Navigation"
        ConversationState.CLARIFYING -> "Clarification…"
        ConversationState.REFINING -> "Affinage…"
        ConversationState.ERROR -> "Erreur"
    }

    val color by animateColorAsState(
        targetValue = when (state) {
            ConversationState.LISTENING -> Color(0xFF4CAF50)
            ConversationState.ERROR -> MaterialTheme.colorScheme.error
            ConversationState.PROPOSING -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "stateColor"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = color
        )
    }
}

@Composable
private fun MicButton(
    isListening: Boolean,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.15f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micScale"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isListening) Color(0xFFF44336) else MaterialTheme.colorScheme.primary,
        label = "micColor"
    )

    Box(
        modifier = Modifier.padding(bottom = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        // Halo animé quand écoute
        if (isListening) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .scale(scale * 1.3f)
                    .background(
                        color = containerColor.copy(alpha = 0.2f),
                        shape = CircleShape
                    )
            )
        }

        FloatingActionButton(
            onClick = onClick,
            modifier = Modifier
                .size(72.dp)
                .scale(scale),
            containerColor = containerColor,
            shape = CircleShape
        ) {
            Icon(
                imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                contentDescription = if (isListening) "Arrêter" else "Parler",
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}


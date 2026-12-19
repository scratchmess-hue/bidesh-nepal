package np.org.bidesh.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import np.org.bidesh.ui.theme.BideshColors

@Composable
fun BoardingPassStepCard(
    stepIndex: Int,
    titleNp: String,
    isCompleted: Boolean,
    onToggle: (Boolean) -> Unit,
    onSpeak: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val stampScale by animateFloatAsState(
        targetValue = if (isCompleted) 1f else 0.7f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "stampScale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) BideshColors.EmeraldVerified else BideshColors.BrushedGold.copy(alpha = 0.45f)
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) BideshColors.EmeraldVerified.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isCompleted,
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle(checked)
                },
                colors = CheckboxDefaults.colors(checkedColor = BideshColors.EmeraldVerified)
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "चरण ${stepIndex + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = BideshColors.PassportMaroon
                )
                Text(
                    text = titleNp,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            if (isCompleted) {
                Surface(
                    modifier = Modifier
                        .scale(stampScale)
                        .rotate(-8f),
                    color = BideshColors.EmeraldVerified.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, BideshColors.EmeraldVerified),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "पूरा भयो ✓",
                        color = BideshColors.EmeraldVerified,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else if (onSpeak != null) {
                Surface(
                    onClick = onSpeak,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "सुन्नुहोस्",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.components.FmSculptedButton
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette

data class OnboardingStep(
    val title: String,
    val description: String,
    val icon: ImageVector
)

@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val steps = listOf(
        OnboardingStep(
            title = "أهلاً بك في المستقبل",
            description = "اكتب رسائلك وأفكارك بصوتك أو كتابتك، واحتفظ بها في خزنة آمنة ومشفرة.",
            icon = FmIcons.Home
        ),
        OnboardingStep(
            title = "مزامنة سحابية آمنة",
            description = "اربط حسابك واحتفظ بنسخة احتياطية من رسائلك وذكرياتك في كل مكان.",
            icon = FmIcons.CloudUpload
        ),
        OnboardingStep(
            title = "تخصيص كامل للمظهر",
            description = "اختر ألوانك المفضلة، الخطوط، وتجربة تصفح هادئة وفاخرة.",
            icon = FmIcons.Theme
        )
    )

    var currentStepIndex by rememberSaveable { mutableStateOf(0) }
    val step = steps[currentStepIndex]

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundPrimary)
            .padding(FmSpacing.ScreenHorizontal),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .border(1.5.dp, palette.accentPrimary.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = step.icon,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = step.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = step.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.indices.forEach { index ->
                    val active = index == currentStepIndex
                    Box(
                        modifier = Modifier
                            .size(if (active) 24.dp else 8.dp, 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) palette.accentPrimary else palette.divider)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            FmSculptedButton(
                text = if (currentStepIndex < steps.size - 1) "التالي" else "ابدأ الاستخدام",
                icon = FmIcons.Forward,
                onClick = {
                    if (currentStepIndex < steps.size - 1) {
                        currentStepIndex++
                    } else {
                        onFinishOnboarding()
                    }
                },
                testTag = "onboarding_next_button"
            )
        }
    }
}

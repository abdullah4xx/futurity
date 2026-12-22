package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.ui.components.FmSculptedButton
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette

/**
 * Clean login & authentication screen matching the exact flat black & gold typography aesthetic.
 */
@Composable
fun AuthScreen(
    onLoginSuccess: (username: String, password: String) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean = false,
    externalError: String? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val signupUrl = "https://futurity.abdullah684u.workers.dev/"

    val openSignupUrl: () -> Unit = {
        try {
            uriHandler.openUri(signupUrl)
        } catch (_: Exception) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(signupUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val displayedError = localError ?: when (externalError) {
        "EMPTY" -> if (language == com.example.core.localization.AppLanguage.AR) "يرجى إدخال جميع البيانات المطلوبة" else "Please enter all required fields"
        "INVALID" -> if (language == com.example.core.localization.AppLanguage.AR) "اسم المستخدم أو كلمة المرور غير صحيحة" else "Invalid username or password"
        else -> externalError
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundPrimary)
            .padding(FmSpacing.ScreenHorizontal),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp),
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = FmIcons.Back,
                        contentDescription = strings.back,
                        tint = palette.accentLight
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = if (language == com.example.core.localization.AppLanguage.AR) "تسجيل الدخول" else "Sign In",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )

            Text(
                text = if (language == com.example.core.localization.AppLanguage.AR) "أدخل اسم المستخدم وكلمة المرور للمتابعة" else "Enter your username and password to continue",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Spacer(Modifier.height(16.dp))

            // Username input
            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    localError = null
                },
                label = {
                    Text(if (language == com.example.core.localization.AppLanguage.AR) "اسم المستخدم" else "Username")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(FmRadius.Input),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accentPrimary,
                    unfocusedBorderColor = palette.divider,
                    focusedLabelColor = palette.accentLight,
                    unfocusedLabelColor = palette.textSecondary,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accentPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_username_input")
            )

            // Password input
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    localError = null
                },
                label = {
                    Text(if (language == com.example.core.localization.AppLanguage.AR) "كلمة المرور" else "Password")
                },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                shape = RoundedCornerShape(FmRadius.Input),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accentPrimary,
                    unfocusedBorderColor = palette.divider,
                    focusedLabelColor = palette.accentLight,
                    unfocusedLabelColor = palette.textSecondary,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accentPrimary
                ),
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) FmIcons.VisibilityOff else FmIcons.Visibility,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_password_input")
            )

            if (displayedError != null) {
                Text(
                    text = displayedError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(8.dp))

            val btnInteractionSource = remember { MutableInteractionSource() }
            val circleInteractionSource = remember { MutableInteractionSource() }
            val btnPressed by btnInteractionSource.collectIsPressedAsState()
            val circlePressed by circleInteractionSource.collectIsPressedAsState()

            val btnScale by animateFloatAsState(
                targetValue = if (btnPressed && !isLoading) 0.985f else 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                label = "auth_btn_scale"
            )
            val circleScale by animateFloatAsState(
                targetValue = if (circlePressed) 0.92f else 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                label = "auth_circle_scale"
            )

            val pillBgColor = if (palette.isLight) Color(0xFFFAF7F0) else Color(0xFF0A0805)
            val circleBgColor = if (palette.isLight) Color(0xFFF3EDE0) else Color(0xFF14110B)

            // Integrated Pill Capsule: Login button + Circular end-cap linking to Worker website
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(FmRadius.Pill))
                    .background(pillBgColor)
                    .border(
                        width = 1.dp,
                        color = palette.accentPrimary.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(FmRadius.Pill)
                    )
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Main Login Action Area inside the Pill
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = btnScale
                            scaleY = btnScale
                        }
                        .clip(RoundedCornerShape(FmRadius.Pill))
                        .clickable(
                            interactionSource = btnInteractionSource,
                            indication = ripple(color = palette.accentPrimary),
                            enabled = !isLoading
                        ) {
                            val cleanUsername = username.trim()
                            if (cleanUsername.isEmpty()) {
                                localError = if (language == com.example.core.localization.AppLanguage.AR) "يرجى إدخال اسم المستخدم" else "Please enter your username"
                            } else if (password.isEmpty()) {
                                localError = if (language == com.example.core.localization.AppLanguage.AR) "يرجى إدخال كلمة المرور" else "Please enter your password"
                            } else {
                                onLoginSuccess(cleanUsername, password)
                            }
                        }
                        .testTag("auth_submit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = FmIcons.Check,
                            contentDescription = null,
                            tint = palette.accentLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isLoading) {
                                if (language == com.example.core.localization.AppLanguage.AR) "جاري التحقق..." else "Verifying..."
                            } else {
                                if (language == com.example.core.localization.AppLanguage.AR) "دخول" else "Sign In"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accentLight
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))

                // Integrated Circular Cap for Web Worker Account Creation
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .graphicsLayer {
                            scaleX = circleScale
                            scaleY = circleScale
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    palette.accentPrimary.copy(alpha = 0.32f),
                                    circleBgColor
                                )
                            )
                        )
                        .border(1.2.dp, palette.accentPrimary, CircleShape)
                        .clickable(
                            interactionSource = circleInteractionSource,
                            indication = ripple(color = palette.accentLight)
                        ) {
                            openSignupUrl()
                        }
                        .testTag("auth_signup_circle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FmIcons.PersonAdd,
                        contentDescription = if (language == com.example.core.localization.AppLanguage.AR) "إنشاء حساب على الموقع" else "Create account on website",
                        tint = palette.accentLight,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Subtle helper text link to clarify the web link
            TextButton(
                onClick = { openSignupUrl() },
                modifier = Modifier.testTag("auth_open_web_signup_link")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (language == com.example.core.localization.AppLanguage.AR) "إنشاء حساب جديد عبر الموقع" else "Create a new account on website",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.accentLight
                    )
                    Icon(
                        imageVector = FmIcons.Forward,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

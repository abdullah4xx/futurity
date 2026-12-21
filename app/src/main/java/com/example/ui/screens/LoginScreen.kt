package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.data.model.AccountStatus
import com.example.data.model.RainIntensity
import com.example.data.model.UserAccount
import com.example.ui.components.FmBrandMark
import com.example.ui.components.FmNoticeBanner
import com.example.ui.components.FmPrimaryButton
import com.example.ui.components.FmTextField
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

@Composable
fun LoginScreen(
    demoAccounts: List<UserAccount>,
    isLoading: Boolean,
    errorCode: String?,
    goldenRainEnabled: Boolean,
    intensity: RainIntensity,
    onSignIn: (String, String) -> Unit,
    onClearError: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val focusManager = LocalFocusManager.current

    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val errorMessage = when (errorCode) {
        "EMPTY" -> strings.loginErrorEmpty
        "INVALID" -> strings.loginErrorInvalid
        else -> null
    }

    val activeDemoAccounts = remember(demoAccounts) {
        demoAccounts.filter { it.status == AccountStatus.ACTIVE }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
    ) {
        GoldenRainOverlay(
            modifier = Modifier.fillMaxSize(),
            mode = GoldenRainMode.AMBIENT,
            enabled = goldenRainEnabled,
            intensity = intensity
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FmSpacing.ScreenHorizontal, vertical = FmSpacing.Md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Language switch header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(FmRadius.Pill))
                        .clickable {
                            onLanguageChange(if (language == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN)
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("login_lang_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (language == AppLanguage.EN) "العربية" else "English",
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.GoldLight
                    )
                }
            }

            Spacer(Modifier.height(FmSpacing.Lg))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FmBrandMark(size = 50.dp)
                Spacer(Modifier.height(FmSpacing.Md))
                Text(
                    text = strings.loginWelcome,
                    style = MaterialTheme.typography.displayMedium,
                    color = FmColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(FmSpacing.Xs))
                Text(
                    text = strings.loginSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(FmSpacing.Xl))

                FmTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        onClearError()
                    },
                    label = strings.usernameLabel,
                    placeholder = strings.usernamePlaceholder,
                    leadingIcon = FmIcons.Person,
                    trailingContent = if (username.isNotEmpty()) {
                        {
                            IconButton(onClick = { username = "" }) {
                                Icon(
                                    imageVector = FmIcons.Close,
                                    contentDescription = strings.clear,
                                    tint = FmColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    testTag = "login_username_input"
                )

                Spacer(Modifier.height(FmSpacing.Md))

                FmTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        onClearError()
                    },
                    label = strings.passwordLabel,
                    placeholder = strings.passwordPlaceholder,
                    leadingIcon = FmIcons.Lock,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingContent = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.testTag("login_toggle_password")
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) FmIcons.VisibilityOff else FmIcons.Visibility,
                                contentDescription = if (passwordVisible) strings.hidePassword else strings.showPassword,
                                tint = FmColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            onSignIn(username, password)
                        }
                    ),
                    testTag = "login_password_input"
                )

                if (errorMessage != null) {
                    Spacer(Modifier.height(FmSpacing.Sm))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FmRadius.Input))
                            .background(FmColors.ErrorContainer)
                            .border(1.dp, FmColors.Error.copy(alpha = 0.4f), RoundedCornerShape(FmRadius.Input))
                            .padding(horizontal = FmSpacing.Sm, vertical = FmSpacing.Sm)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = FmColors.Error
                        )
                    }
                }

                Spacer(Modifier.height(FmSpacing.Lg))

                FmPrimaryButton(
                    text = strings.loginButton,
                    onClick = {
                        focusManager.clearFocus()
                        onSignIn(username, password)
                    },
                    loading = isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "login_submit_button"
                )

                Spacer(Modifier.height(FmSpacing.Xl))

                // Quick demo account selection for frictionless local evaluation
                Text(
                    text = strings.loginDemoAccountsTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = FmColors.TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(FmSpacing.Xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                ) {
                    activeDemoAccounts.take(3).forEach { member ->
                        val selected = username.trim().equals(member.username, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(FmRadius.Input))
                                .background(if (selected) FmColors.GoldContainer else FmColors.SurfacePrimary)
                                .border(
                                    1.dp,
                                    if (selected) FmColors.GoldBorder else FmColors.Divider,
                                    RoundedCornerShape(FmRadius.Input)
                                )
                                .clickable {
                                    username = member.username
                                    password = member.demoPassword
                                    onClearError()
                                }
                                .padding(horizontal = FmSpacing.Xs, vertical = FmSpacing.Xs)
                                .testTag("demo_account_${member.username}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = member.localizedName(language),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) FmColors.GoldLight else FmColors.TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "@${member.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FmColors.TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(FmSpacing.Xs))
                Text(
                    text = strings.loginDemoHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(FmSpacing.Lg))

                FmNoticeBanner(text = strings.loginSimulationNote)
                Spacer(Modifier.height(FmSpacing.Md))
            }
        }
    }
}

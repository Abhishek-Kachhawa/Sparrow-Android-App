package com.ak.sparrow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowPrimaryButton
import com.ak.sparrow.ui.components.SparrowTextField
import com.ak.sparrow.ui.theme.SparrowSpacing
import kotlinx.coroutines.delay

@Composable
fun OtpVerificationScreen(
    email: String,
    expiryMinutes: Int,
    isLoading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onBackToEmail: () -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResendOtp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var otp by rememberSaveable { mutableStateOf("") }
    var resendCooldown by remember { mutableIntStateOf(30) }

    LaunchedEffect(resendCooldown) {
        if (resendCooldown > 0) {
            delay(1000L)
            resendCooldown -= 1
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SparrowSpacing.pageMargin, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
        ) {
            IconButton(onClick = onBackToEmail, enabled = !isLoading) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Change email",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Change email",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm)) {
            Text(
                text = "Verify your email",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Enter the 6-digit code sent to $email. It expires in $expiryMinutes minutes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg)) {
                SparrowTextField(
                    value = otp,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        otp = digits
                        if (errorMessage != null) onClearError()
                    },
                    label = "6-digit OTP code",
                    placeholder = "123456",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!isLoading && otp.length >= 4) {
                                onVerifyOtp(otp)
                            }
                        },
                    ),
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                SparrowPrimaryButton(
                    text = if (isLoading) "Verifying..." else "Verify & Continue",
                    enabled = !isLoading && otp.length >= 4,
                    onClick = { onVerifyOtp(otp) },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Didn't receive the code?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        enabled = resendCooldown == 0 && !isLoading,
                        onClick = {
                            resendCooldown = 30
                            onResendOtp()
                        },
                    ) {
                        Text(
                            text = if (resendCooldown > 0) "Resend in ${resendCooldown}s" else "Resend OTP",
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

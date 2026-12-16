package com.ak.sparrow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ak.sparrow.data.model.ThemeMode
import com.ak.sparrow.ui.screens.AllowNotificationScreen
import com.ak.sparrow.ui.screens.CompleteProfileScreen
import com.ak.sparrow.ui.screens.LoginScreen
import com.ak.sparrow.ui.screens.MainShellScreen
import com.ak.sparrow.ui.screens.OnboardingScreen
import com.ak.sparrow.ui.screens.OtpVerificationScreen
import com.ak.sparrow.ui.screens.SplashScreen
import com.ak.sparrow.ui.theme.SparrowMotion
import com.ak.sparrow.ui.theme.SparrowTheme
import com.ak.sparrow.ui.viewmodel.AuthUiState
import com.ak.sparrow.ui.viewmodel.SparrowViewModel

private enum class SparrowDestination {
    Splash,
    Onboarding,
    Login,
    OtpVerification,
    CompleteProfile,
    AllowNotification,
    Main,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: SparrowViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val authState by viewModel.authState.collectAsStateWithLifecycle()

            val isDark = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                )
            }

            SparrowTheme(darkTheme = isDark) {
                SparrowRootNavigation(
                    isReady = uiState.isReady,
                    onboardingCompleted = uiState.settings.onboardingCompleted,
                    viewModel = viewModel,
                    uiState = uiState,
                    authState = authState,
                )
            }
        }
    }
}

@Composable
private fun SparrowRootNavigation(
    isReady: Boolean,
    onboardingCompleted: Boolean,
    viewModel: SparrowViewModel,
    uiState: com.ak.sparrow.ui.viewmodel.SparrowUiState,
    authState: AuthUiState,
) {
    var currentDestination by rememberSaveable { mutableStateOf(SparrowDestination.Splash) }
    val enterEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val exitEasing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    AnimatedContent(
        targetState = currentDestination,
        transitionSpec = {
            fadeIn(
                animationSpec = tween(
                    durationMillis = SparrowMotion.SURFACE_ENTER_MS,
                    easing = enterEasing,
                ),
            ) togetherWith fadeOut(
                animationSpec = tween(
                    durationMillis = SparrowMotion.SURFACE_EXIT_MS,
                    easing = exitEasing,
                ),
            )
        },
        label = "sparrowRootNavigation",
    ) { destination ->
        when (destination) {
            SparrowDestination.Splash -> {
                SplashScreen(
                    onSplashFinished = {
                        currentDestination = when {
                            isReady && uiState.settings.authToken.isNotBlank() && !uiState.settings.authUser.isRegistered ->
                                SparrowDestination.CompleteProfile
                            isReady && uiState.settings.authToken.isNotBlank() && !uiState.settings.notificationSetupCompleted ->
                                SparrowDestination.AllowNotification
                            isReady && uiState.settings.authToken.isNotBlank() && uiState.settings.authUser.isRegistered ->
                                SparrowDestination.Main
                            isReady && onboardingCompleted ->
                                SparrowDestination.Login
                            else ->
                                SparrowDestination.Onboarding
                        }
                    },
                )
            }

            SparrowDestination.Onboarding -> {
                OnboardingScreen(
                    onFinished = {
                        viewModel.completeOnboarding()
                        currentDestination = SparrowDestination.Login
                    },
                )
            }

            SparrowDestination.Login -> {
                LoginScreen(
                    isLoading = authState.isLoading,
                    errorMessage = authState.errorMessage,
                    onClearError = viewModel::clearAuthError,
                    onSendOtp = { email ->
                        viewModel.sendLoginOtp(email) {
                            currentDestination = SparrowDestination.OtpVerification
                        }
                    },
                )
            }

            SparrowDestination.OtpVerification -> {
                OtpVerificationScreen(
                    email = authState.pendingEmail,
                    expiryMinutes = authState.otpExpiryMinutes,
                    isLoading = authState.isLoading,
                    errorMessage = authState.errorMessage,
                    onClearError = viewModel::clearAuthError,
                    onBackToEmail = {
                        viewModel.clearAuthError()
                        currentDestination = SparrowDestination.Login
                    },
                    onVerifyOtp = { otp ->
                        viewModel.verifyLoginOtp(otp) { isRegistered ->
                            currentDestination = when {
                                !isRegistered -> SparrowDestination.CompleteProfile
                                !uiState.settings.notificationSetupCompleted -> SparrowDestination.AllowNotification
                                else -> SparrowDestination.Main
                            }
                        }
                    },
                    onResendOtp = {
                        viewModel.sendLoginOtp(authState.pendingEmail) {}
                    },
                )
            }

            SparrowDestination.CompleteProfile -> {
                CompleteProfileScreen(
                    email = uiState.settings.authUser.email.ifBlank { authState.pendingEmail },
                    isLoading = authState.isLoading,
                    errorMessage = authState.errorMessage,
                    onClearError = viewModel::clearAuthError,
                    onSubmitProfile = { name, dob, phone, gender, photo ->
                        viewModel.completeUserProfile(
                            name = name,
                            dob = dob,
                            phoneNumber = phone,
                            gender = gender,
                            profilePhoto = photo,
                        ) {
                            currentDestination = if (uiState.settings.notificationSetupCompleted) {
                                SparrowDestination.Main
                            } else {
                                SparrowDestination.AllowNotification
                            }
                        }
                    },
                )
            }

            SparrowDestination.AllowNotification -> {
                AllowNotificationScreen(
                    isLoading = authState.isLoading,
                    errorMessage = authState.errorMessage,
                    fcmToken = uiState.settings.fcmToken,
                    onClearError = viewModel::clearAuthError,
                    onAllowAndSync = {
                        viewModel.syncNotificationAndFcmToken(markSetupComplete = true) {
                            currentDestination = SparrowDestination.Main
                        }
                    },
                    onSkip = {
                        viewModel.skipNotificationSetup {
                            currentDestination = SparrowDestination.Main
                        }
                    },
                    onPermissionsChanged = viewModel::onPermissionsResultChanged,
                )
            }

            SparrowDestination.Main -> {
                MainShellScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onLoggedOut = {
                        currentDestination = SparrowDestination.Login
                    },
                )
            }
        }
    }
}

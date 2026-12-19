package app.wawarts.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.wawarts.platform.AppLockManager
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import kotlinx.coroutines.delay

/**
 * Process-scoped unlock session.
 * Stays unlocked while Wawarts remains alive in RAM (switching apps and returning won't re-prompt),
 * and automatically starts locked (`false`) on a fresh app launch once the process restarts.
 */
private object AppLockSession {
    var unlockedInProcess: Boolean = false
}

@Composable
fun AppLockGate(
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findFragmentActivity() }
    var canAuth by remember(context) { mutableStateOf(AppLockManager.canAuthenticate(context)) }
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    var wasEnabled by rememberSaveable { mutableStateOf(enabled) }
    var unlocked by remember { mutableStateOf(!enabled || AppLockSession.unlockedInProcess) }
    var isAuthenticating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(enabled) {
        if (enabled && !wasEnabled) {
            // Turning App Lock ON in Settings keeps the current session unlocked; next fresh launch will lock.
            AppLockSession.unlockedInProcess = true
            unlocked = true
            errorMessage = null
        } else if (!enabled) {
            AppLockSession.unlockedInProcess = false
            unlocked = true
            isAuthenticating = false
            errorMessage = null
        } else if (AppLockSession.unlockedInProcess) {
            unlocked = true
        }
        wasEnabled = enabled
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    canAuth = AppLockManager.canAuthenticate(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    isAuthenticating = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Fail open safely if host activity or device credentials are unavailable
    val showLockOverlay = enabled && activity != null && canAuth && !unlocked

    val triggerAuth: () -> Unit = {
        if (activity != null && isResumed && !isAuthenticating && !unlocked) {
            isAuthenticating = true
            errorMessage = null
            AppLockManager.authenticate(
                activity = activity,
                onSuccess = {
                    isAuthenticating = false
                    AppLockSession.unlockedInProcess = true
                    unlocked = true
                },
                onError = { msg ->
                    isAuthenticating = false
                    errorMessage = msg
                }
            )
        }
    }

    // Wait until the window is RESUMED so under-display fingerprint scanners reliably appear on cold launch
    LaunchedEffect(showLockOverlay, isResumed, activity) {
        if (showLockOverlay && isResumed) {
            delay(120)
            triggerAuth()
        }
    }

    // Keep content() ALWAYS mounted so toggling App Lock or re-locking never destroys screen/navigation state
    Box(modifier = Modifier.fillMaxSize()) {
        content()

        if (showLockOverlay) {
            BackHandler(enabled = true) {
                activity?.moveTaskToBack(true)
            }

            val colors = WawartsThemeTokens.colors
            val haptics = LocalHapticFeedback.current

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        WawartsBrandMark(size = 52.dp)
                    }

                    Spacer(Modifier.height(24.dp))

                    Text(
                        text = "Wawarts is locked",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Verify your identity to access your offline ledger.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(28.dp))

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            triggerAuth()
                        },
                        shape = RoundedCornerShape(WawartsRadius.Button),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentOn
                        ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Unlock",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

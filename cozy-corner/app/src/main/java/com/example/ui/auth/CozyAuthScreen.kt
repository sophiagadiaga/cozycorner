package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.local.CozyPreferences
import com.example.ui.theme.CozyCornerTheme
import com.example.ui.theme.CozyDisplayFont
import com.example.ui.theme.CozyEditorialFont
import com.example.ui.theme.CozySansFont
import com.example.ui.theme.CozyTextStyles
import com.example.ui.theme.LocalCozyPalette
import com.example.ui.theme.PantoneThemeId
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Emits the current FirebaseUser immediately and whenever auth state changes.
 */
fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

/**
 * Silent returning-user sign-in using Jetpack Credential Manager `GetGoogleIdOption`.
 * Uses exactly ONE option per GetCredentialRequest.
 */
suspend fun attemptSilentGoogleSignIn(context: Context): Boolean {
    return try {
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(context, request)
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        Firebase.auth.signInWithCredential(firebaseCredential).await()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: NoCredentialException) {
        false
    } catch (_: GetCredentialCancellationException) {
        false
    } catch (e: GetCredentialException) {
        Log.w("Auth", "Silent Google sign-in skipped: ${e.message}")
        false
    } catch (e: Exception) {
        Log.w("Auth", "Silent Google sign-in failed: ${e.message}")
        false
    }
}

/**
 * Interactive "Continue with Google" flow using Jetpack Credential Manager `GetSignInWithGoogleOption`.
 * Uses exactly ONE option per GetCredentialRequest.
 */
suspend fun signInWithGoogleInteractive(context: Context): Result<FirebaseUser> {
    return try {
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(
            context.getString(R.string.default_web_client_id),
        ).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val result = credentialManager.getCredential(context, request)
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
        val user = authResult.user ?: return Result.failure(IllegalStateException("Google sign-in returned no user"))
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "User cancelled Google sign-in")
        Result.failure(e)
    } catch (e: GetCredentialException) {
        Log.e("Auth", "Credential Manager sign-in error: ${e.message}", e)
        Result.failure(e)
    } catch (e: Exception) {
        Log.e("Auth", "Firebase Google sign-in error: ${e.message}", e)
        Result.failure(e)
    }
}

/**
 * Full sign-out clearing Jetpack Credential Manager state before Firebase Auth sign-out.
 */
suspend fun signOutWithCleanup(context: Context) {
    withContext(NonCancellable) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w("Auth", "Clear credential state failed (non-fatal): ${e.message}")
        } finally {
            Firebase.auth.signOut()
        }
    }
}

private enum class AuthFormMode {
    SIGN_IN,
    SIGN_UP,
}

@Composable
fun CozyAuthScreen(
    prefs: CozyPreferences,
    themeId: PantoneThemeId = PantoneThemeId.PEONY_MATCHA,
    allowSilentGoogleSignIn: Boolean = true,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(AuthFormMode.SIGN_IN) }
    var identifierInput by remember { mutableStateOf("") }
    var signUpUsername by remember { mutableStateOf("") }
    var signUpEmail by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var isSubmittingCredentials by remember { mutableStateOf(false) }
    var isLoadingGoogle by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showTermsDialog by remember { mutableStateOf(false) }

    val isBusy = isSubmittingCredentials || isLoadingGoogle

    LaunchedEffect(allowSilentGoogleSignIn) {
        if (allowSilentGoogleSignIn && Firebase.auth.currentUser == null) {
            // Allow MainActivity's initial SurfaceSyncGroup frame to settle before invoking Credential Manager
            delay(650L)
            val hasTypedAnything = identifierInput.isNotBlank() ||
                signUpUsername.isNotBlank() ||
                signUpEmail.isNotBlank() ||
                passwordInput.isNotBlank()
            if (Firebase.auth.currentUser == null && !isBusy && !hasTypedAnything) {
                attemptSilentGoogleSignIn(context)
            }
        }
    }

    fun submitCredentials() {
        if (isBusy) return
        focusManager.clearFocus()
        errorMessage = null
        isSubmittingCredentials = true
        scope.launch {
            val result = if (mode == AuthFormMode.SIGN_IN) {
                prefs.signInWithIdentifierAndPassword(
                    identifier = identifierInput,
                    password = passwordInput,
                )
            } else {
                prefs.registerLocalAccount(
                    usernameInput = signUpUsername,
                    emailInput = signUpEmail,
                    password = passwordInput,
                )
            }
            isSubmittingCredentials = false
            result.onFailure { err ->
                errorMessage = err.message ?: "Unable to complete sign-in. Please try again."
            }
        }
    }

    CozyCornerTheme(themeId = themeId) {
        val palette = LocalCozyPalette.current
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.primaryInk,
            unfocusedBorderColor = palette.borderSubtle,
            focusedLabelColor = palette.primaryInk,
            unfocusedLabelColor = palette.mutedInk,
            focusedLeadingIconColor = palette.primaryInk,
            unfocusedLeadingIconColor = palette.mutedInk,
            focusedTrailingIconColor = palette.primaryInk,
            unfocusedTrailingIconColor = palette.mutedInk,
            focusedTextColor = palette.primaryInk,
            unfocusedTextColor = palette.primaryInk,
            cursorColor = palette.secondaryAccent,
            focusedContainerColor = palette.innerShelfBg.copy(alpha = 0.55f),
            unfocusedContainerColor = palette.innerShelfBg.copy(alpha = 0.35f),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(32.dp),
                border = BorderStroke(1.2.dp, palette.borderSubtle),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Extracted 3D Star Emblem matching the active Pantone palette
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .shadow(10.dp, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp)),
                    ) {
                        Image(
                            painter = painterResource(palette.brandIconRes),
                            contentDescription = "Cozy Corner by sthar reid emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Text(
                        text = "✦ A SOFT PLACE TO LAND",
                        style = CozyTextStyles.eyebrow,
                        color = palette.secondaryAccent,
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (mode == AuthFormMode.SIGN_IN) {
                                "Make room for the things"
                            } else {
                                "Claim your cozy"
                            },
                            style = CozyTextStyles.heroDisplay.copy(fontSize = 25.sp),
                            color = palette.primaryInk,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (mode == AuthFormMode.SIGN_IN) {
                                "that make you feel."
                            } else {
                                "corner of the world."
                            },
                            style = CozyTextStyles.heroEditorialAccent.copy(fontSize = 29.sp),
                            color = palette.secondaryAccent,
                            textAlign = TextAlign.Center,
                        )
                    }

                    // Animated Sign-In / Sign-Up Form Fields
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "auth_mode_fields",
                    ) { activeMode ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (activeMode == AuthFormMode.SIGN_IN) {
                                OutlinedTextField(
                                    value = identifierInput,
                                    onValueChange = {
                                        identifierInput = it
                                        errorMessage = null
                                    },
                                    label = {
                                        Text(
                                            text = "Username or Email",
                                            fontFamily = CozySansFont,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "e.g. soooophhhhhhhh or you@email.com",
                                            fontFamily = CozySansFont,
                                            fontSize = 13.sp,
                                            color = palette.mutedInk.copy(alpha = 0.72f),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    singleLine = true,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.None,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_identifier_input"),
                                )
                            } else {
                                OutlinedTextField(
                                    value = signUpUsername,
                                    onValueChange = {
                                        signUpUsername = it
                                        errorMessage = null
                                    },
                                    label = {
                                        Text(
                                            text = "Username",
                                            fontFamily = CozySansFont,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "e.g. cozyreader",
                                            fontFamily = CozySansFont,
                                            fontSize = 13.sp,
                                            color = palette.mutedInk.copy(alpha = 0.72f),
                                        )
                                    },
                                    prefix = {
                                        Text(
                                            text = "@",
                                            fontFamily = CozySansFont,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.secondaryAccent,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AlternateEmail,
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    },
                                    singleLine = true,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.None,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Next,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_signup_username_input"),
                                )

                                OutlinedTextField(
                                    value = signUpEmail,
                                    onValueChange = {
                                        signUpEmail = it
                                        errorMessage = null
                                    },
                                    label = {
                                        Text(
                                            text = "Email",
                                            fontFamily = CozySansFont,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "you@email.com",
                                            fontFamily = CozySansFont,
                                            fontSize = 13.sp,
                                            color = palette.mutedInk.copy(alpha = 0.72f),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    },
                                    singleLine = true,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.None,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_signup_email_input"),
                                )
                            }

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = {
                                    passwordInput = it
                                    errorMessage = null
                                },
                                label = {
                                    Text(
                                        text = "Password",
                                        fontFamily = CozySansFont,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = if (activeMode == AuthFormMode.SIGN_IN) {
                                            "Enter your password"
                                        } else {
                                            "At least 6 characters"
                                        },
                                        fontFamily = CozySansFont,
                                        fontSize = 13.sp,
                                        color = palette.mutedInk.copy(alpha = 0.72f),
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.testTag("auth_password_visibility_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) {
                                                Icons.Rounded.VisibilityOff
                                            } else {
                                                Icons.Rounded.Visibility
                                            },
                                            contentDescription = if (passwordVisible) {
                                                "Hide password"
                                            } else {
                                                "Show password"
                                            },
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitCredentials() },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input"),
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = palette.secondaryAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.secondaryAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                fontFamily = CozySansFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = palette.primaryInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }

                    // Primary Sign In / Create Account Button
                    Button(
                        onClick = { submitCredentials() },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryInk,
                            contentColor = palette.surfaceCard,
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_primary_submit_button"),
                    ) {
                        if (isSubmittingCredentials) {
                            CircularProgressIndicator(
                                color = palette.surfaceCard,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (mode == AuthFormMode.SIGN_IN) "Signing in..." else "Creating account...",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                        } else {
                            Text(
                                text = if (mode == AuthFormMode.SIGN_IN) "Sign In" else "Create Account",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                            )
                        }
                    }

                    // Clean "or" Divider
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = palette.borderSubtle,
                        )
                        Text(
                            text = "or",
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = palette.mutedInk,
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = palette.borderSubtle,
                        )
                    }

                    // Continue with Google (Jetpack Credential Manager -> Firebase Auth + Cloud Firestore)
                    OutlinedButton(
                        onClick = {
                            if (isBusy) return@OutlinedButton
                            focusManager.clearFocus()
                            errorMessage = null
                            isLoadingGoogle = true
                            scope.launch {
                                val res = signInWithGoogleInteractive(context)
                                isLoadingGoogle = false
                                res.onFailure { err ->
                                    if (err !is GetCredentialCancellationException) {
                                        errorMessage = "Could not complete Google Sign-In. You can try again or sign in with your Username / Email above."
                                    }
                                }
                            }
                        },
                        enabled = !isBusy,
                        border = BorderStroke(1.3.dp, palette.primaryInk.copy(alpha = 0.28f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.innerShelfBg.copy(alpha = 0.6f),
                            contentColor = palette.primaryInk,
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isLoadingGoogle) {
                            CircularProgressIndicator(
                                color = palette.primaryInk,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Opening your Cozy Corner...",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                            )
                        } else {
                            Surface(
                                color = palette.primaryInk,
                                shape = CircleShape,
                                modifier = Modifier.size(24.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "G",
                                        fontFamily = CozyDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = palette.surfaceCard,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                        }
                    }

                    // Mode Switch Link: Sign In <-> Create Account
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isBusy) {
                                errorMessage = null
                                passwordInput = ""
                                mode = if (mode == AuthFormMode.SIGN_IN) {
                                    AuthFormMode.SIGN_UP
                                } else {
                                    AuthFormMode.SIGN_IN
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("auth_mode_toggle_link"),
                    ) {
                        Text(
                            text = if (mode == AuthFormMode.SIGN_IN) {
                                "New to Cozy Corner? Create an account"
                            } else {
                                "Already have an account? Sign In"
                            },
                            fontFamily = CozySansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.primaryInk,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Text(
                        text = "By continuing you agree to our Safe Space & Community Terms →",
                        fontFamily = CozySansFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        color = palette.secondaryAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clickable { showTermsDialog = true }
                            .padding(vertical = 2.dp)
                            .testTag("auth_terms_link"),
                    )

                    Text(
                        text = "curated by sthar reid (@soooophhhhhhhh)",
                        fontFamily = CozyEditorialFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 14.sp,
                        color = palette.mutedInk,
                    )
                }
            }

            if (showTermsDialog) {
                AlertDialog(
                    onDismissRequest = { showTermsDialog = false },
                    containerColor = palette.surfaceCard,
                    title = {
                        Text(
                            text = "Terms & Safe Space Policy",
                            fontFamily = CozyDisplayFont,
                            fontWeight = FontWeight.Bold,
                            color = palette.primaryInk,
                        )
                    },
                    text = {
                        Text(
                            text = "Cozy Corner is an inclusive, safe creative space. You agree never to use profiles, reviews, or the Wall of Thoughts to insult, harass, bully, or share hate speech or harmful content. Respecting every member is mandatory to keep this sanctuary welcoming.",
                            fontFamily = CozySansFont,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = palette.primaryInk,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { showTermsDialog = false }) {
                            Text(
                                text = "I Agree",
                                fontFamily = CozyDisplayFont,
                                fontWeight = FontWeight.Bold,
                                color = palette.secondaryAccent,
                            )
                        }
                    },
                )
            }
        }
    }
}

package org.fossify.gallery.immich.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.gallery.R
import org.fossify.gallery.immich.ImmichAccount
import org.fossify.gallery.immich.normalizeImmichServerUrl
import org.fossify.gallery.ui.GalleryDialogSurface
import org.fossify.commons.R as CommonsR

@Composable
fun ImmichLoginDialog(
    initialServerUrl: String,
    initialEmail: String,
    onDismiss: () -> Unit,
    onLogin: suspend (serverUrl: String, email: String, password: String) -> Result<ImmichAccount>,
    onSuccess: (ImmichAccount) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val animationsEnabled = remember(context) { context.areSystemAnimationsEnabled }

    var serverUrl by rememberSaveable(initialServerUrl) { mutableStateOf(initialServerUrl) }
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var urlError by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val fallbackErrorMessage = stringResource(R.string.immich_load_error_title)

    val submit: () -> Unit = {
        val normalizedUrl = normalizeImmichServerUrl(serverUrl)
        val trimmedEmail = email.trim()
        val isUrlInvalid = normalizedUrl == null
        val isEmailInvalid = trimmedEmail.isEmpty()
        val isPasswordInvalid = password.isEmpty()

        urlError = isUrlInvalid
        emailError = isEmailInvalid
        passwordError = isPasswordInvalid
        submitError = null

        if (normalizedUrl != null && !isEmailInvalid && !isPasswordInvalid && !isSubmitting) {
            focusManager.clearFocus()
            isSubmitting = true
            scope.launch {
                val result = onLogin(normalizedUrl, trimmedEmail, password)
                isSubmitting = false
                result.fold(
                    onSuccess = { account -> onSuccess(account) },
                    onFailure = { error ->
                        submitError = error.message?.takeIf { it.isNotBlank() } ?: fallbackErrorMessage
                    },
                )
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isSubmitting,
            dismissOnClickOutside = !isSubmitting,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            GalleryDialogSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ImmichDialogHeader(
                        icon = Icons.Rounded.Cloud,
                        badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = stringResource(R.string.immich_connect_title),
                        subtitle = stringResource(R.string.immich_connect_subtitle),
                    )

                    ImmichLoginFields(
                        serverUrl = serverUrl,
                        email = email,
                        password = password,
                        passwordVisible = passwordVisible,
                        urlError = urlError,
                        emailError = emailError,
                        passwordError = passwordError,
                        enabled = !isSubmitting,
                        onServerUrlChange = {
                            serverUrl = it
                            if (urlError) urlError = false
                            if (submitError != null) submitError = null
                        },
                        onEmailChange = {
                            email = it
                            if (emailError) emailError = false
                            if (submitError != null) submitError = null
                        },
                        onPasswordChange = {
                            password = it
                            if (passwordError) passwordError = false
                            if (submitError != null) submitError = null
                        },
                        onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                        onNextField = { focusManager.moveFocus(FocusDirection.Down) },
                        onSubmit = submit,
                    )

                    ImmichErrorBanner(
                        errorMessage = submitError,
                        animationsEnabled = animationsEnabled,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isSubmitting,
                        ) {
                            Text(stringResource(CommonsR.string.cancel))
                        }
                        Button(
                            onClick = submit,
                            enabled = !isSubmitting,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = LocalContentColor.current,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(stringResource(R.string.immich_signing_in))
                            } else {
                                Text(stringResource(R.string.immich_sign_in))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImmichSignOutDialog(
    accountSummary: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            GalleryDialogSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ImmichDialogHeader(
                        icon = Icons.Rounded.CloudOff,
                        badgeContainerColor = colors.errorContainer,
                        badgeContentColor = colors.onErrorContainer,
                        title = stringResource(R.string.immich_sign_out_title),
                        subtitle = stringResource(R.string.immich_sign_out_message),
                    )

                    if (accountSummary.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = colors.surfaceContainer,
                            contentColor = colors.onSurface,
                        ) {
                            Text(
                                text = accountSummary,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(CommonsR.string.cancel))
                        }
                        Button(
                            onClick = onConfirm,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.error,
                                contentColor = colors.onError,
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            Text(stringResource(R.string.immich_sign_out))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichDialogHeader(
    icon: ImageVector,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    title: String,
    subtitle: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = badgeContainerColor,
            contentColor = badgeContentColor,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ImmichLoginFields(
    serverUrl: String,
    email: String,
    password: String,
    passwordVisible: Boolean,
    urlError: Boolean,
    emailError: Boolean,
    passwordError: Boolean,
    enabled: Boolean,
    onServerUrlChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onNextField: () -> Unit,
    onSubmit: () -> Unit,
) {
    val fieldShape = MaterialTheme.shapes.medium
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = serverUrl,
            onValueChange = onServerUrlChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = fieldShape,
            label = { Text(stringResource(R.string.immich_server_url)) },
            placeholder = { Text(stringResource(R.string.immich_server_url_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
            isError = urlError,
            supportingText = if (urlError) {
                { Text(stringResource(R.string.immich_error_invalid_url)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { onNextField() }),
        )

        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = fieldShape,
            label = { Text(stringResource(R.string.immich_email)) },
            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
            isError = emailError,
            supportingText = if (emailError) {
                { Text(stringResource(R.string.immich_error_email_required)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { onNextField() }),
        )

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = fieldShape,
            label = { Text(stringResource(R.string.immich_password)) },
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            trailingIcon = {
                IconButton(
                    onClick = onTogglePasswordVisibility,
                    enabled = enabled,
                ) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Rounded.VisibilityOff
                        } else {
                            Icons.Rounded.Visibility
                        },
                        contentDescription = stringResource(
                            if (passwordVisible) {
                                R.string.immich_hide_password
                            } else {
                                R.string.immich_show_password
                            },
                        ),
                    )
                }
            },
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            isError = passwordError,
            supportingText = if (passwordError) {
                { Text(stringResource(R.string.immich_error_password_required)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        )
    }
}

@Composable
private fun ImmichErrorBanner(
    errorMessage: String?,
    animationsEnabled: Boolean,
) {
    var displayedMessage by remember { mutableStateOf("") }
    if (errorMessage != null) {
        displayedMessage = errorMessage
    }

    AnimatedVisibility(
        visible = errorMessage != null,
        enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
        exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = displayedMessage,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

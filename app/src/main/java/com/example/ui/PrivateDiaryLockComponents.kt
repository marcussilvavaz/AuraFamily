package com.example.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AppCustomizationConfig
import com.example.data.CustomizationRepository
import com.example.ui.theme.LocalOrganicCardRadius

/**
 * Pure helper guaranteeing that the Diary PIN/Biometric lock is only required when entering
 * the Private Diary itself (`targetSubTab == 0`), never on general app launch or Compras/Recados.
 */
fun shouldRequireDiaryLockOnEntry(
    diaryBiometricLockEnabled: Boolean,
    isUnlockedInThisVisit: Boolean,
    targetSubTab: Int = 0
): Boolean = targetSubTab == 0 && diaryBiometricLockEnabled && !isUnlockedInThisVisit

@Composable
internal fun PrivateDiarySecurityConfigModal(
    customizationConfig: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onSaved: (lockEnabled: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val savedPin = customizationConfig.diaryBackupPin.ifBlank { "1234" }
    var lockEnabledDraft by remember(customizationConfig.diaryBiometricLockEnabled) {
        mutableStateOf(customizationConfig.diaryBiometricLockEnabled)
    }
    var isCurrentPinVerified by remember(customizationConfig.diaryBiometricLockEnabled) {
        mutableStateOf(!customizationConfig.diaryBiometricLockEnabled)
    }
    var currentPinInput by remember { mutableStateOf("") }
    var currentPinError by remember { mutableStateOf(false) }
    var newPinDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "🔒 Bloqueio do Diário (Biometria / PIN)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Exigir Biometria / PIN ao abrir",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Switch(
                        checked = lockEnabledDraft,
                        onCheckedChange = { lockEnabledDraft = it },
                        modifier = Modifier.testTag("diary_modal_biometric_switch")
                    )
                }
                AnimatedVisibility(visible = lockEnabledDraft) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "PIN atual protegido: ••••",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!isCurrentPinVerified) {
                            OutlinedTextField(
                                value = currentPinInput,
                                onValueChange = { raw ->
                                    currentPinInput = raw.filter { it.isDigit() }.take(6)
                                    currentPinError = false
                                },
                                label = { Text("Confirmar PIN atual para alterar") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword
                                ),
                                isError = currentPinError,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("diary_modal_verify_current_pin_input")
                            )
                            if (currentPinError) {
                                Text(
                                    text = "PIN atual incorreto.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    if (currentPinInput == savedPin) {
                                        isCurrentPinVerified = true
                                        currentPinError = false
                                    } else {
                                        currentPinError = true
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Validar PIN Atual")
                            }
                        } else {
                            OutlinedTextField(
                                value = newPinDraft,
                                onValueChange = { raw ->
                                    newPinDraft = raw.filter { it.isDigit() }.take(6)
                                },
                                label = { Text("Novo PIN numérico (4 a 6 dígitos)") },
                                placeholder = { Text("••••") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("diary_modal_pin_input")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validPin = if (isCurrentPinVerified && newPinDraft.length >= 4) {
                        newPinDraft
                    } else {
                        savedPin
                    }
                    customizationRepo.updateDiaryBiometricLock(
                        enabled = lockEnabledDraft,
                        backupPin = validPin
                    )
                    onSaved(lockEnabledDraft)
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
internal fun PrivateDiaryBiometricLockGate(
    backupPin: String,
    accentColor: Color,
    onUnlocked: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val cardRadius = LocalOrganicCardRadius.current
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        }
    }

    val launchNativeBiometricOrCredential: () -> Unit = remember(context) {
        {
            var launchedBiometric = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val promptBuilder = BiometricPrompt.Builder(context)
                        .setTitle("Desbloquear Diário Privado")
                        .setSubtitle("Use sua biometria ou PIN do aparelho")
                        .setDescription("Seus registros do Diário Privado estão protegidos.")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        promptBuilder.setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        )
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        @Suppress("DEPRECATION")
                        promptBuilder.setDeviceCredentialAllowed(true)
                    } else {
                        promptBuilder.setNegativeButton(
                            "Usar PIN",
                            ContextCompat.getMainExecutor(context)
                        ) { _, _ -> }
                    }
                    val prompt = promptBuilder.build()
                    val cancellationSignal = CancellationSignal()
                    prompt.authenticate(
                        cancellationSignal,
                        ContextCompat.getMainExecutor(context),
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(
                                result: BiometricPrompt.AuthenticationResult?
                            ) {
                                onUnlocked()
                            }

                            override fun onAuthenticationError(
                                errorCode: Int,
                                errString: CharSequence?
                            ) {
                                try {
                                    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                                    @Suppress("DEPRECATION")
                                    val intent = km?.createConfirmDeviceCredentialIntent(
                                        "Desbloquear Diário Privado",
                                        "Confirme o bloqueio de tela do aparelho"
                                    )
                                    if (intent != null) {
                                        deviceCredentialLauncher.launch(intent)
                                    }
                                } catch (_: Exception) {
                                }
                            }
                        }
                    )
                    launchedBiometric = true
                } catch (_: Exception) {
                    launchedBiometric = false
                }
            }
            if (!launchedBiometric) {
                try {
                    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    @Suppress("DEPRECATION")
                    val intent = km?.createConfirmDeviceCredentialIntent(
                        "Desbloquear Diário Privado",
                        "Confirme sua identidade para acessar o Diário"
                    )
                    if (intent != null) {
                        deviceCredentialLauncher.launch(intent)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        launchNativeBiometricOrCredential()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .testTag("diary_biometric_lock_gate"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(cardRadius),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Diário Protegido",
                        tint = accentColor,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "Diário Privado Protegido",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    text = "Use a Biometria / PIN do aparelho ou digite o seu PIN do Diário para acessar seus registros.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = { launchNativeBiometricOrCredential() },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_unlock_diary_biometric")
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Desbloquear com Biometria / PIN do Aparelho",
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        enteredPin = digits
                        errorMessage = null
                        if (digits == backupPin) {
                            onUnlocked()
                        }
                    },
                    label = { Text("Ou digite o PIN do Diário") },
                    placeholder = { Text("PIN numérico") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_unlock_diary_pin")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (enteredPin == backupPin) {
                            onUnlocked()
                        } else {
                            errorMessage = "PIN incorreto. Tente novamente ou use a Biometria acima."
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_unlock_diary_pin_confirm")
                ) {
                    Text("Entrar com PIN", fontWeight = FontWeight.Bold)
                }

                if (onBack != null) {
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_back_from_locked_diary")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Voltar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

package io.github.skrilex19.paths.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.skrilex19.paths.network.LoginRequest
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import io.github.skrilex19.paths.network.extractApiError
import kotlinx.coroutines.launch
import java.nio.file.WatchEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import io.github.skrilex19.paths.R

@Composable
fun LoginScreen(
    tokenManager: TokenManager,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit
    ) {

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isAwaitingEmailVerification by remember { mutableStateOf(false) }
    var isAwaiting2fa by remember { mutableStateOf(false) }
    var twoFactorCode by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetStep by remember { mutableStateOf(1) }
    var resetEmail by remember {mutableStateOf("")}
    var resetCode by remember { mutableStateOf("") }
    var resetNewPassword by remember { mutableStateOf("") }
    var resetConfirmPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PathsAppLogo(size = 88.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Paths",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Bezpieczeństwo na górskich szlakach",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(28.dp))


        if (!isAwaiting2fa) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("E-mail") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Hasło") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                enabled = !isLoading,
                onClick = {
                    coroutineScope.launch {
                        isLoading = true
                        try {
                            val response =
                                RetrofitClient.authApi.login(LoginRequest(email.trim(), password))

                            if (response.requiresVerification){
                                isAwaitingEmailVerification = true
                                isAwaiting2fa = true
                                twoFactorCode = ""
                                Toast.makeText(
                                    context,
                                    response.message ?: "Konto wymaga weryfikacji e-mail",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else if (response.requires2fa) {
                                isAwaiting2fa = true
                                twoFactorCode = ""
                                isAwaitingEmailVerification = false
                                Toast.makeText(
                                    context,
                                    response.message ?: "Wysłano kod weryfikacyjny na e-mail",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else if (!response.token.isNullOrBlank()) {
                                tokenManager.saveToken(response.token)
                                onLoginSuccess()
                                Toast.makeText(context, "Zalogowano pomyślnie!", Toast.LENGTH_SHORT)
                                    .show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                        } finally {
                            isLoading = false
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text( if (isLoading) "Logowanie..." else "Zaloguj się")
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = {
                resetEmail = email
                resetStep = 1
                resetCode = ""
                resetNewPassword = ""
                resetConfirmPassword = ""
                showResetDialog = true
            }) {
                Text("Nie pamiętasz hasła?")
            }

            TextButton(onClick = { onNavigateToRegister() }) {
                Text("Nie masz konta? Zarejestruj się")
            }
        } else {
            Text(
                text = if(isAwaitingEmailVerification) "Aktywacja konta" else "Weryfikacja dwuetapowa (2FA)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Wpisz 6-cyfrowy kod wysłany na adres: ${email.trim()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = twoFactorCode,
                onValueChange = { if (it.length <= 6) twoFactorCode = it },
                label = { Text("Kod 6-cyfrowy") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                enabled = !isLoading,
                onClick = {
                    coroutineScope.launch {
                        isLoading = true
                        try {
                            if (isAwaitingEmailVerification) {
                                val res = RetrofitClient.authApi.verifyEmail(
                                    mapOf("email" to email.trim(), "code" to twoFactorCode.trim())
                                )
                                Toast.makeText(
                                    context,
                                    res["message"] ?: "Konto zweryfikowane! Możesz się zalogować.",
                                    Toast.LENGTH_LONG
                                ).show()
                                isAwaitingEmailVerification = false
                                isAwaiting2fa = false
                                twoFactorCode = ""
                            } else{
                                val res = RetrofitClient.authApi.verify2fa(
                                    mapOf("email" to email.trim(), "code" to twoFactorCode.trim())
                                )
                                tokenManager.saveToken(res.token)
                                onLoginSuccess()
                                Toast.makeText(context, "Zalogowano pomyślnie!", Toast.LENGTH_SHORT).show()
                            }

                        } catch (e: Exception) {
                            Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                        } finally {
                            isLoading = false
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)

            ) {
                Text(if (isLoading) "Weryfikacja..." else if(isAwaitingEmailVerification) "Aktywuj konto" else "Potwierdź kod i zaloguj")
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = {
                isAwaiting2fa = false
                twoFactorCode = ""
                isAwaitingEmailVerification = false
            }) {
                Text("Wróć do logowania")
            }
        }
    }
    if (showResetDialog){
        AlertDialog(
            onDismissRequest = {showResetDialog = false},
            title = { Text(if (resetStep == 1) "Odzyskanie hasła" else "Ustaw nowe hasło")},
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (resetStep == 1){
                        Text("Podaj adres e-mail powiązany z kontem, aby otrzymać 6-cyfrowy kod.")
                        OutlinedTextField(
                            value = resetEmail,
                            onValueChange = { resetEmail = it },
                            label = { Text("E-mail") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text("Wpisz kod otrzymany na e-mail oraz nowe hasło (min. 8 znaków i 1 specjalny).")
                        OutlinedTextField(
                            value = resetCode,
                            onValueChange = { if (it.length <= 6) resetCode = it},
                            label = {Text("Kod 6-cyfrowy") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = resetNewPassword,
                            onValueChange = { resetNewPassword = it},
                            label = { Text("Nowe hasło")},
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = resetConfirmPassword,
                            onValueChange = { resetConfirmPassword = it},
                            label = { Text("Powtórz nowe hasło")},
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {

                Button( enabled = !isLoading,
                    onClick = {
                    isLoading = true
                    coroutineScope.launch {
                        try {
                            if (resetStep == 1){
                                val res = RetrofitClient.authApi.forgotPassword(
                                    mapOf("email" to resetEmail.trim())
                                )
                                Toast.makeText(
                                    context,
                                    res["message"] ?: "Wysłano kod na e-mail",
                                    Toast.LENGTH_LONG
                                ).show()
                                resetStep = 2
                            }
                            else {
                                if (resetNewPassword != resetConfirmPassword){
                                    Toast.makeText(context, "Hasła nie są identyczne,", Toast.LENGTH_SHORT).show()
                                    return@launch
                                }
                                val res = RetrofitClient.authApi.resetPassword(
                                    mapOf(
                                        "email" to resetEmail.trim(),
                                        "code" to resetCode.trim(),
                                        "newPassword" to resetNewPassword
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    res["message"] ?: "Hasło zostało zresetowane!",
                                    Toast.LENGTH_LONG
                                ).show()
                                showResetDialog = false
                        }
                    } catch (e: Exception){
                        Toast.makeText(context, extractApiError(e), Toast.LENGTH_LONG).show()
                    } finally {
                        isLoading = false
                    }
                    }
                }) {
                    Text(if (isLoading) "Przetwarzanie..." else if(resetStep == 1) "Wyślij kod" else "Zresetuj hasło")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false}) {
                    Text("Anuluj")
                }
            }
        )
    }
}

@Composable
fun PathsAppLogo(size: Dp = 72.dp){
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f)),
        contentAlignment = Alignment.Center
    ){
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "Logo Paths",
            modifier = Modifier.fillMaxSize()
        )
    }
}
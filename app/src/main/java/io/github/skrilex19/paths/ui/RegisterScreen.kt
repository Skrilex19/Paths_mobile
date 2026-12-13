package io.github.skrilex19.paths.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import io.github.skrilex19.paths.network.RegisterRequest
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.extractApiError
import kotlinx.coroutines.launch

@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
    ) {

        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var nickname by remember { mutableStateOf("") }
        var isVerifyingEmail by remember { mutableStateOf(false) }
        var verificationCode by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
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
                text = "Dołącz do Paths",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (!isVerifyingEmail) {
                Spacer(modifier = Modifier.height(24.dp))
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
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Nazwa użytkownika") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Hasło (min. 8 znaków i 1 specjalny)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Powtórz hasło") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    enabled = !isLoading,
                    onClick = {
                        if (password != confirmPassword){
                            Toast.makeText(context, "Hasła nie są identyczne", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        coroutineScope.launch {
                            isLoading = true
                            try {
                                val request = RegisterRequest(email.trim(), password, nickname.trim())
                                val response = RetrofitClient.authApi.register(request)
                                Toast.makeText(
                                    context,
                                    response.message,
                                    Toast.LENGTH_LONG
                                ).show()
                                verificationCode = ""
                                isVerifyingEmail = true
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context, extractApiError(e), Toast.LENGTH_LONG
                                ).show()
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
                    Text( if (isLoading) "Wysyłanie kodu..." else "Zarejestruj się")
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = { onNavigateToLogin() }) {
                    Text("Masz konto? Zaloguj się")
                }
            } else {
                Text(
                    text = "Potwierdź adres e-mail",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = verificationCode,
                    onValueChange = { if (it.length <= 6) verificationCode = it },
                    label = { Text("Kod aktywacyjny (6 cyfr)")},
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
                                val res = RetrofitClient.authApi.verifyEmail(
                                    mapOf("email" to email.trim(), "code" to verificationCode.trim())
                                )
                                Toast.makeText(
                                    context,
                                    res["message"] ?: "Konto zweryfikowane!",
                                    Toast.LENGTH_LONG
                                ).show()
                                onRegisterSuccess()
                            } catch (e: Exception){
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
                    Text( if (isLoading) "Weryfikacja..." else "Aktywuj konto")
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(onClick = { onNavigateToLogin()}) {
                    Text("Wróc do logowania")
                }
            }
        }
}
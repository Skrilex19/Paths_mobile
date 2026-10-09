package io.github.skrilex19.paths.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.skrilex19.paths.network.LoginRequest
import io.github.skrilex19.paths.network.RetrofitClient
import io.github.skrilex19.paths.network.TokenManager
import kotlinx.coroutines.launch
import java.nio.file.WatchEvent

@Composable
fun LoginScreen(
    tokenManager: TokenManager,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit
    ) {

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it},
            label = { Text("E-mail")},
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))


        OutlinedTextField(
            value = password,
            onValueChange = { password = it},
            label = { Text("Hasło")},
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                coroutineScope.launch {
                    try{
                        val request = LoginRequest(email, password)
                        val response = RetrofitClient.authApi.login(request)

                        tokenManager.saveToken(response.token)
                        onLoginSuccess()

                        Toast.makeText(context, "Zalogowano pomyślnie!", Toast.LENGTH_SHORT).show()
                        println("Zalogowano, token: ${response.token}")
                    }
                    catch (e: Exception){
                        Toast.makeText(context, "Błąd: ${e.message}", Toast.LENGTH_LONG).show()
                        println("Bład logowania: ${e.message}")
                        android.util.Log.e("API_ERROR", "Logowanie nie powiodło się", e)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Zaloguj się")
        }
        Button(onClick = {onNavigateToRegister()}) {
            Text("Nie masz konta? Zarejestruj się")
        }

    }
}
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
import kotlinx.coroutines.launch
import java.nio.file.WatchEvent
import androidx.compose.foundation.Image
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

        OutlinedTextField(
            value = email,
            onValueChange = { email = it},
            label = { Text("E-mail")},
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it},
            label = { Text("Hasło")},
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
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
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Zaloguj się")
        }
        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = {onNavigateToRegister()}) {
            Text("Nie masz konta? Zarejestruj się")
        }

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
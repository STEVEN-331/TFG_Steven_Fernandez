package com.example.tfg_steven

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.example.tfg_steven.data.Car
import com.example.tfg_steven.data.CarInsData
import com.example.tfg_steven.data.CarInsRepository
import com.example.tfg_steven.data.Modification
import com.example.tfg_steven.data.Post
import com.example.tfg_steven.data.UserProfile
import com.example.tfg_steven.data.createCarInsRepository
import com.example.tfg_steven.ui.theme.TFG_StevenTheme

private enum class Screen(val label: String, val icon: ImageVector) {
    Home("Inicio", Icons.Filled.Home),
    Cars("Coches", Icons.Filled.DirectionsCar),
    Publish("Subir", Icons.Filled.Add),
    Explore("Explorar", Icons.Filled.Search),
    Profile("Perfil", Icons.Filled.Person)
}

private data class ModificationDraft(
    val id: String = "",
    val name: String = "",
    val productUrl: String = "",
    val price: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TFG_StevenTheme(darkTheme = true, dynamicColor = false) {
                CarInsApp()
            }
        }
    }
}

@Composable
private fun CarInsApp() {
    val context = LocalContext.current
    val repository = remember(context) { createCarInsRepository(context) }
    var loggedIn by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(Screen.Home) }
    var data by remember { mutableStateOf(CarInsData()) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(repository) {
        repository.observe { data = it }
    }

    Surface(color = Navy900, modifier = Modifier.fillMaxSize()) {
        if (!loggedIn) {
            LoginScreen(
                message = message,
                onLogin = { email, password ->
                    repository.login(email, password) { ok, msg ->
                        message = msg
                        if (ok) {
                            repository.refreshCurrentUser { _, _ -> }
                            loggedIn = true
                            screen = Screen.Home
                        }
                    }
                },
                onRegister = { email, password, username, avatarUri ->
                    repository.register(email, password, username, avatarUri) { ok, msg ->
                        message = msg
                        if (ok) {
                            repository.refreshCurrentUser { _, _ -> }
                            loggedIn = true
                            screen = Screen.Home
                        }
                    }
                },
                onGoogleLogin = { token ->
                    repository.loginWithGoogle(token) { ok, msg ->
                        message = msg
                        if (ok) {
                            repository.refreshCurrentUser { _, _ -> }
                            loggedIn = true
                            screen = Screen.Home
                        }
                    }
                }
            )
        } else {
            Scaffold(
                containerColor = Navy900,
                bottomBar = {
                    NavigationBar(containerColor = Navy800) {
                        Screen.entries.forEach { item ->
                            NavigationBarItem(
                                selected = screen == item,
                                onClick = { screen = item },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (screen) {
                        Screen.Home -> HomeScreen(data)
                        Screen.Cars -> CarsScreen(data, repository)
                        Screen.Publish -> PublishScreen(data, repository)
                        Screen.Explore -> ExploreScreen(data)
                        Screen.Profile -> ProfileScreen(
                            data,
                            repository,
                            onLogout = {
                                data = CarInsData()
                                message = ""
                                screen = Screen.Home
                                loggedIn = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginScreen(
    message: String,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String?) -> Unit,
    onGoogleLogin: (String) -> Unit
) {
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("steven_tuning") }
    var avatarUri by remember { mutableStateOf<String?>(null) }
    var registerMode by remember { mutableStateOf(false) }
    var localMessage by remember { mutableStateOf("") }
    val googleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val token = account.idToken
            if (token.isNullOrBlank()) {
                localMessage = "Falta configurar SHA-1 y volver a descargar google-services.json"
            } else {
                onGoogleLogin(token)
            }
        } catch (_: ApiException) {
            localMessage = "No se pudo iniciar sesion con Google"
        }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        avatarUri = uri?.toString()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Navy900, Color(0xFF111827), Navy800)))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LogoHeader()
            Text(
                text = if (registerMode) "Crea tu cuenta" else "Bienvenido a CarIns",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Conectado a Firebase",
                color = Cyan,
                fontWeight = FontWeight.SemiBold
            )
            if (registerMode) {
                CarInsTextField(username, { username = it }, "Nombre de usuario")
                ImagePickerBox(
                    imageUri = avatarUri,
                    onPickImage = { avatarPicker.launch("image/*") },
                    title = "Foto de perfil"
                )
            }
            CarInsTextField(email, { email = it }, "Correo electronico")
            CarInsTextField(password, { password = it }, "Contrasena", password = true)
            Button(
                onClick = {
                    if (registerMode) onRegister(email, password, username, avatarUri) else onLogin(email, password)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Pink)
            ) {
                Text(if (registerMode) "Crear cuenta" else "Iniciar sesion")
            }
            OutlinedButton(
                onClick = {
                    val clientIdResource = context.resources.getIdentifier(
                        "default_web_client_id",
                        "string",
                        context.packageName
                    )
                    val webClientId = if (clientIdResource == 0) "" else context.getString(clientIdResource)
                    if (webClientId.isBlank()) {
                        localMessage = "Descarga otra vez google-services.json despues de poner la SHA-1"
                    } else {
                        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                            .requestIdToken(webClientId)
                            .requestEmail()
                            .build()
                        googleLauncher.launch(GoogleSignIn.getClient(context, options).signInIntent)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, Color.White)
            ) {
                Text("Continuar con Google", color = Color.White)
            }
            TextButton(onClick = { registerMode = !registerMode }) {
                Text(if (registerMode) "Ya tengo cuenta" else "Registrarme", color = Cyan)
            }
            val visibleMessage = localMessage.ifBlank { message }
            if (visibleMessage.isNotBlank()) {
                Text(visibleMessage, color = Color(0xFFE5E7EB))
            }
        }
    }
}

@Composable
private fun HomeScreen(data: CarInsData) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Header("Inicio", "Publicaciones de todos los usuarios")
        }
        items(data.posts, key = { it.id }) { post ->
            PostCard(post, data)
        }
    }
}

@Composable
private fun CarsScreen(data: CarInsData, repository: CarInsRepository) {
    val myCars = data.cars.filter { it.userId == data.currentUser.id }
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var carDescription by remember { mutableStateOf("") }
    val pendingMods = remember { mutableStateListOf(ModificationDraft()) }
    var editingCarId by remember { mutableStateOf<String?>(null) }
    var currentImageUrl by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri?.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Header("Mis coches", "Crea, edita o borra tus coches") }
        item {
            FormCard {
                if (editingCarId != null) {
                    Text("Editando coche", color = Pink, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CarInsTextField(brand, { brand = it }, "Marca", Modifier.weight(1f))
                    CarInsTextField(model, { model = it }, "Modelo", Modifier.weight(1f))
                }
                CarInsTextField(year, { year = it }, "Ano")
                CarInsTextField(carDescription, { carDescription = it }, "Descripcion del coche")
                ImagePickerBox(
                    imageUri = selectedImageUri,
                    onPickImage = { imagePicker.launch("image/*") },
                    title = "Foto del coche"
                )
                Text("Modificaciones", color = Color.White, fontWeight = FontWeight.Bold)
                pendingMods.forEachIndexed { index, modification ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Navy700).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Modificacion ${index + 1}", color = Color(0xFFCBD5E1), fontWeight = FontWeight.SemiBold)
                        CarInsTextField(
                            modification.name,
                            { pendingMods[index] = modification.copy(name = it) },
                            "Nombre del producto"
                        )
                        CarInsTextField(
                            modification.productUrl,
                            { pendingMods[index] = modification.copy(productUrl = it) },
                            "Enlace del producto"
                        )
                        CarInsTextField(
                            modification.price,
                            { pendingMods[index] = modification.copy(price = it) },
                            "Precio"
                        )
                        if (pendingMods.size > 1) {
                            TextButton(onClick = { pendingMods.removeAt(index) }) {
                                Text("Quitar", color = Pink)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        pendingMods.add(ModificationDraft())
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Anadir modificacion", color = Color.White) }
                Button(
                    onClick = {
                        if (brand.isNotBlank() && model.isNotBlank()) {
                            val mods = pendingMods
                                .filter { it.name.isNotBlank() || it.productUrl.isNotBlank() || it.price.isNotBlank() }
                                .map {
                                    Modification(
                                        id = it.id,
                                        name = it.name.ifBlank { "Modificacion" },
                                        description = it.name,
                                        productUrl = normalizeProductUrl(it.productUrl),
                                        price = it.price.toDoubleOrNull() ?: 0.0
                                    )
                                }
                            val carToSave = Car(
                                id = editingCarId.orEmpty(),
                                userId = data.currentUser.id,
                                brand = brand,
                                model = model,
                                year = year,
                                description = carDescription,
                                imageUrl = currentImageUrl
                            )
                            val onSaved: (Boolean, String) -> Unit = { ok, msg ->
                                message = msg
                                if (ok) {
                                    brand = ""; model = ""; year = ""; carDescription = ""; currentImageUrl = ""
                                    pendingMods.clear(); pendingMods.add(ModificationDraft())
                                    selectedImageUri = null; editingCarId = null
                                }
                            }
                            if (editingCarId == null) {
                                repository.addCar(carToSave, selectedImageUri, mods, onSaved)
                            } else {
                                repository.updateCar(carToSave, selectedImageUri, mods, onSaved)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan)
                ) { Text(if (editingCarId == null) "Guardar coche" else "Actualizar coche", color = Navy900) }
                if (editingCarId != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                brand = ""; model = ""; year = ""; carDescription = ""; currentImageUrl = ""
                                pendingMods.clear(); pendingMods.add(ModificationDraft())
                                selectedImageUri = null; editingCarId = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancelar", color = Color.White) }
                        Button(
                            onClick = {
                                editingCarId?.let { carId ->
                                    repository.deleteCar(carId) { ok, msg ->
                                        message = msg
                                        if (ok) {
                                            brand = ""; model = ""; year = ""; carDescription = ""; currentImageUrl = ""
                                            pendingMods.clear(); pendingMods.add(ModificationDraft())
                                            selectedImageUri = null; editingCarId = null
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                        ) { Text("Borrar") }
                    }
                }
                if (message.isNotBlank()) Text(message, color = Color(0xFFE5E7EB))
            }
        }
        items(myCars, key = { it.id })  { car ->
            val carMods = data.modifications.filter { it.carId == car.id }.distinctBy { it.id }
            CarCard(
                car = car,
                modifications = carMods,
                onClick = {
                    editingCarId = car.id
                    brand = car.brand
                    model = car.model
                    year = car.year
                    carDescription = car.description
                    currentImageUrl = car.imageUrl
                    selectedImageUri = null
                    pendingMods.clear()
                    pendingMods.addAll(
                        carMods.map {
                            ModificationDraft(
                                id = it.id,
                                name = it.name,
                                productUrl = it.productUrl,
                                price = if (it.price == 0.0) "" else it.price.toString()
                            )
                        }.ifEmpty { listOf(ModificationDraft()) }
                    )
                }
            )
        }
    }
}

@Composable
private fun PublishScreen(data: CarInsData, repository: CarInsRepository) {
    val myCars = data.cars.filter { it.userId == data.currentUser.id }
    var description by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<String?>(null) }
    var selectedCarId by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri?.toString()
    }

    LaunchedEffect(myCars) {
        if (selectedCarId.isBlank() || myCars.none { it.id == selectedCarId }) {
            selectedCarId = myCars.firstOrNull()?.id.orEmpty()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Header("Subir publicacion", "Elige uno de tus coches guardados") }
        item {
            FormCard {
                Text("Seleccionar coche", color = Color.White, fontWeight = FontWeight.Bold)
                if (myCars.isEmpty()) {
                    Text("Primero anade un coche en la pantalla Mis coches.", color = Color(0xFFCBD5E1))
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(myCars) { car ->
                            FilterChip(
                                selected = selectedCarId == car.id,
                                onClick = { selectedCarId = car.id },
                                label = { Text(car.title) }
                            )
                        }
                    }
                }
                CarInsTextField(description, { description = it }, "Descripcion")
                ImagePickerBox(
                    imageUri = selectedImageUri,
                    onPickImage = { imagePicker.launch("image/*") },
                    title = "Foto de la publicacion"
                )
                Button(
                    onClick = {
                        if (description.isNotBlank() && selectedCarId.isNotBlank()) {
                            repository.addPost(
                                description = description,
                                carId = selectedCarId,
                                imageUri = selectedImageUri,
                                modifications = emptyList()
                            ) { ok, msg ->
                                message = msg
                                if (ok) {
                                    description = ""; selectedImageUri = null
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) { Text("Publicar") }
                if (message.isNotBlank()) Text(message, color = Color(0xFFE5E7EB))
            }
        }
    }
}

@Composable
private fun ExploreScreen(data: CarInsData) {
    var query by remember { mutableStateOf("") }
    val posts = if (query.isBlank()) {
        emptyList()
    } else {
        data.posts.filter { post ->
            val car = data.cars.firstOrNull { it.id == post.carId }
            val user = data.users.firstOrNull { it.id == post.userId }
            val modsText = modificationsForPost(post, data).joinToString(" ") { "${it.name} ${it.productUrl} ${it.price}" }
            post.description.contains(query, ignoreCase = true) ||
                car?.title?.contains(query, ignoreCase = true) == true ||
                user?.username?.contains(query, ignoreCase = true) == true ||
                modsText.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Header("Explorar", "Publicaciones de todos los usuarios")
            Spacer(Modifier.height(10.dp))
            CarInsTextField(query, { query = it }, "Buscar por coche, usuario o descripcion")
        }
        if (query.isBlank()) {
            item {
                Text("Busca por modelo, descripcion, usuario o modificacion.", color = Color(0xFF94A3B8))
            }
        }
        items(posts, key = { it.id }) { post -> PostCard(post, data) }
    }
}

@Composable
private fun ProfileScreen(data: CarInsData, repository: CarInsRepository, onLogout: () -> Unit) {
    val user = data.currentUser
    var editingPostId by remember { mutableStateOf<String?>(null) }
    var editDescription by remember { mutableStateOf("") }
    var editImageUri by remember { mutableStateOf<String?>(null) }
    var editMessage by remember { mutableStateOf("") }
    var profileName by remember(user.id, user.name) { mutableStateOf(user.name) }
    var profileAvatarUri by remember { mutableStateOf<String?>(null) }
    var profileMessage by remember { mutableStateOf("") }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        editImageUri = uri?.toString()
    }
    val profileAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        profileAvatarUri = uri?.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Header("Perfil", "@${user.username}")
            Card(colors = CardDefaults.cardColors(containerColor = Navy800), shape = RoundedCornerShape(8.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clickable { profileAvatarPicker.launch("image/*") }) {
                            Avatar(profileAvatarUri ?: user.avatarUrl)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(user.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        }
                    }
                    CarInsTextField(profileName, { profileName = it }, "Nombre")
                    Button(
                        onClick = {
                            repository.updateProfile(profileName, profileAvatarUri) { ok, msg ->
                                profileMessage = msg
                                if (ok) profileAvatarUri = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan)
                    ) { Text("Guardar perfil", color = Navy900) }
                    if (profileMessage.isNotBlank()) Text(profileMessage, color = Color(0xFFE5E7EB))
                    Text(
                        "${data.cars.count { it.userId == user.id }} coches guardados - ${data.posts.count { it.userId == user.id }} publicaciones",
                        color = Color(0xFFCBD5E1),
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = {
                            repository.logout()
                            profileAvatarUri = null
                            profileMessage = ""
                            onLogout()
                        },
                        border = BorderStroke(1.dp, Pink)
                    ) { Text("Cerrar sesion", color = Pink) }
                }
            }
        }
        items(data.posts.filter { it.userId == user.id }, key = { it.id }) { post ->
            if (editingPostId == post.id) {
                FormCard {
                    Text("Editar publicacion", color = Pink, fontWeight = FontWeight.Bold)
                    CarInsTextField(editDescription, { editDescription = it }, "Descripcion")
                    ImagePickerBox(
                        imageUri = editImageUri ?: post.imageUrl,
                        onPickImage = { imagePicker.launch("image/*") },
                        title = "Cambiar foto"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                editingPostId = null
                                editDescription = ""
                                editImageUri = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancelar", color = Color.White) }
                        Button(
                            onClick = {
                                repository.deletePost(post.id) { ok, msg ->
                                    editMessage = msg
                                    if (ok) {
                                        editingPostId = null
                                        editDescription = ""
                                        editImageUri = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                        ) { Text("Borrar") }
                    }
                    Button(
                        onClick = {
                            repository.updatePost(
                                post = post.copy(description = editDescription),
                                imageUri = editImageUri
                            ) { ok, msg ->
                                editMessage = msg
                                if (ok) {
                                    editingPostId = null
                                    editDescription = ""
                                    editImageUri = null
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan)
                    ) { Text("Guardar cambios", color = Navy900) }
                    if (editMessage.isNotBlank()) Text(editMessage, color = Color(0xFFE5E7EB))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostCard(post, data)
                    OutlinedButton(
                        onClick = {
                            editingPostId = post.id
                            editDescription = post.description
                            editImageUri = null
                            editMessage = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Editar publicacion", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = Cyan, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LogoHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Pink, Orange))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Column {
            Text("CARINS", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("Red social de coches", color = Cyan, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Stories(cars: List<Car>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 14.dp)) {
        items(cars, key = { it.id }) { car ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(82.dp)) {
                AsyncImage(
                    model = car.imageUrl,
                    contentDescription = car.title,
                    modifier = Modifier.size(68.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                Text(car.model, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PostCard(post: Post, data: CarInsData) {
    val context = LocalContext.current
    val user = data.users.firstOrNull { it.id == post.userId } ?: UserProfile(username = "usuario")
    val car = data.cars.firstOrNull { it.id == post.carId }
    val modifications = modificationsForPost(post, data)

    Card(colors = CardDefaults.cardColors(containerColor = Navy800), shape = RoundedCornerShape(8.dp)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(user.avatarUrl, 42)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(user.username, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(car?.title ?: "Coche", color = Color(0xFF94A3B8), fontSize = 13.sp)
                }
                Text(post.date.take(10), color = Color(0xFF94A3B8), fontSize = 12.sp)
            }
            AsyncImage(
                model = post.imageUrl,
                contentDescription = post.description,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.35f).background(Navy700),
                contentScale = ContentScale.Crop
            )
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(post.description, color = Color.White)
                modifications.forEach { mod ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF163123)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = Color(0xFF86EFAC))
                            Spacer(Modifier.width(8.dp))
                            Text("${mod.name} - ${mod.price.toInt()} EUR", color = Color(0xFFDCFCE7), fontWeight = FontWeight.SemiBold)
                        }
                        if (mod.productUrl.isNotBlank()) {
                            val productUrl = mod.productUrl.trim()
                            val browserUrl = if (productUrl.startsWith("http://") || productUrl.startsWith("https://")) {
                                productUrl
                            } else {
                                "https://$productUrl"
                            }
                            Text(
                                productUrl,
                                color = Cyan,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(browserUrl))
                                    context.startActivity(intent)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun modificationsForPost(post: Post, data: CarInsData): List<Modification> {
    return (post.modifications + data.modifications.filter { it.carId == post.carId || it.postId == post.id })
        .distinctBy { mod ->
            mod.id.ifBlank { "${mod.carId}|${mod.postId}|${mod.name}|${mod.productUrl}|${mod.price}" }
        }
}

@Composable
private fun CarCard(car: Car, modifications: List<Modification> = emptyList(), onClick: (() -> Unit)? = null) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Navy800),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(enabled = onClick != null) { onClick?.invoke() }
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = car.imageUrl,
                contentDescription = car.title,
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(8.dp)).background(Navy700),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(car.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(car.year.ifBlank { "Ano sin indicar" }, color = Cyan)
                Text(car.description.ifBlank { "Sin descripcion" }, color = Color(0xFFCBD5E1), maxLines = 2, overflow = TextOverflow.Ellipsis)
                modifications.firstOrNull()?.let { mod ->
                    Text("${mod.name} - ${mod.price.toInt()} EUR", color = Color(0xFFDCFCE7), fontSize = 13.sp)
                }
                if (onClick != null) {
                    Text("Toca para editar o borrar", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ImagePickerBox(imageUri: String?, onPickImage: () -> Unit, title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Navy700)
                .clickable(onClick = onPickImage),
            contentAlignment = Alignment.Center
        ) {
            if (imageUri.isNullOrBlank()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Cyan, modifier = Modifier.size(42.dp))
                    Text("Seleccionar imagen del movil", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            } else {
                AsyncImage(
                    model = imageUri,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
            Text(if (imageUri.isNullOrBlank()) "Elegir imagen" else "Cambiar imagen", color = Color.White)
        }
    }
}

@Composable
private fun Avatar(url: String, size: Int = 58) {
    AsyncImage(
        model = url,
        contentDescription = null,
        modifier = Modifier.size(size.dp).clip(CircleShape).background(Navy700),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun Stat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = Color(0xFF94A3B8), fontSize = 12.sp)
    }
}

@Composable
private fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Navy800), shape = RoundedCornerShape(8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

private fun normalizeProductUrl(url: String): String {
    val cleanUrl = url.trim()
    return when {
        cleanUrl.isBlank() -> ""
        cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://") -> cleanUrl
        cleanUrl.startsWith("tps://") -> "ht$cleanUrl"
        cleanUrl.startsWith("www.") -> "https://$cleanUrl"
        else -> "https://$cleanUrl"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarInsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    )
}

private val Navy900 = Color(0xFF07111F)
private val Navy800 = Color(0xFF101B2E)
private val Navy700 = Color(0xFF172338)
private val Cyan = Color(0xFF22D3EE)
private val Pink = Color(0xFFEC4899)
private val Orange = Color(0xFFF97316)

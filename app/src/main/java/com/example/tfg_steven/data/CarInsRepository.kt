package com.example.tfg_steven.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.tfg_steven.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONObject

interface CarInsRepository {
    fun login(email: String, password: String, onResult: (Boolean, String) -> Unit)
    fun loginWithGoogle(idToken: String, onResult: (Boolean, String) -> Unit)
    fun register(email: String, password: String, username: String, avatarUri: String? = null, onResult: (Boolean, String) -> Unit)
    fun logout()
    fun observe(onData: (CarInsData) -> Unit)
    fun refreshCurrentUser(onResult: (Boolean, String) -> Unit = { _, _ -> })
    fun updateProfile(name: String, avatarUri: String? = null, onResult: (Boolean, String) -> Unit = { _, _ -> })
    fun addCar(
        car: Car,
        imageUri: String? = null,
        modifications: List<Modification> = emptyList(),
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    )
    fun updateCar(
        car: Car,
        imageUri: String? = null,
        modifications: List<Modification> = emptyList(),
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    )
    fun deleteCar(carId: String, onResult: (Boolean, String) -> Unit = { _, _ -> })
    fun addPost(
        description: String,
        carId: String,
        imageUri: String? = null,
        modifications: List<Modification>,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    )
    fun updatePost(
        post: Post,
        imageUri: String? = null,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    )
    fun deletePost(postId: String, onResult: (Boolean, String) -> Unit = { _, _ -> })
}

fun createCarInsRepository(context: Context): CarInsRepository {
    FirebaseApp.initializeApp(context)
    return FirebaseCarInsRepository(context.applicationContext)
}

class FirebaseCarInsRepository(private val context: Context) : CarInsRepository {
    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference
    private var listener: ((CarInsData) -> Unit)? = null
    private var databaseListener: ValueEventListener? = null
    private var cachedData = CarInsData()

    override fun login(email: String, password: String, onResult: (Boolean, String) -> Unit) {
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                refreshCurrentUser { _, _ -> onResult(true, "Sesion iniciada") }
            } else {
                onResult(false, task.exception?.localizedMessage ?: "No se pudo iniciar sesion")
            }
        }
    }

    override fun loginWithGoogle(idToken: String, onResult: (Boolean, String) -> Unit) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential).addOnCompleteListener { task ->
            val firebaseUser = auth.currentUser
            if (task.isSuccessful && firebaseUser != null) {
                val user = UserProfile(
                    id = firebaseUser.uid,
                    username = firebaseUser.email?.substringBefore("@") ?: "usuario_google",
                    name = firebaseUser.displayName ?: "Usuario de Google",
                    avatarUrl = firebaseUser.photoUrl?.toString().orEmpty()
                )
                database.child("usuarios").child(firebaseUser.uid).setValue(user)
                    .addOnSuccessListener {
                        refreshCurrentUser { _, _ -> onResult(true, "Sesion iniciada con Google") }
                    }
                    .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo guardar el usuario") }
            } else {
                onResult(false, task.exception?.localizedMessage ?: "No se pudo iniciar con Google")
            }
        }
    }

    override fun register(email: String, password: String, username: String, avatarUri: String?, onResult: (Boolean, String) -> Unit) {
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener { task ->
            val uid = auth.currentUser?.uid.orEmpty()
            if (task.isSuccessful && uid.isNotBlank()) {
                val saveUser: (String) -> Unit = { avatarUrl ->
                    val user = UserProfile(
                        id = uid,
                        username = username,
                        name = username,
                        avatarUrl = avatarUrl
                    )
                    database.child("usuarios").child(uid).setValue(user)
                        .addOnSuccessListener {
                            refreshCurrentUser { _, _ -> onResult(true, "Cuenta creada correctamente") }
                        }
                        .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo guardar el usuario") }
                }
                uploadImageIfNeeded(avatarUri, "", saveUser, onResult)
            } else {
                onResult(false, task.exception?.localizedMessage ?: "No se pudo crear la cuenta")
            }
        }
    }

    override fun logout() {
        auth.signOut()
        cachedData = CarInsData()
        listener?.invoke(cachedData)
    }

    override fun refreshCurrentUser(onResult: (Boolean, String) -> Unit) {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            onResult(false, "No hay usuario autenticado")
            return
        }
        database.get()
            .addOnSuccessListener { snapshot ->
                val users = snapshot.child("usuarios").children.mapNotNull { it.getValue(UserProfile::class.java) }
                val user = users.firstOrNull { it.id == uid }
                if (user != null) {
                    cachedData = snapshot.toCarInsData(user)
                    listener?.invoke(cachedData)
                    onResult(true, "Usuario cargado")
                } else {
                    val firebaseUser = auth.currentUser
                    val newUser = UserProfile(
                        id = uid,
                        username = firebaseUser?.email?.substringBefore("@") ?: "usuario",
                        name = firebaseUser?.displayName ?: firebaseUser?.email?.substringBefore("@") ?: "Usuario",
                        avatarUrl = firebaseUser?.photoUrl?.toString().orEmpty()
                    )
                    database.child("usuarios").child(uid).setValue(newUser)
                        .addOnSuccessListener {
                            cachedData = snapshot.toCarInsData(newUser).copy(users = users + newUser)
                            listener?.invoke(cachedData)
                            onResult(true, "Usuario creado")
                        }
                        .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo crear usuario") }
                }
            }
            .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo cargar usuario") }
    }

    override fun updateProfile(name: String, avatarUri: String?, onResult: (Boolean, String) -> Unit) {
        val current = cachedData.currentUser
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            onResult(false, "No hay usuario autenticado")
            return
        }
        val saveProfile: (String) -> Unit = { avatarUrl ->
            val updated = current.copy(
                id = uid,
                name = name,
                username = current.username.ifBlank { name },
                avatarUrl = avatarUrl.ifBlank { current.avatarUrl }
            )
            database.child("usuarios").child(uid).setValue(updated)
                .addOnSuccessListener { onResult(true, "Perfil actualizado correctamente") }
                .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo actualizar el perfil") }
        }
        uploadImageIfNeeded(avatarUri, current.avatarUrl, saveProfile, onResult)
    }

    override fun observe(onData: (CarInsData) -> Unit) {
        listener = onData
        databaseListener?.let { database.removeEventListener(it) }
        databaseListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val uid = auth.currentUser?.uid.orEmpty()
                cachedData = snapshot.toCarInsData(UserProfile(id = uid))
                onData(cachedData)
            }

            override fun onCancelled(error: DatabaseError) {
                onData(cachedData)
            }
        }
        database.addValueEventListener(databaseListener as ValueEventListener)
    }

    private fun DataSnapshot.toCarInsData(fallbackUser: UserProfile): CarInsData {
        val users = child("usuarios").children.mapNotNull { it.getValue(UserProfile::class.java) }
        val cars = child("coches").children.mapNotNull { it.getValue(Car::class.java) }
        val modifications = child("modificaciones").children.mapNotNull { it.getValue(Modification::class.java) }
        val posts = child("publicaciones").children.mapNotNull { postSnapshot ->
            postSnapshot.getValue(Post::class.java)?.let { post ->
                val carImage = cars.firstOrNull { it.id == post.carId }?.imageUrl.orEmpty()
                val finalImage = post.imageUrl.ifBlank { carImage }
                post.copy(
                    imageUrl = finalImage,
                    modifications = modifications.filter { it.carId == post.carId || it.postId == post.id }
                )
            }
        }.filter { post ->
            post.imageUrl.isNotBlank() && cars.any { it.id == post.carId }
        }.sortedByDescending { it.date }

        val uid = auth.currentUser?.uid.orEmpty()
        val current = users.firstOrNull { it.id == uid } ?: fallbackUser
        return CarInsData(currentUser = current, users = users, cars = cars, posts = posts, modifications = modifications)
    }

    override fun addCar(
        car: Car,
        imageUri: String?,
        modifications: List<Modification>,
        onResult: (Boolean, String) -> Unit
    ) {
        val uid = auth.currentUser?.uid ?: cachedData.currentUser.id
        if (uid.isBlank()) {
            onResult(false, "No hay usuario autenticado")
            return
        }
        val id = database.child("coches").push().key ?: UUID.randomUUID().toString()
        val saveCar: (String) -> Unit = { finalImageUrl ->
            database.child("coches").child(id).setValue(car.copy(id = id, userId = uid, imageUrl = finalImageUrl))
                .addOnSuccessListener {
                    modifications.forEach { modification ->
                        val modId = database.child("modificaciones").push().key ?: UUID.randomUUID().toString()
                        database.child("modificaciones").child(modId).setValue(modification.copy(id = modId, carId = id))
                    }
                    onResult(true, "Coche guardado correctamente")
                }
                .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo guardar el coche") }
        }

        uploadImageIfNeeded(imageUri, car.imageUrl, saveCar, onResult)
    }

    override fun updateCar(
        car: Car,
        imageUri: String?,
        modifications: List<Modification>,
        onResult: (Boolean, String) -> Unit
    ) {
        val uid = auth.currentUser?.uid ?: cachedData.currentUser.id
        if (uid.isBlank()) {
            onResult(false, "No hay usuario autenticado")
            return
        }
        val saveCar: (String) -> Unit = { finalImageUrl ->
            database.child("coches").child(car.id).setValue(car.copy(userId = uid, imageUrl = finalImageUrl))
                .addOnSuccessListener {
                    val currentModIds = cachedData.modifications
                        .filter { it.carId == car.id }
                        .map { it.id }

                    currentModIds.forEach { database.child("modificaciones").child(it).removeValue() }
                    modifications.forEach { modification ->
                        val modId = database.child("modificaciones").push().key ?: UUID.randomUUID().toString()
                        database.child("modificaciones").child(modId).setValue(modification.copy(id = modId, carId = car.id))
                    }
                    onResult(true, "Coche actualizado correctamente")
                }
                .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo actualizar el coche") }
        }

        uploadImageIfNeeded(imageUri, car.imageUrl, saveCar, onResult)
    }

    override fun deleteCar(carId: String, onResult: (Boolean, String) -> Unit) {
        val postsToDelete = cachedData.posts.filter { it.carId == carId }
        val modificationsToDelete = postsToDelete.flatMap { it.modifications }.map { it.id }
        database.child("coches").child(carId).removeValue()
            .addOnSuccessListener {
                postsToDelete.forEach { database.child("publicaciones").child(it.id).removeValue() }
                modificationsToDelete.forEach { database.child("modificaciones").child(it).removeValue() }
                onResult(true, "Coche eliminado correctamente")
            }
            .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo eliminar el coche") }
    }

    override fun addPost(
        description: String,
        carId: String,
        imageUri: String?,
        modifications: List<Modification>,
        onResult: (Boolean, String) -> Unit
    ) {
        val uid = auth.currentUser?.uid ?: cachedData.currentUser.id
        if (uid.isBlank()) {
            onResult(false, "No hay usuario autenticado")
            return
        }
        val postId = database.child("publicaciones").push().key ?: UUID.randomUUID().toString()

        val savePost: (String) -> Unit = { finalImageUrl ->
            val carMods = cachedData.modifications.filter { it.carId == carId }
            val post = Post(
                id = postId,
                userId = uid,
                carId = carId,
                description = description,
                imageUrl = finalImageUrl,
                date = today(),
                modifications = carMods
            )
            database.child("publicaciones").child(postId).setValue(post)
                .addOnSuccessListener {
                    modifications.forEach { modification ->
                        val id = database.child("modificaciones").push().key ?: UUID.randomUUID().toString()
                        database.child("modificaciones").child(id).setValue(modification.copy(id = id, postId = postId, carId = carId))
                    }
                    onResult(true, "Publicacion subida correctamente")
                }
                .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo publicar") }
        }

        val fallbackImage = cachedData.cars.firstOrNull { it.id == carId }?.imageUrl.orEmpty()
        uploadImageIfNeeded(imageUri, fallbackImage, savePost, onResult)
    }

    override fun updatePost(post: Post, imageUri: String?, onResult: (Boolean, String) -> Unit) {
        val savePost: (String) -> Unit = { finalImageUrl ->
            database.child("publicaciones").child(post.id).setValue(post.copy(imageUrl = finalImageUrl))
                .addOnSuccessListener { onResult(true, "Publicacion actualizada correctamente") }
                .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo actualizar la publicacion") }
        }
        uploadImageIfNeeded(imageUri, post.imageUrl, savePost, onResult)
    }

    override fun deletePost(postId: String, onResult: (Boolean, String) -> Unit) {
        database.child("publicaciones").child(postId).removeValue()
            .addOnSuccessListener { onResult(true, "Publicacion eliminada correctamente") }
            .addOnFailureListener { onResult(false, it.localizedMessage ?: "No se pudo eliminar la publicacion") }
    }

    private fun uploadImageIfNeeded(
        imageUri: String?,
        fallbackUrl: String,
        onUrlReady: (String) -> Unit,
        onResult: (Boolean, String) -> Unit
    ) {
        if (imageUri.isNullOrBlank()) {
            onUrlReady(fallbackUrl)
            return
        }

        Thread {
            runCatching {
                val uri = Uri.parse(imageUri)
                val bitmap = context.contentResolver.openInputStream(uri).use { input ->
                    BitmapFactory.decodeStream(input)
                } ?: error("No se pudo leer la imagen")
                val base64Image = bitmap.toCompressedBase64()
                val imageUrl = uploadBase64ToImgBB(base64Image)
                onUrlReady(imageUrl)
            }.onFailure {
                onResult(false, "No se pudo subir la imagen a ImgBB")
            }
        }.start()
    }

    private fun uploadBase64ToImgBB(base64Image: String): String {
        val apiKey = BuildConfig.IMGBB_API_KEY
        require(apiKey.isNotBlank()) { "Falta la API key de ImgBB" }

        val body = "key=${URLEncoder.encode(apiKey, "UTF-8")}" +
            "&image=${URLEncoder.encode(base64Image, "UTF-8")}"

        val connection = (URL("https://api.imgbb.com/1/upload").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }

        OutputStreamWriter(connection.outputStream).use { writer ->
            writer.write(body)
        }

        val responseCode = connection.responseCode
        val response = if (responseCode in 200..299) {
            connection.inputStream.bufferedReader().use { it.readText() }
        } else {
            connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        }

        val json = JSONObject(response)
        if (!json.optBoolean("success")) error("ImgBB no acepto la imagen")
        return json.getJSONObject("data").getString("url")
    }
}

private fun Bitmap.toCompressedBase64(): String {
    val maxSide = 650
    val scale = minOf(maxSide.toFloat() / width, maxSide.toFloat() / height, 1f)
    val finalBitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(this, (width * scale).toInt(), (height * scale).toInt(), true)
    } else {
        this
    }
    val output = ByteArrayOutputStream()
    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 50, output)
    return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
}

private fun today(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

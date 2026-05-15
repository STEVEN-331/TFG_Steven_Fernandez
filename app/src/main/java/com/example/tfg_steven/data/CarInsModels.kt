package com.example.tfg_steven.data

data class UserProfile(
    val id: String = "",
    val username: String = "",
    val name: String = "",
    val avatarUrl: String = ""
)

data class Car(
    val id: String = "",
    val userId: String = "",
    val brand: String = "",
    val model: String = "",
    val year: String = "",
    val description: String = "",
    val imageUrl: String = ""
) {
    val title: String
        get() = "$brand $model".trim()
}

data class Modification(
    val id: String = "",
    val postId: String = "",
    val carId: String = "",
    val name: String = "",
    val description: String = "",
    val productUrl: String = "",
    val price: Double = 0.0,
    val brand: String = ""
)

data class Post(
    val id: String = "",
    val userId: String = "",
    val carId: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val date: String = "",
    val modifications: List<Modification> = emptyList()
)

data class CarInsData(
    val currentUser: UserProfile = UserProfile(),
    val users: List<UserProfile> = emptyList(),
    val cars: List<Car> = emptyList(),
    val posts: List<Post> = emptyList(),
    val modifications: List<Modification> = emptyList()
)

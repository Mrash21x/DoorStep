package com.example.myapplication

import java.io.Serializable

data class User(
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val points: Int = 0,
    val photoUrl: String = ""
) : Serializable
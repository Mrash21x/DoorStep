package com.example.myapplication

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.myapplication.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class SignUpActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        auth.signOut() // Ensure no old login session

        // ---- Link UI elements ----
        val nameField = findViewById<EditText>(R.id.nameInput)
        val emailField = findViewById<EditText>(R.id.etEmail)
        val passwordField = findViewById<EditText>(R.id.etPassword)
        val phoneField = findViewById<EditText>(R.id.phoneInput)
        val btnSignup = findViewById<Button>(R.id.btnSignup)
        val loginText = findViewById<TextView>(R.id.textLogin)

        // ---- Gradient for "DoorStep" in slogan ----
        val fullText = "Good food. At your door. DoorStep, at your service"
        val targetWord = "DoorStep"
        val start = fullText.indexOf(targetWord)
        val end = start + targetWord.length

        // ---- Go to Login ----
        loginText.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }

        // ---- SIGN UP ----
        btnSignup.setOnClickListener {
            val fullName = nameField.text.toString().trim()
            val email = emailField.text.toString().trim()
            val password = passwordField.text.toString().trim()
            val phone = phoneField.text.toString().trim()

            if (fullName.isEmpty() || email.isEmpty() || password.isEmpty() || phone.isEmpty()) {
                Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.length < 6) {
                Toast.makeText(this, "Password should be at least 6 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Directly create user with Firebase Auth - it will fail if email already exists
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { authTask ->
                    if (authTask.isSuccessful) {
                        // User created successfully, now save to Realtime Database
                        val userId = auth.currentUser?.uid ?: ""

                        // Create User object with UID (without password for security)
                        val user = User(
                            uid = userId,
                            fullName = fullName,
                            email = email,
                            phone = phone
                        )

                        // Save user data under the UID from Firebase Auth
                        val usersRef = database.getReference("Users").child(userId)
                        usersRef.setValue(user)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Sign up successful!", Toast.LENGTH_SHORT).show()
                                startActivity(Intent(this, MainActivity::class.java))
                                finish()
                            }
                            .addOnFailureListener { databaseError ->
                                // If database save fails, delete the auth user to maintain consistency
                                auth.currentUser?.delete()
                                Toast.makeText(this, "Failed to save user data: ${databaseError.message}", Toast.LENGTH_SHORT).show()
                            }
                    } else {
                        // Handle authentication errors (including email already exists)
                        when {
                            authTask.exception?.message?.contains("email address is already in use") == true -> {
                                Toast.makeText(this, "This email is already registered", Toast.LENGTH_SHORT).show()
                            }
                            else -> {
                                Toast.makeText(this, "Authentication failed: ${authTask.exception?.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
        }
    }
}
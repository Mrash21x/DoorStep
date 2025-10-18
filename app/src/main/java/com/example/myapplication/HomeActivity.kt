package com.example.myapplication

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class HomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        initializeViews()
        setupClickListeners()
    }

    private fun initializeViews() {
        val welcomeText = findViewById<TextView>(R.id.tvWelcomeUser)
        val currentUser = auth.currentUser

        if (currentUser != null) {
            fetchUserNameFromDatabase(currentUser.uid, welcomeText)
        } else {
            redirectToLogin()
        }
    }

    private fun fetchUserNameFromDatabase(userId: String, welcomeText: TextView) {
        val userRef = database.getReference("Users").child(userId)

        userRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    val fullName = snapshot.child("fullName").getValue(String::class.java) ?: "User"
                    welcomeText.text = "Welcome, $fullName!"
                } else {
                    // Fallback to Firebase Auth data if database entry doesn't exist
                    val currentUser = auth.currentUser
                    val userName = currentUser?.displayName ?: currentUser?.email?.substringBefore("@") ?: "User"
                    welcomeText.text = "Welcome, $userName!"
                }
            }

            override fun onCancelled(error: DatabaseError) {
                val currentUser = auth.currentUser
                val userName = currentUser?.displayName ?: currentUser?.email?.substringBefore("@") ?: "User"
                welcomeText.text = "Welcome, $userName!"
                Toast.makeText(this@HomeActivity, "Failed to load user data", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setupClickListeners() {
        val logoutButton = findViewById<Button>(R.id.logoutButton)
        logoutButton.setOnClickListener {
            performLogout()
        }

        val profileIcon = findViewById<ImageView>(R.id.profileIcon)
        profileIcon.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            startActivity(intent)
        }
    }

    private fun performLogout() {
        auth.signOut()
        Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()
        redirectToLogin()
    }

    private fun redirectToLogin() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    override fun onBackPressed() {
        super.onBackPressed()
        moveTaskToBack(true)
    }
}
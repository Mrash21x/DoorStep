package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        initializeViews()
        setupClickListeners()
    }

    private fun initializeViews() {
        val currentUser = auth.currentUser
        val tvProfileUsername = findViewById<TextView>(R.id.tvProfileUsername)
        val tvProfileEmail = findViewById<TextView>(R.id.tvProfileEmail)
        val tvProfilePhone = findViewById<TextView>(R.id.tvProfilePhone)

        if (currentUser != null) {
            // Fetch user data from Firebase Database
            fetchUserDataFromDatabase(currentUser.uid, tvProfileUsername, tvProfileEmail, tvProfilePhone)
        } else {
            tvProfileUsername.text = "Username: Not available"
            tvProfileEmail.text = "Email: Not available"
            tvProfilePhone.text = "Phone: Not available"
        }
    }

    private fun fetchUserDataFromDatabase(
        userId: String,
        usernameView: TextView,
        emailView: TextView,
        phoneView: TextView
    ) {
        val userRef = database.getReference("Users").child(userId)

        userRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    // User data exists in database
                    val fullName = snapshot.child("fullName").getValue(String::class.java) ?: "Not set"
                    val email = snapshot.child("email").getValue(String::class.java) ?: "No email"
                    val phone = snapshot.child("phone").getValue(String::class.java) ?: "Not set"

                    usernameView.text = "Username: $fullName"
                    emailView.text = "Email: $email"
                    phoneView.text = "Phone: $phone"
                } else {
                    val currentUser = auth.currentUser
                    if (currentUser != null) {
                        displayUserInfoFromAuth(currentUser, usernameView, emailView, phoneView)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                // Fallback to Firebase Auth data if database read fails
                val currentUser = auth.currentUser
                if (currentUser != null) {
                    displayUserInfoFromAuth(currentUser, usernameView, emailView, phoneView)
                }
                Toast.makeText(this@ProfileActivity, "Failed to load user data", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun displayUserInfoFromAuth(
        user: com.google.firebase.auth.FirebaseUser,
        usernameView: TextView,
        emailView: TextView,
        phoneView: TextView
    ) {
        // Username (Display Name from Firebase Auth)
        val username = if (user.displayName.isNullOrEmpty()) {
            "Not set"
        } else {
            user.displayName
        }
        usernameView.text = "Username: $username"

        // Email
        val email = user.email ?: "No email"
        emailView.text = "Email: $email"

        // Phone Number
        val phoneNumber = if (user.phoneNumber.isNullOrEmpty()) {
            "Not set"
        } else {
            user.phoneNumber
        }
        phoneView.text = "Phone: $phoneNumber"
    }

    private fun setupClickListeners() {
        val backButton = findViewById<ImageButton>(R.id.backButton)
        backButton.setOnClickListener {
            finish()
        }

        // Add Edit Profile Button
        val editProfileButton = findViewById<Button>(R.id.btnEditProfile)
        editProfileButton.setOnClickListener {
            val intent = Intent(this, EditProfileActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh data when returning from EditProfileActivity
        initializeViews()
    }
}
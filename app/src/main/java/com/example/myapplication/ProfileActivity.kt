package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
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
        val tvProfilePoints = findViewById<TextView>(R.id.tvProfilePoints)
        val profileImageView = findViewById<ImageView>(R.id.profileImageView)

        if (currentUser != null) {
            // Fetch user data from Firebase Database including photo and points
            fetchUserDataFromDatabase(currentUser.uid, tvProfileUsername, tvProfileEmail, tvProfilePhone, tvProfilePoints, profileImageView)
        } else {
            tvProfileUsername.text = "Username: Not available"
            tvProfileEmail.text = "Email: Not available"
            tvProfilePhone.text = "Phone: Not available"
            tvProfilePoints.text = "Points: 0"
        }
    }

    private fun fetchUserDataFromDatabase(
        userId: String,
        usernameView: TextView,
        emailView: TextView,
        phoneView: TextView,
        pointsView: TextView,
        profileImageView: ImageView
    ) {
        val userRef = database.getReference("Buyers").child(userId)

        userRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    // User data exists in database
                    val fullName = snapshot.child("fullName").getValue(String::class.java) ?: "Not set"
                    val email = snapshot.child("email").getValue(String::class.java) ?: "No email"
                    val phone = snapshot.child("phoneNumber").getValue(String::class.java) ?: "Not set"
                    val points = snapshot.child("points").getValue(Int::class.java) ?: 0
                    val photoUrl = snapshot.child("photoUrl").getValue(String::class.java) ?: ""

                    usernameView.text = "Username: $fullName"
                    emailView.text = "Email: $email"
                    phoneView.text = "Phone: $phone"
                    pointsView.text = "Points: $points"

                    // Load profile photo using Glide
                    if (photoUrl.isNotEmpty()) {
                        Log.d("ProfileActivity", "Loading photo from URL: $photoUrl")
                        Glide.with(this@ProfileActivity)
                            .load(photoUrl)
                            .placeholder(R.drawable.ic_profile_placeholder)
                            .error(R.drawable.ic_profile_placeholder)
                            .circleCrop()
                            .into(profileImageView)
                    } else {
                        // Set default profile image if no photo URL
                        profileImageView.setImageResource(R.drawable.ic_profile_placeholder)
                        Log.d("ProfileActivity", "No photo URL found in database")
                    }
                } else {
                    Log.d("ProfileActivity", "User data not found in database")
                    val currentUser = auth.currentUser
                    if (currentUser != null) {
                        displayUserInfoFromAuth(currentUser, usernameView, emailView, phoneView, pointsView, profileImageView)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("ProfileActivity", "Database error: ${error.message}")
                // Fallback to Firebase Auth data if database read fails
                val currentUser = auth.currentUser
                if (currentUser != null) {
                    displayUserInfoFromAuth(currentUser, usernameView, emailView, phoneView, pointsView, profileImageView)
                }
                Toast.makeText(this@ProfileActivity, "Failed to load user data", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun displayUserInfoFromAuth(
        user: com.google.firebase.auth.FirebaseUser,
        usernameView: TextView,
        emailView: TextView,
        phoneView: TextView,
        pointsView: TextView,
        profileImageView: ImageView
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

        // Points (default to 0 for new users)
        pointsView.text = "Points: 0"

        // Profile photo from Firebase Auth (if available)
        user.photoUrl?.let { photoUrl ->
            Log.d("ProfileActivity", "Loading photo from Firebase Auth: $photoUrl")
            Glide.with(this)
                .load(photoUrl)
                .placeholder(R.drawable.ic_profile_placeholder)
                .error(R.drawable.ic_profile_placeholder)
                .circleCrop()
                .into(profileImageView)
        } ?: run {
            // Set default profile image if no photo URL
            profileImageView.setImageResource(R.drawable.ic_profile_placeholder)
            Log.d("ProfileActivity", "No photo URL found in Firebase Auth")
        }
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

        // Add click listener to profile image
        val profileImageView = findViewById<ImageView>(R.id.profileImageView)
        profileImageView.setOnClickListener {
            Toast.makeText(this, "Profile picture", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh data when returning from EditProfileActivity
        initializeViews()
    }
}
package com.example.myapplication

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.myapplication.model.User
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class EditProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    private lateinit var etFullName: EditText
    private lateinit var tvEmail: TextView
    private lateinit var etPhone: EditText
    private lateinit var etCurrentPassword: EditText
    private lateinit var etNewPassword: EditText
    private lateinit var etConfirmPassword: EditText
    private lateinit var btnSave: Button
    private lateinit var btnBack: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()

        initializeViews()
        setupClickListeners()
        loadUserData()
    }

    private fun initializeViews() {
        etFullName = findViewById(R.id.etEditFullName)
        tvEmail = findViewById(R.id.tvEmailDisplay)
        etPhone = findViewById(R.id.etEditPhone)
        etCurrentPassword = findViewById(R.id.etCurrentPassword)
        etNewPassword = findViewById(R.id.etNewPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        btnSave = findViewById(R.id.btnSaveProfile)
        btnBack = findViewById(R.id.btnBackFromEdit)
    }

    private fun setupClickListeners() {
        btnBack.setOnClickListener {
            finish()
        }

        btnSave.setOnClickListener {
            updateProfile()
        }
    }

    private fun loadUserData() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            val userRef = database.getReference("Users").child(currentUser.uid)

            userRef.get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val fullName = snapshot.child("fullName").getValue(String::class.java) ?: ""
                    val email = snapshot.child("email").getValue(String::class.java) ?: ""
                    val phone = snapshot.child("phone").getValue(String::class.java) ?: ""

                    etFullName.setText(fullName)
                    tvEmail.text = email
                    etPhone.setText(phone)
                } else {
                    // Fallback to Auth data
                    currentUser.displayName?.let { etFullName.setText(it) }
                    currentUser.email?.let { tvEmail.text = it }
                    currentUser.phoneNumber?.let { etPhone.setText(it) }
                }
            }.addOnFailureListener {
                // Fallback to Auth data on failure
                currentUser.displayName?.let { etFullName.setText(it) }
                currentUser.email?.let { tvEmail.text = it }
                currentUser.phoneNumber?.let { etPhone.setText(it) }
            }
        }
    }

    private fun updateProfile() {
        val fullName = etFullName.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val currentPassword = etCurrentPassword.text.toString().trim()
        val newPassword = etNewPassword.text.toString().trim()
        val confirmPassword = etConfirmPassword.text.toString().trim()

        if (fullName.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Name and phone are required", Toast.LENGTH_SHORT).show()
            return
        }

        // Check if password change is attempted
        val isChangingPassword = currentPassword.isNotEmpty() || newPassword.isNotEmpty() || confirmPassword.isNotEmpty()

        if (isChangingPassword) {
            if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(this, "All password fields are required for password change", Toast.LENGTH_SHORT).show()
                return
            }

            if (newPassword.length < 6) {
                Toast.makeText(this, "New password should be at least 6 characters", Toast.LENGTH_SHORT).show()
                return
            }

            if (newPassword != confirmPassword) {
                Toast.makeText(this, "New passwords don't match", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val currentUser = auth.currentUser
        if (currentUser != null) {
            if (isChangingPassword) {
                // Re-authenticate user before changing password
                val credential = EmailAuthProvider.getCredential(currentUser.email!!, currentPassword)
                currentUser.reauthenticate(credential)
                    .addOnSuccessListener {
                        // Password re-authentication successful, now update profile and password
                        updateUserProfileAndPassword(currentUser, fullName, phone, newPassword)
                    }
                    .addOnFailureListener { exception ->
                        Toast.makeText(this, "Current password is incorrect", Toast.LENGTH_SHORT).show()
                    }
            } else {
                // Just update profile without changing password
                updateUserProfile(currentUser, fullName, phone)
            }
        }
    }

    private fun updateUserProfileAndPassword(
        currentUser: com.google.firebase.auth.FirebaseUser,
        fullName: String,
        phone: String,
        newPassword: String
    ) {
        // Update password first
        currentUser.updatePassword(newPassword)
            .addOnSuccessListener {
                // Password updated successfully, now update profile
                updateUserProfile(currentUser, fullName, phone, true)
            }
            .addOnFailureListener { exception ->
                Toast.makeText(this, "Password update failed: ${exception.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateUserProfile(
        currentUser: com.google.firebase.auth.FirebaseUser,
        fullName: String,
        phone: String,
        passwordUpdated: Boolean = false
    ) {
        // Get current email from Firebase Auth (cannot be changed)
        val email = currentUser.email ?: ""

        // Update in Firebase Database
        val userRef = database.getReference("Users").child(currentUser.uid)

        val updatedUser = User(
            uid = currentUser.uid,
            fullName = fullName,
            email = email,
            phone = phone
        )

        userRef.setValue(updatedUser)
            .addOnSuccessListener {
                val message = if (passwordUpdated) {
                    "Profile and password updated successfully!"
                } else {
                    "Profile updated successfully!"
                }
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { exception ->
                Toast.makeText(this, "Failed to update profile: ${exception.message}", Toast.LENGTH_SHORT).show()
            }
    }
}
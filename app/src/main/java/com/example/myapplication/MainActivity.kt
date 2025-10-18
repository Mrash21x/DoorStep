package com.example.myapplication

import android.content.Intent
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Initialize Firebase Auth and Database (consistent with SignUpActivity)
        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }


        val doorStepTitle = findViewById<TextView>(R.id.tvDoorStepTitle)
        doorStepTitle.post {
            val width = doorStepTitle.paint.measureText("DoorStep")
            val shader = LinearGradient(
                0f, 0f, width, doorStepTitle.textSize,
                intArrayOf(
                    0xFFFF0000.toInt(), // Red
                    0xFFFFA500.toInt()  // Orange
                ),
                null,
                Shader.TileMode.CLAMP
            )
            doorStepTitle.paint.shader = shader
            doorStepTitle.invalidate()
        }

        //  Link to Sign Up page
        val signupLink = findViewById<TextView>(R.id.signupLink)
        signupLink.setOnClickListener {
            val intent = Intent(this, SignUpActivity::class.java)
            startActivity(intent)
        }

        val loginButton = findViewById<Button>(R.id.loginButton)
        val emailInput = findViewById<EditText>(R.id.emailInput)
        val passwordInput = findViewById<EditText>(R.id.passwordInput)

        loginButton.setOnClickListener {
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString().trim()

            // Validate input fields
            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter both email and password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            loginButton.isEnabled = false
            loginButton.text = "Logging in..."

            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        // Login successful
                        val user = auth.currentUser
                        Toast.makeText(this, "Login successful!", Toast.LENGTH_SHORT).show()

                        // Navigate to home/dashboard activity
                        val intent = Intent(this, HomeActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else {
                        // Login failed - handle specific errors like SignUpActivity
                        when {
                            task.exception?.message?.contains("invalid credential") == true -> {
                                Toast.makeText(this, "Incorrect email or password", Toast.LENGTH_LONG).show()
                            }
                            task.exception?.message?.contains("user not found") == true -> {
                                Toast.makeText(this, "No account found with this email", Toast.LENGTH_LONG).show()
                            }
                            task.exception?.message?.contains("badly formatted") == true -> {
                                Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_LONG).show()
                            }
                            else -> {
                                Toast.makeText(this, "Authentication failed: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }

                    // Re-enable button
                    loginButton.isEnabled = true
                    loginButton.text = "Login"
                }
        }

    }

    override fun onStart() {
        super.onStart()
        // Check if user is already signed in (using the same auth instance)
        val currentUser = auth.currentUser
        if (currentUser != null) {
            // User is already logged in, redirect to home
            val intent = Intent(this, HomeActivity::class.java)
            startActivity(intent)
            finish()
        }
    }
}
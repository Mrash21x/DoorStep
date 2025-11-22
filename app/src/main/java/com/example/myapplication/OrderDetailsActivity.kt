package com.example.myapplication

import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class OrderDetailsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_details)

        val order = intent.getSerializableExtra("ORDER") as? Order

        initializeViews(order)
        setupClickListeners()
    }

    private fun initializeViews(order: Order?) {
        val tvBuyerName = findViewById<TextView>(R.id.tvBuyerName)
        val tvSellerName = findViewById<TextView>(R.id.tvSellerName)
        val tvAddress = findViewById<TextView>(R.id.tvAddress)
        val tvOrderId = findViewById<TextView>(R.id.tvOrderId)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val tvTotal = findViewById<TextView>(R.id.tvTotal)

        order?.let {
            tvBuyerName.text = "Buyer: ${it.buyerName}"
            tvSellerName.text = "Seller: ${it.sellerName}"
            tvOrderId.text = "Order ID: ${it.orderId}"
            tvStatus.text = "Status: ${it.status}"
            tvTotal.text = "Total: $${String.format("%.2f", it.totalCents / 100.0)}"

            // Display address details using direct fields
            val addressText = """
                Apartment: ${it.apartmentNumber}
                Building: ${it.buildingName}
                Floor: ${it.floorNumber}
                Street: ${it.streetName}
            """.trimIndent()

            tvAddress.text = addressText
        } ?: run {
            tvBuyerName.text = "Buyer: Information not available"
            tvSellerName.text = "Seller: Information not available"
            tvAddress.text = "Address details not available"
        }
    }

    private fun setupClickListeners() {
        val backButton = findViewById<ImageButton>(R.id.backButtonOrderDetails)
        backButton.setOnClickListener {
            finish()
        }
    }
}
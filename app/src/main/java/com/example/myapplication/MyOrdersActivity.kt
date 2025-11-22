package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class MyOrdersActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var ordersRecyclerView: RecyclerView
    private lateinit var ordersAdapter: OrdersAdapter
    private val ordersList = mutableListOf<Order>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_orders)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()

        initializeViews()
        setupClickListeners()
        loadMyOrders()
    }

    private fun initializeViews() {
        ordersRecyclerView = findViewById(R.id.ordersRecyclerView)
        ordersRecyclerView.layoutManager = LinearLayoutManager(this)
        ordersAdapter = OrdersAdapter(
            ordersList,
            onOrderClick = { order -> showOrderDetails(order) },
            onAcceptOrder = { order -> acceptOrder(order) },
            onDeliverOrder = { order -> deliverOrder(order) },
            isMyOrdersPage = true
        )
        ordersRecyclerView.adapter = ordersAdapter
    }

    private fun setupClickListeners() {
        val backButton = findViewById<ImageButton>(R.id.backButtonMyOrders)
        backButton.setOnClickListener {
            finish()
        }
    }

    private fun loadMyOrders() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            val sellersRef = database.getReference("Sellers")

            sellersRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    ordersList.clear()

                    for (sellerSnapshot in snapshot.children) {
                        val sellerName = sellerSnapshot.child("name").getValue(String::class.java) ?: "Unknown Seller"
                        val ordersRef = sellerSnapshot.child("orders")

                        for (orderSnapshot in ordersRef.children) {
                            val deliveredBy = orderSnapshot.child("deliveredBy").getValue(String::class.java)

                            if (deliveredBy == currentUser.uid) {
                                val order = parseOrderFromSnapshot(orderSnapshot)
                                if (order != null) {
                                    order.sellerName = sellerName
                                    ordersList.add(order)
                                    fetchBuyerInfo(order)
                                }
                            }
                        }
                    }

                    updateUI()
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@MyOrdersActivity, "Failed to load orders: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
        }
    }

    private fun parseOrderFromSnapshot(orderSnapshot: DataSnapshot): Order? {
        return try {
            Order(
                orderId = orderSnapshot.child("orderId").getValue(String::class.java) ?: orderSnapshot.key ?: "",
                buyerUid = orderSnapshot.child("buyerUid").getValue(String::class.java) ?: "",
                deliveryType = orderSnapshot.child("deliveryType").getValue(String::class.java) ?: "",
                deliveryFeeCents = orderSnapshot.child("deliveryFeeCents").getValue(Int::class.java) ?: 0,
                totalCents = orderSnapshot.child("totalCents").getValue(Int::class.java) ?: 0,
                status = orderSnapshot.child("status").getValue(String::class.java) ?: "",
                timestamp = orderSnapshot.child("timestamp").getValue(Long::class.java) ?: 0,
                deliveredBy = orderSnapshot.child("deliveredBy").getValue(String::class.java) ?: "",
                deliveredAt = orderSnapshot.child("deliveredAt").getValue(Long::class.java) ?: 0,

                apartmentNumber = "",
                buildingName = "",
                floorNumber = "",
                streetName = "",

                buyerName = "Loading...",
                sellerName = "Loading..."
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun fetchBuyerInfo(order: Order) {
        val buyerRef = database.getReference("Buyers").child(order.buyerUid)
        buyerRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(buyerSnapshot: DataSnapshot) {
                if (buyerSnapshot.exists()) {
                    order.buyerName = buyerSnapshot.child("fullName").getValue(String::class.java) ?: "Unknown Buyer"

                    val addressSnapshot = buyerSnapshot.child("address")
                    if (addressSnapshot.exists()) {
                        order.apartmentNumber = addressSnapshot.child("apartmentNumber").getValue(String::class.java) ?: ""
                        order.buildingName = addressSnapshot.child("buildingName").getValue(String::class.java) ?: ""
                        order.floorNumber = addressSnapshot.child("floorNumber").getValue(String::class.java) ?: ""
                        order.streetName = addressSnapshot.child("streetName").getValue(String::class.java) ?: ""
                    }
                } else {
                    order.buyerName = "Unknown Buyer"
                }
                ordersAdapter.notifyDataSetChanged()
            }

            override fun onCancelled(error: DatabaseError) {
                order.buyerName = "Unknown Buyer"
                ordersAdapter.notifyDataSetChanged()
            }
        })
    }

    private fun updateUI() {
        val tvTitle = findViewById<TextView>(R.id.tvMyOrdersTitle)
        val tvNoOrders = findViewById<TextView>(R.id.tvNoOrders)

        if (ordersList.isEmpty()) {
            tvTitle.text = "My Orders History"
            tvNoOrders.visibility = android.view.View.VISIBLE
            ordersRecyclerView.visibility = android.view.View.GONE
        } else {
            val activeOrders = ordersList.count { it.status == "ACCEPTED" }
            tvTitle.text = if (activeOrders > 0) "My Active Order ($activeOrders)" else "My Orders History"
            tvNoOrders.visibility = android.view.View.GONE
            ordersRecyclerView.visibility = android.view.View.VISIBLE
        }
    }

    private fun acceptOrder(order: Order) {
        Toast.makeText(this, "Cannot accept order from this page", Toast.LENGTH_SHORT).show()
    }

    private fun deliverOrder(order: Order) {
        if (order.status == "ACCEPTED") {
            val orderDeliveryService = OrderDeliveryService()
            orderDeliveryService.markOrderAsDelivered(
                order = order,
                onSuccess = { pointsEarned ->
                    Toast.makeText(this, "Order delivered! You earned $pointsEarned points!", Toast.LENGTH_LONG).show()
                    loadMyOrders()
                },
                onFailure = { error ->
                    Toast.makeText(this, "Failed to deliver order: $error", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    private fun showOrderDetails(order: Order) {
        val intent = Intent(this, OrderDetailsActivity::class.java)
        intent.putExtra("ORDER", order)
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        loadMyOrders()
    }
}
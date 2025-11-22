package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class OrdersActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var ordersRecyclerView: RecyclerView
    private lateinit var ordersAdapter: OrdersAdapter
    private lateinit var orderDeliveryService: OrderDeliveryService
    private val ordersList = mutableListOf<Order>()
    private var hasActiveOrder = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_orders)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        orderDeliveryService = OrderDeliveryService()

        initializeViews()
        setupClickListeners()
        checkForActiveOrders()
        loadOrdersFromSellers()
    }

    private fun initializeViews() {
        ordersRecyclerView = findViewById(R.id.ordersRecyclerView)
        ordersRecyclerView.layoutManager = LinearLayoutManager(this)
        ordersAdapter = OrdersAdapter(
            ordersList,
            onOrderClick = { order -> showOrderDetails(order) },
            onAcceptOrder = { order -> acceptOrder(order) },
            onDeliverOrder = { order -> deliverOrder(order) },
            hasActiveOrder = { hasActiveOrder }
        )
        ordersRecyclerView.adapter = ordersAdapter
    }

    private fun setupClickListeners() {
        val backButton = findViewById<ImageButton>(R.id.backButtonOrders)
        backButton.setOnClickListener {
            finish()
        }
    }

    private fun checkForActiveOrders() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            orderDeliveryService.getCurrentActiveOrder(
                currentUser.uid,
                onOrderLoaded = { order ->
                    hasActiveOrder = order != null
                    ordersAdapter.notifyDataSetChanged()
                },
                onFailure = { error ->
                    hasActiveOrder = false
                    ordersAdapter.notifyDataSetChanged()
                }
            )
        }
    }

    private fun loadOrdersFromSellers() {
        val sellersRef = database.getReference("Sellers")

        sellersRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                ordersList.clear()
                for (sellerSnapshot in snapshot.children) {
                    val sellerId = sellerSnapshot.key
                    val sellerName = sellerSnapshot.child("name").getValue(String::class.java) ?: "Unknown Seller"

                    // Get orders for this seller
                    val ordersRef = sellerSnapshot.child("orders")
                    for (orderSnapshot in ordersRef.children) {
                        val order = parseOrderFromSnapshot(orderSnapshot)
                        if (order != null && shouldShowOrder(order)) {
                            order.sellerName = sellerName
                            // Fetch buyer name and address for this order
                            fetchBuyerNameAndAddress(order)
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@OrdersActivity, "Failed to load orders: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun shouldShowOrder(order: Order): Boolean {
        // Show orders that are ready for delivery AND have delivery type "DELIVERY"
        val isReadyForDelivery = order.status == "READY FOR DELIVERING" ||
                order.status == "READY FOR PICKUP/DELIVERING" ||
                order.status == "READY" || // ADDED: Show "READY" status
                order.status == "PENDING"

        val isDeliveryType = order.deliveryType == "DELIVERY"

        return isReadyForDelivery && isDeliveryType
    }

    private fun parseOrderFromSnapshot(orderSnapshot: DataSnapshot): Order? {
        return try {
            Order(
                orderId = orderSnapshot.child("orderId").getValue(String::class.java) ?: orderSnapshot.key ?: "",
                buyerUid = orderSnapshot.child("buyerUid").getValue(String::class.java) ?: "",
                deliveryType = orderSnapshot.child("deliveryType").getValue(String::class.java) ?: "",
                deliveryFeeCents = orderSnapshot.child("deliveryFeeCents").getValue(Int::class.java) ?: 0,
                totalCents = orderSnapshot.child("totalCents").getValue(Int::class.java) ?: 0,
                status = orderSnapshot.child("status").getValue(String::class.java) ?: "PENDING",
                timestamp = orderSnapshot.child("timestamp").getValue(Long::class.java) ?: 0,
                deliveredBy = orderSnapshot.child("deliveredBy").getValue(String::class.java) ?: "",
                deliveredAt = orderSnapshot.child("deliveredAt").getValue(Long::class.java) ?: 0,

                // Address fields will be populated from buyer node
                apartmentNumber = "",
                buildingName = "",
                floorNumber = "",
                streetName = ""
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun fetchBuyerNameAndAddress(order: Order) {
        val buyerRef = database.getReference("Buyers").child(order.buyerUid)
        buyerRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(buyerSnapshot: DataSnapshot) {
                if (buyerSnapshot.exists()) {
                    // Get buyer name
                    order.buyerName = buyerSnapshot.child("fullName").getValue(String::class.java) ?: "Unknown Buyer"

                    // Get address from buyer's address node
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

                // Add order to list and update adapter
                if (!ordersList.any { it.orderId == order.orderId }) {
                    ordersList.add(order)
                    ordersAdapter.notifyDataSetChanged()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                order.buyerName = "Unknown Buyer"
                if (!ordersList.any { it.orderId == order.orderId }) {
                    ordersList.add(order)
                    ordersAdapter.notifyDataSetChanged()
                }
            }
        })
    }

    private fun acceptOrder(order: Order) {
        orderDeliveryService.acceptOrder(
            order = order,
            onSuccess = {
                Toast.makeText(this, "Order accepted!", Toast.LENGTH_SHORT).show()
                hasActiveOrder = true
                checkForActiveOrders() // Refresh active order status
                loadOrdersFromSellers() // Refresh the list
            },
            onFailure = { error ->
                Toast.makeText(this, "Failed to accept order: $error", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun deliverOrder(order: Order) {
        orderDeliveryService.markOrderAsDelivered(
            order = order,
            onSuccess = { pointsEarned ->
                Toast.makeText(this, "Order delivered! You earned $pointsEarned points!", Toast.LENGTH_LONG).show()
                hasActiveOrder = false
                checkForActiveOrders() // Refresh active order status
                loadOrdersFromSellers() // Refresh the list
            },
            onFailure = { error ->
                Toast.makeText(this, "Failed to deliver order: $error", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showOrderDetails(order: Order) {
        val intent = Intent(this, OrderDetailsActivity::class.java)
        intent.putExtra("ORDER", order)
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        // Refresh data when returning to activity
        checkForActiveOrders()
        loadOrdersFromSellers()
    }
}
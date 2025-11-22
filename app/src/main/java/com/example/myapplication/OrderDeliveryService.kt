package com.example.myapplication

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class OrderDeliveryService {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance()

    fun acceptOrder(order: Order, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            onFailure("User not logged in")
            return
        }

        val orderUpdates = mapOf(
            "status" to "ACCEPTED",
            "deliveredBy" to currentUser.uid
        )

        // Try to update in root orders first, if permission allows
        database.getReference("orders").child(order.orderId)
            .updateChildren(orderUpdates)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { e ->
                // If root orders fails, try to find and update in seller's orders
                Log.d("OrderDelivery", "Root orders update failed, trying seller orders: ${e.message}")
                findAndUpdateOrderInSellers(order.orderId, orderUpdates, onSuccess, onFailure)
            }
    }

    fun markOrderAsDelivered(order: Order, onSuccess: (Int) -> Unit, onFailure: (String) -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            onFailure("User not logged in")
            return
        }

        // Calculate points for this delivery
        val pointsEarned = PointsCalculator.calculatePoints(order.totalCents)

        // First update order status
        val orderUpdates = mapOf(
            "status" to "DELIVERED",
            "deliveredAt" to System.currentTimeMillis()
        )

        // Try to update in root orders first
        database.getReference("orders").child(order.orderId)
            .updateChildren(orderUpdates)
            .addOnSuccessListener {
                // Then update user's points
                updateUserPoints(currentUser.uid, pointsEarned, onSuccess = {
                    onSuccess(pointsEarned)
                }, onFailure = onFailure)
            }
            .addOnFailureListener { e ->
                // If root orders fails, try to find and update in seller's orders
                Log.d("OrderDelivery", "Root orders update failed, trying seller orders: ${e.message}")
                findAndUpdateOrderInSellers(order.orderId, orderUpdates,
                    onSuccess = {
                        // Then update user's points
                        updateUserPoints(currentUser.uid, pointsEarned, onSuccess = {
                            onSuccess(pointsEarned)
                        }, onFailure = onFailure)
                    },
                    onFailure = onFailure
                )
            }
    }

    private fun findAndUpdateOrderInSellers(
        orderId: String,
        orderUpdates: Map<String, Any>,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val sellersRef = database.getReference("Sellers")

        sellersRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var orderFound = false

                for (sellerSnapshot in snapshot.children) {
                    val sellerId = sellerSnapshot.key
                    val orderRef = sellerSnapshot.child("orders").child(orderId)

                    if (orderRef.exists()) {
                        orderFound = true
                        // Update the order in this seller's node
                        orderRef.ref.updateChildren(orderUpdates)
                            .addOnSuccessListener {
                                Log.d("OrderDelivery", "Order updated in seller: $sellerId")
                                onSuccess()
                            }
                            .addOnFailureListener { e ->
                                onFailure("Failed to update order in seller $sellerId: ${e.message}")
                            }
                        return
                    }
                }

                if (!orderFound) {
                    onFailure("Order not found in any seller")
                }
            }

            override fun onCancelled(error: DatabaseError) {
                onFailure("Failed to search for order in sellers: ${error.message}")
            }
        })
    }

    private fun updateUserPoints(
        userId: String,
        pointsToAdd: Int,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val userRef = database.getReference("Buyers").child(userId).child("points")

        // Get current points and add new points
        userRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val currentPoints = snapshot.getValue(Int::class.java) ?: 0
                val newPoints = currentPoints + pointsToAdd

                userRef.setValue(newPoints)
                    .addOnSuccessListener {
                        Log.d("OrderDelivery", "Points updated: $currentPoints + $pointsToAdd = $newPoints")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        onFailure(e.message ?: "Failed to update points")
                    }
            }

            override fun onCancelled(error: DatabaseError) {
                onFailure(error.message)
            }
        })
    }

    fun getUserPoints(userId: String, onPointsLoaded: (Int) -> Unit, onFailure: (String) -> Unit) {
        database.getReference("Buyers").child(userId).child("points")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val points = snapshot.getValue(Int::class.java) ?: 0
                    onPointsLoaded(points)
                }

                override fun onCancelled(error: DatabaseError) {
                    onFailure(error.message)
                }
            })
    }

    // Get orders accepted by current user
    fun getMyAcceptedOrders(onOrdersLoaded: (List<Order>) -> Unit, onFailure: (String) -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            onFailure("User not logged in")
            return
        }

        val sellersRef = database.getReference("Sellers")
        val myOrders = mutableListOf<Order>()

        sellersRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                for (sellerSnapshot in snapshot.children) {
                    val sellerName = sellerSnapshot.child("name").getValue(String::class.java) ?: "Unknown Seller"
                    val ordersRef = sellerSnapshot.child("orders")

                    for (orderSnapshot in ordersRef.children) {
                        val order = parseOrderFromSnapshot(orderSnapshot)
                        if (order != null && order.deliveredBy == currentUser.uid) {
                            order.sellerName = sellerName
                            myOrders.add(order)
                        }
                    }
                }
                onOrdersLoaded(myOrders)
            }

            override fun onCancelled(error: DatabaseError) {
                onFailure(error.message)
            }
        })
    }

    fun getCurrentActiveOrder(userId: String, onOrderLoaded: (Order?) -> Unit, onFailure: (String) -> Unit) {
        val sellersRef = database.getReference("Sellers")

        sellersRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var activeOrder: Order? = null

                for (sellerSnapshot in snapshot.children) {
                    val sellerName = sellerSnapshot.child("name").getValue(String::class.java) ?: "Unknown Seller"
                    val ordersRef = sellerSnapshot.child("orders")

                    for (orderSnapshot in ordersRef.children) {
                        val deliveredBy = orderSnapshot.child("deliveredBy").getValue(String::class.java)
                        val status = orderSnapshot.child("status").getValue(String::class.java)

                        if (deliveredBy == userId && status == "ACCEPTED") {
                            activeOrder = parseOrderFromSnapshot(orderSnapshot)
                            activeOrder?.sellerName = sellerName
                            break
                        }
                    }
                    if (activeOrder != null) break
                }

                onOrderLoaded(activeOrder)
            }

            override fun onCancelled(error: DatabaseError) {
                onFailure(error.message)
            }
        })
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

                // Address fields will be populated later
                apartmentNumber = "",
                buildingName = "",
                floorNumber = "",
                streetName = "",

                buyerName = "Loading...",
                sellerName = "Loading..."
            )
        } catch (e: Exception) {
            Log.e("OrderDelivery", "Error parsing order: ${e.message}")
            null
        }
    }
}
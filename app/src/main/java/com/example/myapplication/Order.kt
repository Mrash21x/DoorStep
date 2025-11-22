// Order.kt
package com.example.myapplication

import java.io.Serializable

data class Order(
    val orderId: String = "",
    val buyerUid: String = "",
    val deliveryType: String = "",
    val deliveryFeeCents: Int = 0,
    val totalCents: Int = 0,
    val status: String = "", // PENDING, ACCEPTED, DELIVERED, etc.
    val timestamp: Long = 0,
    val deliveredBy: String = "", // UID of the delivery person
    val deliveredAt: Long = 0, // Timestamp when delivered

    // Address fields
    var apartmentNumber: String = "",
    var buildingName: String = "",
    var floorNumber: String = "",
    var streetName: String = "",

    var buyerName: String = "Loading...",
    var sellerName: String = "Loading..."
) : Serializable
package com.example.myapplication

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

class OrdersAdapter(
    private val orders: List<Order>,
    private val onOrderClick: (Order) -> Unit,
    private val onAcceptOrder: (Order) -> Unit,
    private val onDeliverOrder: (Order) -> Unit,
    private val isMyOrdersPage: Boolean = false,
    private val hasActiveOrder: () -> Boolean = { false }
) : RecyclerView.Adapter<OrdersAdapter.OrderViewHolder>() {

    class OrderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvOrderId: TextView = itemView.findViewById(R.id.tvOrderId)
        val tvBuyerName: TextView = itemView.findViewById(R.id.tvOrderBuyerName)
        val tvSellerName: TextView = itemView.findViewById(R.id.tvOrderSellerName)
        val tvStatus: TextView = itemView.findViewById(R.id.tvOrderStatus)
        val tvTotal: TextView = itemView.findViewById(R.id.tvOrderTotal)
        val tvAddress: TextView = itemView.findViewById(R.id.tvOrderAddress)
        val tvDeliveryInfo: TextView = itemView.findViewById(R.id.tvDeliveryInfo)
        val btnAccept: Button = itemView.findViewById(R.id.btnAcceptOrder)
        val btnDeliver: Button = itemView.findViewById(R.id.btnDeliverOrder)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order, parent, false)
        return OrderViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        val order = orders[position]

        // Set order details
        holder.tvOrderId.text = "Order: ${order.orderId}"
        holder.tvBuyerName.text = "Buyer: ${order.buyerName}"
        holder.tvSellerName.text = "Seller: ${order.sellerName}"
        holder.tvStatus.text = "Status: ${order.status}"
        holder.tvTotal.text = "Total: $${String.format("%.2f", order.totalCents / 100.0)}"

        // Show address for accepted/delivered orders
        if (order.apartmentNumber.isNotEmpty() || order.buildingName.isNotEmpty() || order.streetName.isNotEmpty()) {
            val addressText = "${order.apartmentNumber}, ${order.buildingName}, ${order.streetName}"
            holder.tvAddress.text = "Address: $addressText"
            holder.tvAddress.visibility = View.VISIBLE
        } else {
            holder.tvAddress.visibility = View.GONE
        }

        // Show delivery info for delivered orders
        if (order.status == "DELIVERED" && order.deliveredAt > 0) {
            holder.tvDeliveryInfo.text = "Delivered on: ${formatTimestamp(order.deliveredAt)}"
            holder.tvDeliveryInfo.visibility = View.VISIBLE
        } else {
            holder.tvDeliveryInfo.visibility = View.GONE
        }

        // Reset background and text color first
        holder.itemView.setBackgroundResource(R.drawable.rounded_button)
        holder.tvStatus.setTextColor(Color.BLACK)

        // Handle different pages and order statuses
        if (isMyOrdersPage) {
            setupMyOrdersPage(holder, order)
        } else {
            setupOrdersPage(holder, order)
        }

        // Set click listeners
        holder.btnAccept.setOnClickListener {
            if (holder.btnAccept.isEnabled) {
                onAcceptOrder(order)
            }
        }

        holder.btnDeliver.setOnClickListener {
            if (holder.btnDeliver.isEnabled) {
                onDeliverOrder(order)
            }
        }

        holder.itemView.setOnClickListener {
            onOrderClick(order)
        }
    }

    private fun setupMyOrdersPage(holder: OrderViewHolder, order: Order) {
        // In My Orders page, only show deliver button for active orders
        when (order.status) {
            "ACCEPTED" -> {
                holder.btnAccept.visibility = View.GONE
                holder.btnDeliver.visibility = View.VISIBLE
                holder.btnDeliver.isEnabled = true
                holder.btnDeliver.text = "Mark Delivered"
                holder.btnDeliver.alpha = 1f

                // Highlight active order
                holder.itemView.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_orange_light))
                holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_orange_dark))
            }
            "DELIVERED" -> {
                holder.btnAccept.visibility = View.GONE
                holder.btnDeliver.visibility = View.GONE

                // Show delivered status with checkmark
                holder.tvStatus.text = "Status: DELIVERED ✓"
                holder.tvStatus.setTextColor(Color.GREEN)
            }
            else -> {
                holder.btnAccept.visibility = View.GONE
                holder.btnDeliver.visibility = View.GONE
                holder.tvStatus.setTextColor(Color.BLACK)
            }
        }
    }

    private fun setupOrdersPage(holder: OrderViewHolder, order: Order) {
        // In Orders page (available orders), show accept/deliver based on status
        val userHasActiveOrder = hasActiveOrder()

        // Check if order is in a ready status that can be accepted
        val isReadyStatus = order.status == "READY FOR DELIVERING" ||
                order.status == "READY FOR PICKUP/DELIVERING" ||
                order.status == "READY" ||
                order.status == "PENDING"

        when {
            isReadyStatus -> {
                if (userHasActiveOrder) {
                    // Disable accept button if user has an active order
                    holder.btnAccept.visibility = View.VISIBLE
                    holder.btnAccept.isEnabled = false
                    holder.btnAccept.text = "Accept (Busy)"
                    holder.btnAccept.alpha = 0.5f
                } else {
                    // Enable accept button if no active order
                    holder.btnAccept.visibility = View.VISIBLE
                    holder.btnAccept.isEnabled = true
                    holder.btnAccept.text = "Accept Order"
                    holder.btnAccept.alpha = 1f
                }
                holder.btnDeliver.visibility = View.GONE
                holder.tvStatus.setTextColor(Color.BLUE) // Blue for available orders
            }
            order.status == "ACCEPTED" -> {
                // Show deliver button for orders accepted by current user
                holder.btnAccept.visibility = View.GONE
                if (order.deliveredBy == getCurrentUserId()) {
                    holder.btnDeliver.visibility = View.VISIBLE
                    holder.btnDeliver.isEnabled = true
                    holder.btnDeliver.text = "Mark Delivered"
                    holder.btnDeliver.alpha = 1f
                    // Highlight user's active order
                    holder.itemView.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_orange_light))
                    holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_orange_dark))
                } else {
                    holder.btnDeliver.visibility = View.GONE
                    holder.tvStatus.setTextColor(Color.GRAY) // Gray for orders accepted by others
                }
            }
            order.status == "DELIVERED" -> {
                holder.btnAccept.visibility = View.GONE
                holder.btnDeliver.visibility = View.GONE
                holder.tvStatus.setTextColor(Color.GREEN) // Green for delivered
            }
            else -> {
                holder.btnAccept.visibility = View.GONE
                holder.btnDeliver.visibility = View.GONE
                holder.tvStatus.setTextColor(Color.BLACK)
            }
        }
    }

    override fun getItemCount(): Int = orders.size

    private fun formatTimestamp(timestamp: Long): String {
        return try {
            val date = Date(timestamp)
            val format = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            format.format(date)
        } catch (e: Exception) {
            "Unknown date"
        }
    }

    private fun getCurrentUserId(): String {
        return com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
    }
}
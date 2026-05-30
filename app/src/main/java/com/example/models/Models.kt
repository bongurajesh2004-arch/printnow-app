package com.example.models

import java.util.UUID

data class AppUser(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val profileImage: String = "",
    val isAdmin: Boolean = false
)

data class AppPricing(
    val oneSidePriceBW: Double = 10.0,
    val twoSidePriceBW: Double = 15.0,
    val oneSidePriceColor: Double = 20.0,
    val twoSidePriceColor: Double = 30.0,
    val spiralPrice: Double = 50.0,
    val deliveryFee: Double = 40.0,
    val handlingFee: Double = 5.0
)

data class DeliveryLocation(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "NGIT",
    val address: String = "John Doe, 9876543210",
    val isEnabled: Boolean = true
)

data class Coupon(
    val code: String = "",
    val discountPercent: Double = 0.0
)

data class CartItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String = "",
    val fileUrl: String = "",
    val totalPages: Int = 1,
    // Configuration
    val isColor: Boolean = false,
    val isTwoSided: Boolean = false,
    val copies: Int = 1,
    val hasSpiral: Boolean = false,
    val cost: Double = 0.0
)

data class OrderCostDetails(
    val itemTotal: Double = 0.0,
    val discount: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val handlingFee: Double = 0.0,
    val grandTotal: Double = 0.0
)

enum class OrderStatus {
    PENDING,
    PRINTING,
    OUT_FOR_DELIVERY,
    DELIVERED
}

data class PrintOrder(
    val id: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val items: List<CartItem> = emptyList(),
    val costDetails: OrderCostDetails = OrderCostDetails(),
    val status: OrderStatus = OrderStatus.PENDING,
    val deliveryAddress: String = "",
    val paymentMethod: String = "COD", // "COD" or "Razorpay"
    val paymentStatus: String = "Pending", // "Pending", "Paid", "Failed"
    val timestamp: Long = System.currentTimeMillis()
)

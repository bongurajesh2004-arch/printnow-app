package com.example.database

import android.content.Context
import android.util.Log
import androidx.room.*
import com.example.models.*
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.Flow

// --- Room Database Entities ---

@Entity(tableName = "orders")
data class DbOrder(
    @PrimaryKey val id: String,
    val userEmail: String,
    val userName: String,
    val itemsJson: String,
    val costDetailsJson: String,
    val status: String,
    val deliveryAddress: String,
    val paymentMethod: String,
    val paymentStatus: String,
    val timestamp: Long
)

@Entity(tableName = "locations")
data class DbLocation(
    @PrimaryKey val id: String,
    val name: String,
    val address: String,
    val isEnabled: Boolean
)

@Entity(tableName = "pricing")
data class DbPricing(
    @PrimaryKey val id: Int = 1,
    val oneSidePriceBW: Double,
    val twoSidePriceBW: Double,
    val oneSidePriceColor: Double,
    val twoSidePriceColor: Double,
    val spiralPrice: Double,
    val deliveryFee: Double,
    val handlingFee: Double
)

@Entity(tableName = "coupons")
data class DbCoupon(
    @PrimaryKey val id: Int = 1,
    val code: String,
    val discountPercent: Double
)

@Entity(tableName = "settings")
data class DbSettings(
    @PrimaryKey val id: Int = 1,
    val logoUrl: String,
    val razorpayKeyId: String,
    val razorpayKeySecret: String
)

// --- Mapper Extension Functions ---

object DbMappers {
    private fun CartItem.toJsonObject(): JSONObject {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("fileName", fileName)
        obj.put("fileUrl", fileUrl)
        obj.put("totalPages", totalPages)
        obj.put("isColor", isColor)
        obj.put("isTwoSided", isTwoSided)
        obj.put("copies", copies)
        obj.put("hasSpiral", hasSpiral)
        obj.put("cost", cost)
        return obj
    }

    private fun JSONObject.toCartItem(): CartItem {
        return CartItem(
            id = optString("id", ""),
            fileName = optString("fileName", ""),
            fileUrl = optString("fileUrl", ""),
            totalPages = optInt("totalPages", 1),
            isColor = optBoolean("isColor", false),
            isTwoSided = optBoolean("isTwoSided", false),
            copies = optInt("copies", 1),
            hasSpiral = optBoolean("hasSpiral", false),
            cost = optDouble("cost", 0.0)
        )
    }

    private fun OrderCostDetails.toJsonObject(): JSONObject {
        val obj = JSONObject()
        obj.put("itemTotal", itemTotal)
        obj.put("discount", discount)
        obj.put("deliveryFee", deliveryFee)
        obj.put("handlingFee", handlingFee)
        obj.put("grandTotal", grandTotal)
        return obj
    }

    private fun JSONObject.toOrderCostDetails(): OrderCostDetails {
        return OrderCostDetails(
            itemTotal = optDouble("itemTotal", 0.0),
            discount = optDouble("discount", 0.0),
            deliveryFee = optDouble("deliveryFee", 0.0),
            handlingFee = optDouble("handlingFee", 0.0),
            grandTotal = optDouble("grandTotal", 0.0)
        )
    }

    private fun serializeCartItems(items: List<CartItem>): String {
        val array = JSONArray()
        for (item in items) {
            array.put(item.toJsonObject())
        }
        return array.toString()
    }

    private fun deserializeCartItems(json: String): List<CartItem> {
        val list = mutableListOf<CartItem>()
        if (json.isEmpty()) return list
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(obj.toCartItem())
            }
        } catch (e: Exception) {
            Log.e("DbMappers", "CartItem deserialization error", e)
        }
        return list
    }

    private fun serializeCostDetails(cost: OrderCostDetails): String {
        return cost.toJsonObject().toString()
    }

    private fun deserializeCostDetails(json: String): OrderCostDetails {
        if (json.isEmpty()) return OrderCostDetails()
        return try {
            JSONObject(json).toOrderCostDetails()
        } catch (e: Exception) {
            Log.e("DbMappers", "OrderCostDetails deserialization error", e)
            OrderCostDetails()
        }
    }

    fun PrintOrder.toDb(): DbOrder {
        return DbOrder(
            id = id,
            userEmail = userEmail,
            userName = userName,
            itemsJson = serializeCartItems(items),
            costDetailsJson = serializeCostDetails(costDetails),
            status = status.name,
            deliveryAddress = deliveryAddress,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            timestamp = timestamp
        )
    }

    fun DbOrder.toDomain(): PrintOrder {
        val itemsList = deserializeCartItems(itemsJson)
        val costD = deserializeCostDetails(costDetailsJson)
        val orderStatus = try {
            OrderStatus.valueOf(status)
        } catch (e: Exception) {
            OrderStatus.PENDING
        }
        return PrintOrder(
            id = id,
            userEmail = userEmail,
            userName = userName,
            items = itemsList,
            costDetails = costD,
            status = orderStatus,
            deliveryAddress = deliveryAddress,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            timestamp = timestamp
        )
    }

    fun DeliveryLocation.toDb() = DbLocation(id, name, address, isEnabled)
    fun DbLocation.toDomain() = DeliveryLocation(id, name, address, isEnabled)

    fun AppPricing.toDb() = DbPricing(
        oneSidePriceBW = oneSidePriceBW,
        twoSidePriceBW = twoSidePriceBW,
        oneSidePriceColor = oneSidePriceColor,
        twoSidePriceColor = twoSidePriceColor,
        spiralPrice = spiralPrice,
        deliveryFee = deliveryFee,
        handlingFee = handlingFee
    )

    fun DbPricing.toDomain() = AppPricing(
        oneSidePriceBW = oneSidePriceBW,
        twoSidePriceBW = twoSidePriceBW,
        oneSidePriceColor = oneSidePriceColor,
        twoSidePriceColor = twoSidePriceColor,
        spiralPrice = spiralPrice,
        deliveryFee = deliveryFee,
        handlingFee = handlingFee
    )

    fun Coupon.toDb() = DbCoupon(code = code, discountPercent = discountPercent)
    fun DbCoupon.toDomain() = Coupon(code = code, discountPercent = discountPercent)
}

// --- Data Access Object ---

@Dao
interface AppDao {
    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    fun getAllOrders(): Flow<List<DbOrder>>

    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    suspend fun getAllOrdersOnce(): List<DbOrder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: DbOrder)

    @Query("SELECT * FROM locations")
    fun getAllLocations(): Flow<List<DbLocation>>

    @Query("SELECT * FROM locations")
    suspend fun getAllLocationsOnce(): List<DbLocation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: DbLocation)

    @Query("DELETE FROM locations WHERE id = :id")
    suspend fun deleteLocation(id: String)

    @Query("SELECT * FROM pricing WHERE id = 1 LIMIT 1")
    fun getPricingFlow(): Flow<DbPricing?>

    @Query("SELECT * FROM pricing WHERE id = 1 LIMIT 1")
    suspend fun getPricingOnce(): DbPricing?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPricing(pricing: DbPricing)

    @Query("SELECT * FROM coupons WHERE id = 1 LIMIT 1")
    fun getCouponFlow(): Flow<DbCoupon?>

    @Query("SELECT * FROM coupons WHERE id = 1 LIMIT 1")
    suspend fun getCouponOnce(): DbCoupon?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoupon(coupon: DbCoupon)

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<DbSettings?>

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): DbSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: DbSettings)
}

// --- Room Database ---

@Database(
    entities = [DbOrder::class, DbLocation::class, DbPricing::class, DbCoupon::class, DbSettings::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "printnow_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

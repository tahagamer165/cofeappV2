package com.best.cafeflow.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val price: Long,
    val active: Boolean = true
)

@Entity(tableName = "orders")
data class CafeOrder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val total: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val payment: String = "نقدی"
)

@Entity(tableName = "order_items")
data class OrderItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val productName: String,
    val unitPrice: Long,
    val quantity: Int
)

@Dao
interface CafeDao {
    @Query("SELECT * FROM products ORDER BY category, name")
    fun products(): Flow<List<Product>>

    @Insert
    suspend fun addProduct(product: Product)

    @Update
    suspend fun updateProduct(product: Product)

    @Delete
    suspend fun deleteProduct(product: Product)

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun orders(): Flow<List<CafeOrder>>

    @Query("SELECT COALESCE(SUM(total), 0) FROM orders WHERE createdAt >= :start")
    fun salesSince(start: Long): Flow<Long>

    @Insert
    suspend fun addOrder(order: CafeOrder): Long

    @Insert
    suspend fun addItems(items: List<OrderItem>)

    @Query("SELECT COUNT(*) FROM orders WHERE createdAt >= :start")
    fun orderCountSince(start: Long): Flow<Int>
}

@Database(entities = [Product::class, CafeOrder::class, OrderItem::class], version = 1, exportSchema = false)
abstract class CafeDatabase : RoomDatabase() {
    abstract fun dao(): CafeDao

    companion object {
        @Volatile private var INSTANCE: CafeDatabase? = null
        fun get(context: Context): CafeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CafeDatabase::class.java,
                    "cafeflow.db"
                ).build().also { INSTANCE = it }
            }
    }
}

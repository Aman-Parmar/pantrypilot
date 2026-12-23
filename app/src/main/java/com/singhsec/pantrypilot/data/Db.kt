package com.singhsec.pantrypilot.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pantry_items")
data class PantryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "item",
    val location: String = "Pantry",
    val category: String = "Other",
    val expiryEpochDay: Long? = null,
    val lowThreshold: Double = 0.0,
    val barcode: String? = null,
    val photoUri: String? = null,
    val lastPriceCents: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shopping_lists")
data class ShoppingList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isTemplate: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "list_items",
    foreignKeys = [ForeignKey(entity = ShoppingList::class, parentColumns = ["id"],
        childColumns = ["listId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("listId")]
)
data class ListItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "item",
    val category: String = "Other",
    val priceCents: Long? = null,
    val checked: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(tableName = "recipes")
data class Recipe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val ingredients: String = "", // one per line
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "waste_log")
data class WasteEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemName: String,
    val thrownAway: Boolean, // false = used up
    val valueCents: Long? = null,
    val atEpochDay: Long
)

@Dao
interface PantryDao {
    @Query("SELECT * FROM pantry_items ORDER BY (expiryEpochDay IS NULL), expiryEpochDay ASC, name ASC")
    fun observeAll(): Flow<List<PantryItem>>
    @Query("SELECT * FROM pantry_items")
    suspend fun allOnce(): List<PantryItem>
    @Insert suspend fun insert(item: PantryItem): Long
    @Update suspend fun update(item: PantryItem)
    @Delete suspend fun delete(item: PantryItem)
    @Query("SELECT COUNT(*) FROM pantry_items") suspend fun count(): Int
    @Query("SELECT * FROM pantry_items WHERE barcode = :code ORDER BY (expiryEpochDay IS NULL), expiryEpochDay ASC, id ASC LIMIT 1")
    suspend fun byBarcode(code: String): PantryItem?
}

@Dao
interface ListDao {
    @Query("SELECT * FROM shopping_lists ORDER BY isTemplate ASC, createdAt ASC")
    fun observeLists(): Flow<List<ShoppingList>>
    @Query("SELECT * FROM list_items WHERE listId = :listId ORDER BY checked ASC, sortOrder ASC, name ASC")
    fun observeItems(listId: Long): Flow<List<ListItem>>
    @Query("SELECT * FROM list_items") suspend fun allItemsOnce(): List<ListItem>
    @Query("SELECT * FROM shopping_lists") suspend fun allListsOnce(): List<ShoppingList>
    @Insert suspend fun insertList(list: ShoppingList): Long
    @Update suspend fun updateList(list: ShoppingList)
    @Delete suspend fun deleteList(list: ShoppingList)
    @Insert suspend fun insertItem(item: ListItem): Long
    @Update suspend fun updateItem(item: ListItem)
    @Delete suspend fun deleteItem(item: ListItem)
    @Query("DELETE FROM list_items WHERE listId = :listId AND checked = 1")
    suspend fun clearChecked(listId: Long)
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY title ASC") fun observeAll(): Flow<List<Recipe>>
    @Query("SELECT * FROM recipes") suspend fun allOnce(): List<Recipe>
    @Insert suspend fun insert(recipe: Recipe): Long
    @Update suspend fun update(recipe: Recipe)
    @Delete suspend fun delete(recipe: Recipe)
}

@Dao
interface WasteDao {
    @Query("SELECT * FROM waste_log ORDER BY atEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<WasteEntry>>
    @Query("SELECT * FROM waste_log") suspend fun allOnce(): List<WasteEntry>
    @Insert suspend fun insert(entry: WasteEntry): Long
    @Delete suspend fun delete(entry: WasteEntry)
}

@Database(
    entities = [PantryItem::class, ShoppingList::class, ListItem::class, Recipe::class, WasteEntry::class],
    version = 1, exportSchema = false
)
abstract class PantryDatabase : RoomDatabase() {
    abstract fun pantry(): PantryDao
    abstract fun lists(): ListDao
    abstract fun recipes(): RecipeDao
    abstract fun waste(): WasteDao
    companion object {
        @Volatile private var instance: PantryDatabase? = null
        fun get(context: Context): PantryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, PantryDatabase::class.java, "pantryledger.db")
                .build().also { instance = it }
        }
    }
}

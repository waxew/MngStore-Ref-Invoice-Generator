package com.mngstore.ref.invoice

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local SQLite database used by the reference app.
 *
 * The schema intentionally mirrors the useful part of the original reference project:
 * customers, catalogue items, invoice headers and invoice line items. No network is used.
 */
class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        // Customer master data.
        db.execSQL(
            """CREATE TABLE customers(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT ''
            )""".trimIndent()
        )

        // Product/service catalogue. Price is stored as an integer amount to avoid floating point errors.
        db.execSQL(
            """CREATE TABLE items(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                price INTEGER NOT NULL DEFAULT 0
            )""".trimIndent()
        )

        // Invoice header stores customer snapshot, total and creation time.
        db.execSQL(
            """CREATE TABLE invoices(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                customer_name TEXT NOT NULL,
                total INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )""".trimIndent()
        )

        // Each selected product is preserved as an individual invoice line.
        db.execSQL(
            """CREATE TABLE invoice_items(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                invoice_id INTEGER NOT NULL,
                item_id INTEGER NOT NULL,
                item_name TEXT NOT NULL,
                unit_price INTEGER NOT NULL,
                quantity INTEGER NOT NULL,
                line_total INTEGER NOT NULL
            )""".trimIndent()
        )

        seedDemoData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 has no migrations yet. Future versions should migrate without deleting user data.
    }

    /** Adds two customers and several catalogue items so the installed APK is immediately explorable. */
    private fun seedDemoData(db: SQLiteDatabase) {
        insertCustomer(db, "Acme Corporation", "+1 555 0100")
        insertCustomer(db, "Sample Customer", "+1 555 0124")
        insertItem(db, "Web Development", 1_250_000)
        insertItem(db, "Mobile App", 2_700_000)
        insertItem(db, "Consulting", 350_000)
        insertItem(db, "Support Package", 180_000)
    }

    private fun insertCustomer(db: SQLiteDatabase, name: String, phone: String) {
        val values = ContentValues().apply {
            put("name", name)
            put("phone", phone)
        }
        db.insert("customers", null, values)
    }

    private fun insertItem(db: SQLiteDatabase, name: String, price: Long) {
        val values = ContentValues().apply {
            put("name", name)
            put("price", price)
        }
        db.insert("items", null, values)
    }

    fun addCustomer(name: String, phone: String): Long {
        val values = ContentValues().apply {
            put("name", name.trim())
            put("phone", phone.trim())
        }
        return writableDatabase.insert("customers", null, values)
    }

    fun addItem(name: String, price: Long): Long {
        val values = ContentValues().apply {
            put("name", name.trim())
            put("price", price)
        }
        return writableDatabase.insert("items", null, values)
    }

    fun customers(): List<Customer> {
        val result = mutableListOf<Customer>()
        readableDatabase.rawQuery("SELECT id, name, phone FROM customers ORDER BY name COLLATE NOCASE", null).use { cursor ->
            while (cursor.moveToNext()) {
                result += Customer(cursor.getLong(0), cursor.getString(1), cursor.getString(2))
            }
        }
        return result
    }

    fun items(): List<CatalogItem> {
        val result = mutableListOf<CatalogItem>()
        readableDatabase.rawQuery("SELECT id, name, price FROM items ORDER BY name COLLATE NOCASE", null).use { cursor ->
            while (cursor.moveToNext()) {
                result += CatalogItem(cursor.getLong(0), cursor.getString(1), cursor.getLong(2))
            }
        }
        return result
    }

    /** Saves one invoice and all its line items atomically. */
    fun saveInvoice(customer: Customer, lines: List<CartLine>): Long {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val total = lines.sumOf { it.lineTotal }
            val invoiceValues = ContentValues().apply {
                put("customer_id", customer.id)
                put("customer_name", customer.name)
                put("total", total)
                put("created_at", System.currentTimeMillis())
            }
            val invoiceId = db.insertOrThrow("invoices", null, invoiceValues)

            lines.forEach { line ->
                val lineValues = ContentValues().apply {
                    put("invoice_id", invoiceId)
                    put("item_id", line.item.id)
                    put("item_name", line.item.name)
                    put("unit_price", line.item.price)
                    put("quantity", line.quantity)
                    put("line_total", line.lineTotal)
                }
                db.insertOrThrow("invoice_items", null, lineValues)
            }

            db.setTransactionSuccessful()
            invoiceId
        } finally {
            db.endTransaction()
        }
    }

    fun invoices(): List<InvoiceSummary> {
        val result = mutableListOf<InvoiceSummary>()
        readableDatabase.rawQuery(
            "SELECT id, customer_name, total, created_at FROM invoices ORDER BY id DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += InvoiceSummary(
                    id = cursor.getLong(0),
                    customerName = cursor.getString(1),
                    total = cursor.getLong(2),
                    createdAt = cursor.getLong(3)
                )
            }
        }
        return result
    }

    fun invoiceLines(invoiceId: Long): List<InvoiceLineSnapshot> {
        val result = mutableListOf<InvoiceLineSnapshot>()
        readableDatabase.rawQuery(
            "SELECT item_name, unit_price, quantity, line_total FROM invoice_items WHERE invoice_id=? ORDER BY id",
            arrayOf(invoiceId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += InvoiceLineSnapshot(
                    itemName = cursor.getString(0),
                    unitPrice = cursor.getLong(1),
                    quantity = cursor.getInt(2),
                    lineTotal = cursor.getLong(3)
                )
            }
        }
        return result
    }

    fun totals(): DashboardTotals {
        val invoiceCount = readableDatabase.rawQuery("SELECT COUNT(*) FROM invoices", null).use { c ->
            c.moveToFirst(); c.getInt(0)
        }
        val sales = readableDatabase.rawQuery("SELECT COALESCE(SUM(total),0) FROM invoices", null).use { c ->
            c.moveToFirst(); c.getLong(0)
        }
        return DashboardTotals(invoiceCount, sales, customers().size, items().size)
    }

    companion object {
        private const val DB_NAME = "invoice_reference.db"
        private const val DB_VERSION = 1
    }
}

data class Customer(val id: Long, val name: String, val phone: String)
data class CatalogItem(val id: Long, val name: String, val price: Long)
data class CartLine(val item: CatalogItem, val quantity: Int) {
    val lineTotal: Long get() = item.price * quantity
}
data class InvoiceSummary(val id: Long, val customerName: String, val total: Long, val createdAt: Long)
data class InvoiceLineSnapshot(val itemName: String, val unitPrice: Long, val quantity: Int, val lineTotal: Long)
data class DashboardTotals(val invoiceCount: Int, val sales: Long, val customerCount: Int, val itemCount: Int)

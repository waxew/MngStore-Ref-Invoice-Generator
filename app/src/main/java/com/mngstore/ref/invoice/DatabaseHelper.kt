package com.mngstore.ref.invoice

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * دیتابیس محلی برنامه مرجع مدیریت فاکتور.
 *
 * همه اطلاعات فقط روی خود دستگاه ذخیره می‌شوند و هیچ ارتباط شبکه‌ای وجود ندارد.
 * ساختار اصلی شامل مشتری‌ها، کالا/خدمات، فاکتورها و ردیف‌های هر فاکتور است.
 */
class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        // جدول اطلاعات پایه مشتری‌ها.
        db.execSQL(
            """CREATE TABLE customers(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT ''
            )""".trimIndent()
        )

        // جدول کالاها و خدمات؛ مبلغ به‌صورت عدد صحیح ذخیره می‌شود تا خطای اعشاری ایجاد نشود.
        db.execSQL(
            """CREATE TABLE items(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                price INTEGER NOT NULL DEFAULT 0
            )""".trimIndent()
        )

        // سربرگ فاکتور؛ نام مشتری و مبلغ کل و زمان ثبت را نگهداری می‌کند.
        db.execSQL(
            """CREATE TABLE invoices(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                customer_name TEXT NOT NULL,
                total INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )""".trimIndent()
        )

        // هر کالا/خدمت انتخاب‌شده به‌صورت یک ردیف مستقل داخل فاکتور ذخیره می‌شود.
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

    /**
     * مهاجرت نسخه ۱ به ۲ بدون پاک شدن اطلاعات کاربر.
     * فقط داده‌های نمونه انگلیسی که خود برنامه در نسخه قبلی ساخته بود فارسی می‌شوند.
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("UPDATE customers SET name='شرکت نمونه پارس', phone='۰۹۱۲۱۲۳۴۵۶۷' WHERE name='Acme Corporation'")
            db.execSQL("UPDATE customers SET name='مشتری نمونه', phone='۰۹۱۲۷۶۵۴۳۲۱' WHERE name='Sample Customer'")
            db.execSQL("UPDATE items SET name='طراحی وب‌سایت' WHERE name='Web Development'")
            db.execSQL("UPDATE items SET name='طراحی اپلیکیشن موبایل' WHERE name='Mobile App'")
            db.execSQL("UPDATE items SET name='مشاوره' WHERE name='Consulting'")
            db.execSQL("UPDATE items SET name='پشتیبانی' WHERE name='Support Package'")
        }
    }

    /** داده‌های نمونه فارسی برای اولین اجرای برنامه. */
    private fun seedDemoData(db: SQLiteDatabase) {
        insertCustomer(db, "شرکت نمونه پارس", "۰۹۱۲۱۲۳۴۵۶۷")
        insertCustomer(db, "مشتری نمونه", "۰۹۱۲۷۶۵۴۳۲۱")
        insertItem(db, "طراحی وب‌سایت", 1_250_000)
        insertItem(db, "طراحی اپلیکیشن موبایل", 2_700_000)
        insertItem(db, "مشاوره", 350_000)
        insertItem(db, "پشتیبانی", 180_000)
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

    /** ذخیره فاکتور و همه ردیف‌های آن به‌صورت یک تراکنش اتمیک. */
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
        private const val DB_VERSION = 2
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

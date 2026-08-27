package com.mngstore.ref.invoice

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single-activity reference implementation of an offline invoice manager.
 *
 * Screens are rendered programmatically to keep the project small and self-contained while still
 * demonstrating the original repository's intended workflow: customers -> items -> invoice -> history.
 */
class MainActivity : Activity() {

    private lateinit var db: DatabaseHelper
    private lateinit var root: LinearLayout
    private var screen = Screen.HOME

    private enum class Screen { HOME, CUSTOMERS, ITEMS, CREATE_INVOICE, HISTORY }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DatabaseHelper(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(247, 248, 250))
        }
        setContentView(root)
        showHome()
    }

    /** Back navigates to the dashboard before allowing Android to close the application. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (screen != Screen.HOME) showHome() else super.onBackPressed()
    }

    private fun showHome() {
        screen = Screen.HOME
        reset("Invoice Generator", "Offline reference build")

        val totals = db.totals()
        val stats = horizontalRow()
        stats.addView(statCard("Invoices", totals.invoiceCount.toString()))
        stats.addView(statCard("Sales", money(totals.sales)))
        root.addView(stats)

        root.addView(sectionTitle("Manage"))
        root.addView(actionButton("Create invoice") { showCreateInvoice() })
        root.addView(actionButton("Customers (${totals.customerCount})") { showCustomers() })
        root.addView(actionButton("Products / services (${totals.itemCount})") { showItems() })
        root.addView(actionButton("Invoice history") { showHistory() })

        root.addView(sectionTitle("Why this reference is useful for Galata"))
        root.addView(infoText("It separates invoice headers from invoice line items, stores everything locally in SQLite, and preserves unit price snapshots per invoice."))
    }

    private fun showCustomers() {
        screen = Screen.CUSTOMERS
        reset("Customers", "Local customer list")
        root.addView(actionButton("+ Add customer") { customerDialog() })

        db.customers().forEach { customer ->
            root.addView(card("${customer.name}\n${customer.phone.ifBlank { "No phone" }}"))
        }
    }

    private fun customerDialog() {
        val name = EditText(this).apply { hint = "Customer name" }
        val phone = EditText(this).apply {
            hint = "Phone"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(name)
            addView(phone)
        }
        AlertDialog.Builder(this)
            .setTitle("New customer")
            .setView(form)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                if (name.text.toString().isNotBlank()) {
                    db.addCustomer(name.text.toString(), phone.text.toString())
                    showCustomers()
                } else toast("Customer name is required")
            }
            .show()
    }

    private fun showItems() {
        screen = Screen.ITEMS
        reset("Products / services", "Catalogue and sale prices")
        root.addView(actionButton("+ Add item") { itemDialog() })

        db.items().forEach { item ->
            root.addView(card("${item.name}\n${money(item.price)}"))
        }
    }

    private fun itemDialog() {
        val name = EditText(this).apply { hint = "Item name" }
        val price = EditText(this).apply {
            hint = "Sale price"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(name)
            addView(price)
        }
        AlertDialog.Builder(this)
            .setTitle("New product / service")
            .setView(form)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val parsedPrice = price.text.toString().toLongOrNull()
                if (name.text.toString().isNotBlank() && parsedPrice != null) {
                    db.addItem(name.text.toString(), parsedPrice)
                    showItems()
                } else toast("Enter a name and numeric price")
            }
            .show()
    }

    private fun showCreateInvoice() {
        screen = Screen.CREATE_INVOICE
        reset("Create invoice", "Select customer and add multiple items")

        val customers = db.customers()
        val items = db.items()
        if (customers.isEmpty() || items.isEmpty()) {
            root.addView(infoText("Add at least one customer and one catalogue item first."))
            return
        }

        val customerSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, customers.map { it.name })
        }
        root.addView(label("Customer"))
        root.addView(customerSpinner)

        val itemSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items.map { "${it.name} — ${money(it.price)}" })
        }
        val quantity = EditText(this).apply {
            hint = "Quantity"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("1")
        }
        root.addView(label("Add item"))
        root.addView(itemSpinner)
        root.addView(quantity)

        val cart = mutableListOf<CartLine>()
        val cartText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.DKGRAY)
            setPadding(dp(4), dp(16), dp(4), dp(16))
        }

        fun refreshCart() {
            if (cart.isEmpty()) {
                cartText.text = "Invoice is empty"
                return
            }
            val body = cart.joinToString("\n") { "${it.item.name} × ${it.quantity} = ${money(it.lineTotal)}" }
            cartText.text = "$body\n\nTOTAL: ${money(cart.sumOf { it.lineTotal })}"
        }
        refreshCart()

        root.addView(actionButton("Add to invoice") {
            val qty = quantity.text.toString().toIntOrNull() ?: 0
            if (qty <= 0) {
                toast("Quantity must be greater than zero")
            } else {
                cart += CartLine(items[itemSpinner.selectedItemPosition], qty)
                refreshCart()
            }
        })
        root.addView(cartText)
        root.addView(actionButton("Save invoice") {
            if (cart.isEmpty()) {
                toast("Add at least one item")
            } else {
                val customer = customers[customerSpinner.selectedItemPosition]
                val id = db.saveInvoice(customer, cart)
                toast("Invoice #$id saved")
                showHistory()
            }
        })
    }

    private fun showHistory() {
        screen = Screen.HISTORY
        reset("Invoice history", "Tap any invoice to inspect its line items")
        val invoices = db.invoices()
        if (invoices.isEmpty()) {
            root.addView(infoText("No invoices yet. Create one from the dashboard."))
            return
        }

        invoices.forEach { invoice ->
            val view = card("#${invoice.id}  ${invoice.customerName}\n${money(invoice.total)} • ${date(invoice.createdAt)}")
            view.setOnClickListener { showInvoiceDetail(invoice) }
            root.addView(view)
        }
    }

    private fun showInvoiceDetail(invoice: InvoiceSummary) {
        val lines = db.invoiceLines(invoice.id)
        val lineText = lines.joinToString("\n") {
            "${it.itemName} × ${it.quantity}  |  ${money(it.unitPrice)}  |  ${money(it.lineTotal)}"
        }
        AlertDialog.Builder(this)
            .setTitle("Invoice #${invoice.id}")
            .setMessage("Customer: ${invoice.customerName}\nDate: ${date(invoice.createdAt)}\n\n$lineText\n\nTOTAL: ${money(invoice.total)}")
            .setPositiveButton("Close", null)
            .show()
    }

    /** Clears the current screen and adds a common header and scrollable content container behavior. */
    private fun reset(title: String, subtitle: String) {
        root.removeAllViews()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(16))
            setBackgroundColor(Color.rgb(40, 69, 120))
        }
        header.addView(TextView(this).apply {
            text = title
            textSize = 25f
            setTextColor(Color.WHITE)
        })
        header.addView(TextView(this).apply {
            text = subtitle
            textSize = 13f
            setTextColor(Color.rgb(220, 228, 242))
        })
        root.addView(header)

        // A small Home control appears on every secondary screen.
        if (screen != Screen.HOME) {
            root.addView(Button(this).apply {
                text = "← Dashboard"
                setOnClickListener { showHome() }
            })
        }
    }

    private fun actionButton(textValue: String, onClick: () -> Unit): View = Button(this).apply {
        text = textValue
        isAllCaps = false
        textSize = 16f
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54)).apply {
            setMargins(dp(16), dp(6), dp(16), dp(6))
        }
    }

    private fun statCard(label: String, value: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(14), dp(8), dp(14))
        setBackgroundColor(Color.WHITE)
        layoutParams = LinearLayout.LayoutParams(0, dp(92), 1f).apply { setMargins(dp(6), dp(10), dp(6), dp(4)) }
        addView(TextView(this@MainActivity).apply {
            text = value
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(40, 69, 120))
        })
        addView(TextView(this@MainActivity).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.GRAY)
        })
    }

    private fun horizontalRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(10), 0, dp(10), 0)
    }

    private fun card(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 16f
        setTextColor(Color.rgb(35, 35, 35))
        setBackgroundColor(Color.WHITE)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(16), dp(5), dp(16), dp(5))
        }
    }

    private fun sectionTitle(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 18f
        setTextColor(Color.rgb(40, 69, 120))
        setPadding(dp(18), dp(18), dp(18), dp(6))
    }

    private fun infoText(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 15f
        setTextColor(Color.DKGRAY)
        setPadding(dp(18), dp(10), dp(18), dp(18))
    }

    private fun label(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 14f
        setTextColor(Color.DKGRAY)
        setPadding(dp(18), dp(12), dp(18), dp(2))
    }

    /** Human-readable number grouping is centralized so every amount is rendered consistently. */
    private fun money(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

    private fun date(timestamp: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestamp))

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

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
 * اکتیویتی اصلی نسخه مرجع مدیریت فاکتور.
 *
 * تمام صفحه‌ها به‌صورت برنامه‌نویسی ساخته می‌شوند تا پروژه کوچک و مستقل بماند.
 * مسیر اصلی برنامه: مشتری‌ها -> کالا/خدمات -> ساخت فاکتور -> تاریخچه فاکتورها.
 * رابط کاربری این نسخه کاملاً فارسی و راست‌چین است.
 */
class MainActivity : Activity() {

    private lateinit var db: DatabaseHelper
    private lateinit var root: LinearLayout
    private var screen = Screen.HOME

    private enum class Screen { HOME, CUSTOMERS, ITEMS, CREATE_INVOICE, HISTORY }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DatabaseHelper(this)

        // ریشه تمام صفحه‌ها؛ RTL باعث می‌شود ترتیب و چیدمان برای فارسی مناسب باشد.
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            setBackgroundColor(Color.rgb(247, 248, 250))
        }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        setContentView(root)
        showHome()
    }

    /**
     * دکمه برگشت ابتدا کاربر را به صفحه اصلی می‌برد و فقط از صفحه اصلی اجازه خروج می‌دهد.
     */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (screen != Screen.HOME) showHome() else super.onBackPressed()
    }

    /** صفحه اصلی و خلاصه وضعیت برنامه. */
    private fun showHome() {
        screen = Screen.HOME
        reset("مدیریت فاکتور", "نسخه مرجع آفلاین")

        val totals = db.totals()
        val stats = horizontalRow()
        stats.addView(statCard("فاکتورها", toPersianDigits(totals.invoiceCount.toString())))
        stats.addView(statCard("فروش کل", money(totals.sales)))
        root.addView(stats)

        root.addView(sectionTitle("مدیریت"))
        root.addView(actionButton("ثبت فاکتور جدید") { showCreateInvoice() })
        root.addView(actionButton("مشتری‌ها (${toPersianDigits(totals.customerCount.toString())})") { showCustomers() })
        root.addView(actionButton("کالاها و خدمات (${toPersianDigits(totals.itemCount.toString())})") { showItems() })
        root.addView(actionButton("تاریخچه فاکتورها") { showHistory() })

        root.addView(sectionTitle("کاربرد این نمونه برای گالاتا"))
        root.addView(
            infoText(
                "اطلاعات اصلی فاکتور از ردیف‌های کالا جدا نگهداری می‌شود، همه داده‌ها داخل SQLite ذخیره می‌شوند و قیمت هر کالا در زمان ثبت فاکتور به‌صورت مستقل حفظ می‌شود."
            )
        )
    }

    /** نمایش فهرست مشتری‌ها. */
    private fun showCustomers() {
        screen = Screen.CUSTOMERS
        reset("مشتری‌ها", "فهرست مشتری‌های ذخیره‌شده روی دستگاه")
        root.addView(actionButton("+ افزودن مشتری") { customerDialog() })

        db.customers().forEach { customer ->
            root.addView(card("${customer.name}\n${customer.phone.ifBlank { "شماره تماس ثبت نشده" }}"))
        }
    }

    /** پنجره افزودن مشتری جدید. */
    private fun customerDialog() {
        val name = EditText(this).apply {
            hint = "نام مشتری"
            textDirection = View.TEXT_DIRECTION_RTL
            gravity = Gravity.END
        }
        val phone = EditText(this).apply {
            hint = "شماره تماس"
            inputType = InputType.TYPE_CLASS_PHONE
            textDirection = View.TEXT_DIRECTION_RTL
            gravity = Gravity.END
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(name)
            addView(phone)
        }
        AlertDialog.Builder(this)
            .setTitle("مشتری جدید")
            .setView(form)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("ذخیره") { _, _ ->
                if (name.text.toString().isNotBlank()) {
                    db.addCustomer(name.text.toString(), toPersianDigits(phone.text.toString()))
                    showCustomers()
                } else {
                    toast("وارد کردن نام مشتری الزامی است")
                }
            }
            .show()
    }

    /** نمایش فهرست کالاها و خدمات. */
    private fun showItems() {
        screen = Screen.ITEMS
        reset("کالاها و خدمات", "فهرست کالاها، خدمات و قیمت فروش")
        root.addView(actionButton("+ افزودن کالا یا خدمت") { itemDialog() })

        db.items().forEach { item ->
            root.addView(card("${item.name}\n${money(item.price)}"))
        }
    }

    /** پنجره افزودن کالا/خدمت جدید. */
    private fun itemDialog() {
        val name = EditText(this).apply {
            hint = "نام کالا یا خدمت"
            textDirection = View.TEXT_DIRECTION_RTL
            gravity = Gravity.END
        }
        val price = EditText(this).apply {
            hint = "قیمت فروش به تومان"
            inputType = InputType.TYPE_CLASS_NUMBER
            textDirection = View.TEXT_DIRECTION_RTL
            gravity = Gravity.END
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(name)
            addView(price)
        }
        AlertDialog.Builder(this)
            .setTitle("کالا یا خدمت جدید")
            .setView(form)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("ذخیره") { _, _ ->
                val parsedPrice = normalizeNumber(price.text.toString()).toLongOrNull()
                if (name.text.toString().isNotBlank() && parsedPrice != null) {
                    db.addItem(name.text.toString(), parsedPrice)
                    showItems()
                } else {
                    toast("نام و قیمت عددی را وارد کنید")
                }
            }
            .show()
    }

    /** صفحه ساخت فاکتور با امکان افزودن چند ردیف کالا/خدمت. */
    private fun showCreateInvoice() {
        screen = Screen.CREATE_INVOICE
        reset("ثبت فاکتور", "مشتری را انتخاب کنید و چند کالا یا خدمت به فاکتور اضافه کنید")

        val customers = db.customers()
        val items = db.items()
        if (customers.isEmpty() || items.isEmpty()) {
            root.addView(infoText("ابتدا حداقل یک مشتری و یک کالا یا خدمت ثبت کنید."))
            return
        }

        val customerSpinner = Spinner(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                customers.map { it.name }
            )
        }
        root.addView(label("مشتری"))
        root.addView(customerSpinner)

        val itemSpinner = Spinner(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                items.map { "${it.name} — ${money(it.price)}" }
            )
        }
        val quantity = EditText(this).apply {
            hint = "تعداد"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("۱")
            textDirection = View.TEXT_DIRECTION_RTL
            gravity = Gravity.END
        }
        root.addView(label("افزودن کالا یا خدمت"))
        root.addView(itemSpinner)
        root.addView(quantity)

        val cart = mutableListOf<CartLine>()
        val cartText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.DKGRAY)
            setPadding(dp(4), dp(16), dp(4), dp(16))
            gravity = Gravity.END
            textDirection = View.TEXT_DIRECTION_RTL
        }

        /** متن پیش‌نمایش فاکتور را بعد از هر تغییر دوباره می‌سازد. */
        fun refreshCart() {
            if (cart.isEmpty()) {
                cartText.text = "فاکتور هنوز خالی است"
                return
            }
            val body = cart.joinToString("\n") {
                "${it.item.name} × ${toPersianDigits(it.quantity.toString())} = ${money(it.lineTotal)}"
            }
            cartText.text = "$body\n\nمبلغ کل: ${money(cart.sumOf { it.lineTotal })}"
        }
        refreshCart()

        root.addView(actionButton("افزودن به فاکتور") {
            val qty = normalizeNumber(quantity.text.toString()).toIntOrNull() ?: 0
            if (qty <= 0) {
                toast("تعداد باید بیشتر از صفر باشد")
            } else {
                cart += CartLine(items[itemSpinner.selectedItemPosition], qty)
                refreshCart()
            }
        })
        root.addView(cartText)
        root.addView(actionButton("ثبت نهایی فاکتور") {
            if (cart.isEmpty()) {
                toast("حداقل یک کالا یا خدمت به فاکتور اضافه کنید")
            } else {
                val customer = customers[customerSpinner.selectedItemPosition]
                val id = db.saveInvoice(customer, cart)
                toast("فاکتور شماره ${toPersianDigits(id.toString())} ذخیره شد")
                showHistory()
            }
        })
    }

    /** تاریخچه تمام فاکتورهای ثبت‌شده. */
    private fun showHistory() {
        screen = Screen.HISTORY
        reset("تاریخچه فاکتورها", "برای مشاهده ریز اقلام روی هر فاکتور بزنید")
        val invoices = db.invoices()
        if (invoices.isEmpty()) {
            root.addView(infoText("هنوز فاکتوری ثبت نشده است. از صفحه اصلی یک فاکتور جدید بسازید."))
            return
        }

        invoices.forEach { invoice ->
            val view = card(
                "شماره ${toPersianDigits(invoice.id.toString())} — ${invoice.customerName}\n${money(invoice.total)} • ${date(invoice.createdAt)}"
            )
            view.setOnClickListener { showInvoiceDetail(invoice) }
            root.addView(view)
        }
    }

    /** نمایش جزئیات یک فاکتور و قیمت‌های ثبت‌شده در همان زمان. */
    private fun showInvoiceDetail(invoice: InvoiceSummary) {
        val lines = db.invoiceLines(invoice.id)
        val lineText = lines.joinToString("\n") {
            "${it.itemName} × ${toPersianDigits(it.quantity.toString())} | فی: ${money(it.unitPrice)} | جمع: ${money(it.lineTotal)}"
        }
        AlertDialog.Builder(this)
            .setTitle("فاکتور شماره ${toPersianDigits(invoice.id.toString())}")
            .setMessage(
                "مشتری: ${invoice.customerName}\nتاریخ: ${date(invoice.createdAt)}\n\n$lineText\n\nمبلغ کل: ${money(invoice.total)}"
            )
            .setPositiveButton("بستن", null)
            .show()
    }

    /**
     * محتوای صفحه قبلی را پاک می‌کند و سربرگ مشترک هر صفحه را می‌سازد.
     */
    private fun reset(title: String, subtitle: String) {
        root.removeAllViews()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(18), dp(20), dp(16))
            setBackgroundColor(Color.rgb(40, 69, 120))
        }
        header.addView(TextView(this).apply {
            text = title
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.END
            textDirection = View.TEXT_DIRECTION_RTL
        })
        header.addView(TextView(this).apply {
            text = subtitle
            textSize = 13f
            setTextColor(Color.rgb(220, 228, 242))
            gravity = Gravity.END
            textDirection = View.TEXT_DIRECTION_RTL
        })
        root.addView(header)

        // در تمام صفحه‌های فرعی یک دکمه برای برگشت سریع به صفحه اصلی نمایش داده می‌شود.
        if (screen != Screen.HOME) {
            root.addView(Button(this).apply {
                text = "صفحه اصلی"
                isAllCaps = false
                setOnClickListener { showHome() }
            })
        }
    }

    /** دکمه استاندارد تمام صفحه‌های برنامه. */
    private fun actionButton(textValue: String, onClick: () -> Unit): View = Button(this).apply {
        text = textValue
        isAllCaps = false
        textSize = 16f
        textDirection = View.TEXT_DIRECTION_RTL
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(54)
        ).apply {
            setMargins(dp(16), dp(6), dp(16), dp(6))
        }
    }

    /** کارت آماری صفحه اصلی. */
    private fun statCard(label: String, value: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(14), dp(8), dp(14))
        setBackgroundColor(Color.WHITE)
        layoutParams = LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            setMargins(dp(6), dp(10), dp(6), dp(4))
        }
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

    /** ردیف افقی کارت‌های آماری. */
    private fun horizontalRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setPadding(dp(10), 0, dp(10), 0)
    }

    /** کارت متنی عمومی برای نمایش مشتری، کالا و فاکتور. */
    private fun card(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 16f
        setTextColor(Color.rgb(35, 35, 35))
        setBackgroundColor(Color.WHITE)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        gravity = Gravity.END
        textDirection = View.TEXT_DIRECTION_RTL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(dp(16), dp(5), dp(16), dp(5))
        }
    }

    /** عنوان بخش‌ها. */
    private fun sectionTitle(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 18f
        setTextColor(Color.rgb(40, 69, 120))
        setPadding(dp(18), dp(18), dp(18), dp(6))
        gravity = Gravity.END
        textDirection = View.TEXT_DIRECTION_RTL
    }

    /** متن توضیحی. */
    private fun infoText(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 15f
        setTextColor(Color.DKGRAY)
        setPadding(dp(18), dp(10), dp(18), dp(18))
        gravity = Gravity.END
        textDirection = View.TEXT_DIRECTION_RTL
    }

    /** برچسب فیلدهای ورودی. */
    private fun label(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 14f
        setTextColor(Color.DKGRAY)
        setPadding(dp(18), dp(12), dp(18), dp(2))
        gravity = Gravity.END
        textDirection = View.TEXT_DIRECTION_RTL
    }

    /**
     * مبلغ را با جداکننده سه‌رقمی و ارقام فارسی نمایش می‌دهد؛ مثال: ۱٫۳۵۰٫۰۰۰ تومان.
     */
    private fun money(value: Long): String {
        val grouped = NumberFormat.getIntegerInstance(Locale.US).format(value).replace(",", "٫")
        return "${toPersianDigits(grouped)} تومان"
    }

    /** تاریخ و ساعت را با ارقام فارسی نمایش می‌دهد. */
    private fun date(timestamp: Long): String {
        val raw = SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale.US).format(Date(timestamp))
        return toPersianDigits(raw)
    }

    /** ارقام انگلیسی و عربی را برای ذخیره عدد به رقم استاندارد تبدیل می‌کند. */
    private fun normalizeNumber(value: String): String = value
        .replace('۰', '0').replace('۱', '1').replace('۲', '2').replace('۳', '3').replace('۴', '4')
        .replace('۵', '5').replace('۶', '6').replace('۷', '7').replace('۸', '8').replace('۹', '9')
        .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
        .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
        .replace("٫", "").replace("٬", "").replace(",", "").replace(" ", "")

    /** تبدیل رقم‌های لاتین به رقم‌های فارسی برای نمایش در رابط کاربری. */
    private fun toPersianDigits(value: String): String = value
        .replace('0', '۰').replace('1', '۱').replace('2', '۲').replace('3', '۳').replace('4', '۴')
        .replace('5', '۵').replace('6', '۶').replace('7', '۷').replace('8', '۸').replace('9', '۹')

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    /** تبدیل واحد dp به پیکسل بر اساس تراکم صفحه دستگاه. */
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

package dev.gaurav.cointrack

data class Merchant(val name: String, val logo: Int, val category: String)

val merchants = listOf(
    Merchant("Amazon",R.drawable.brand_amazon,"Shopping"),
    Merchant("Amazon Now",R.drawable.brand_amazon,"Groceries"),
    Merchant("Flipkart",R.drawable.brand_flipkart,"Shopping"),
    Merchant("bigbasket",R.drawable.brand_bigbasket,"Groceries"),
    Merchant("Myntra",R.drawable.brand_myntra,"Shopping"),
    Merchant("Blinkit",R.drawable.brand_blinkit,"Groceries"),
    Merchant("Zepto",R.drawable.brand_zepto,"Groceries"),
    Merchant("Instamart",R.drawable.brand_instamart,"Groceries"),
    Merchant("SNITCH",R.drawable.brand_snitch,"Shopping"),
    Merchant("IKEA",R.drawable.brand_ikea,"Shopping"),
    Merchant("AJIO",R.drawable.brand_ajio,"Shopping"),
    Merchant("Decathlon",R.drawable.brand_decathlon,"Shopping"),
    Merchant("Vijay Sales",R.drawable.brand_vijaysales,"Shopping"),
    Merchant("Rapido",R.drawable.brand_rapido,"Transport"),
    Merchant("BookMyShow",R.drawable.brand_bookmyshow,"Leisure"),
    Merchant("Uber",R.drawable.brand_uber,"Transport"),
    Merchant("Ola",R.drawable.brand_ola,"Transport")
)

fun merchantBrand(name: String) = merchants.find { it.name.equals(name.trim(),true) }

data class Product(val key: String, val title: String, val short: String, val image: Int,
                   val network: String = "", val dual: Boolean = false)

val banks = listOf(
    Product("axis","Axis Bank","Axis Bank",R.drawable.brand_axis),
    Product("hdfc","HDFC Bank","HDFC Bank",R.drawable.brand_hdfc),
    Product("icici","ICICI Bank","ICICI Bank",R.drawable.brand_icici),
    Product("idfc","IDFC FIRST Bank","IDFC FIRST Bank",R.drawable.brand_idfc),
    Product("indus","IndusInd Bank","IndusInd Bank",R.drawable.brand_indus)
)
val creditCards = listOf(
    Product("amazon","Amazon Pay ICICI Bank Credit Card","Amazon Pay ICICI",R.drawable.brand_ap),
    Product("sapphiro-mc","ICICI Bank Sapphiro Credit Card","Sapphiro Mastercard",R.drawable.brand_sapp,"Mastercard"),
    Product("sapphiro-amex","ICICI Bank Sapphiro Credit Card","Sapphiro Amex",R.drawable.brand_sapp,"American Express"),
    Product("flipkart","Flipkart Axis Bank Credit Card","Flipkart Axis",R.drawable.brand_fk),
    Product("neo","Axis Bank NEO Credit Card","Axis Bank NEO",R.drawable.brand_neo),
    Product("myzone","Axis Bank MY ZONE Credit Card","Axis MY ZONE",R.drawable.brand_myzone),
    Product("millennia","FIRST Millennia Credit Card","IDFC FIRST Millennia",R.drawable.brand_first,"IDFC FIRST Bank"),
    Product("cred","CRED IndusInd Bank RuPay Credit Card","CRED IndusInd",R.drawable.brand_cred,"RuPay",true),
    Product("diners","HDFC Bank Diners Club Privilege Credit Card","Diners Club Privilege",R.drawable.brand_diners)
)

val SourceType.isCredit get() = this == SourceType.Card || this == SourceType.RuPay
val SourceType.section get() = when (this) {
    SourceType.Bank -> 0
    SourceType.Debit -> 2
    else -> 1
}
val walletTabs = listOf("UPI","Credit","Debit")
fun Source.productDetails(): Product? {
    val options = if (type.isCredit) creditCards else banks
    if (product != null) return options.find { it.key == product }
    // Recognise existing nicknames without changing historical IDs or renaming accounts.
    val lower = name.lowercase()
    if (type.isCredit) return when {
        "amazon" in lower && "icici" in lower -> creditCards.first()
        else -> options.find { it.short.equals(name,true) }
    }
    return options.find { lower.startsWith(it.key) || lower.startsWith(it.title.lowercase()) }
}
fun Source.displayName() = name + (lastFour?.let { " •• $it" } ?: "")

fun Ledger.paymentSources(): List<Source> {
    val latest = entries.asSequence().filter { it.kind == Kind.Expense }.mapNotNull { it.sourceId }.distinct()
        .withIndex().associate { it.value to it.index }
    return sources.filterNot { it.archived }.sortedWith(compareByDescending<Source> { it.pinned }
        .thenBy { latest[it.id] ?: Int.MAX_VALUE }.thenBy { it.name.lowercase() })
}

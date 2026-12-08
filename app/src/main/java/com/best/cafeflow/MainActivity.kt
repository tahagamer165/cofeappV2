package com.best.cafeflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.best.cafeflow.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

private val Ink = Color(0xFF10100F)
private val Panel = Color(0xFF1B1A18)
private val Panel2 = Color(0xFF24221F)
private val Caramel = Color(0xFFD99A5B)
private val Cream = Color(0xFFF4E9DC)
private val Muted = Color(0xFFAAA096)
private val Green = Color(0xFF80B89A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = CafeDatabase.get(this)
        val vm = CafeViewModel(db)
        setContent { CafeTheme { CafeApp(vm) } }
    }
}

class CafeViewModel(private val db: CafeDatabase) : ViewModel() {
    val products = db.dao().products().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val orders = db.dao().orders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val todaySales = db.dao().salesSince(dayStart()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val todayCount = db.dao().orderCountSince(dayStart()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    var notice by mutableStateOf<String?>(null)
    init {
        viewModelScope.launch {
            if (db.dao().products().first().isEmpty()) {
                listOf(
                    Product(name="اسپرسو", category="قهوه", price=85000),
                    Product(name="آمریکانو", category="قهوه", price=110000),
                    Product(name="لاته", category="قهوه", price=145000),
                    Product(name="کاپوچینو", category="قهوه", price=140000),
                    Product(name="کیک شکلاتی", category="کیک و دسر", price=120000),
                    Product(name="چیزکیک", category="کیک و دسر", price=135000),
                    Product(name="شربت", category="نوشیدنی", price=60000),
                    Product(name="آب معدنی", category="نوشیدنی", price=25000)
                ).forEach { db.dao().addProduct(it) }
            }
        }
    }
    fun saveProduct(name: String, category: String, price: Long) {
        viewModelScope.launch {
            if (name.isBlank() || price <= 0) { notice = "نام و قیمت معتبر وارد کنید"; return@launch }
            db.dao().addProduct(Product(name=name.trim(), category=category, price=price))
            notice = "محصول اضافه شد"
        }
    }
    fun removeProduct(p: Product) { viewModelScope.launch { db.dao().deleteProduct(p); notice = "محصول حذف شد" } }
    fun checkout(cart: Map<Product, Int>, payment: String) {
        viewModelScope.launch {
            if (cart.isEmpty()) return@launch
            val total = cart.entries.sumOf { it.key.price * it.value }
            db.withTransaction {
                val id = db.dao().addOrder(CafeOrder(total=total, payment=payment))
                db.dao().addItems(cart.map { OrderItem(orderId=id, productName=it.key.name, unitPrice=it.key.price, quantity=it.value) })
            }
            notice = "سفارش با موفقیت ثبت شد"
        }
    }
}

private fun dayStart(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}
private fun money(v: Long): String = NumberFormat.getInstance(Locale("fa", "IR")).format(v) + " تومان"

@Composable
fun CafeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Caramel, onPrimary = Ink, background = Ink, surface = Panel,
            onSurface = Cream, secondary = Green, onBackground = Cream
        ),
        content = content
    )
}

@Composable
fun CafeApp(vm: CafeViewModel) {
    val products by vm.products.collectAsState()
    val orders by vm.orders.collectAsState()
    val sales by vm.todaySales.collectAsState()
    val count by vm.todayCount.collectAsState()
    var tab by remember { mutableStateOf("خانه") }
    var cart by remember { mutableStateOf<Map<Product, Int>>(emptyMap()) }
    var showAdd by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }

    LaunchedEffect(vm.notice) {
        if (vm.notice != null) { kotlinx.coroutines.delay(2200); vm.notice = null }
    }

    Scaffold(
        containerColor = Ink,
        bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Cream) {
                val entries = listOf("خانه" to Icons.Rounded.Dashboard, "سفارش" to Icons.Rounded.PointOfSale,
                    "محصولات" to Icons.Rounded.Coffee, "فروش" to Icons.Rounded.BarChart)
                entries.forEach { (label, icon) ->
                    NavigationBarItem(
                        selected = tab == label, onClick = { tab = label },
                        icon = { Icon(icon, null) }, label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Caramel, selectedTextColor = Caramel,
                            indicatorColor = Caramel.copy(alpha=.14f), unselectedIconColor = Muted, unselectedTextColor = Muted)
                    )
                }
            }
        },   
    snackbarHost = {
        vm.notice?.let { msg ->
            Snackbar(
                modifier = Modifier.padding(12.dp),
                containerColor = Panel2,
                contentColor = Cream
            ) {
                Text(msg, color = Cream)
            }
        }
    }
    ) { padding ->
        AnimatedContent(tab, transitionSpec = {
            (fadeIn(tween(180)) + slideInHorizontally { it / 12 }) togetherWith
                (fadeOut(tween(120)) + slideOutHorizontally { -it / 18 })
        }, modifier = Modifier.padding(padding), label = "page") { page ->
            when (page) {
                "خانه" -> Dashboard(sales, count, products.size, orders.size, onOrder={tab="سفارش"}, onProducts={tab="محصولات"})
                "سفارش" -> OrderScreen(products, cart, onCart={cart=it}, onCheckout={showCheckout=true})
                "محصولات" -> ProductsScreen(products, onAdd={showAdd=true}, onDelete=vm::removeProduct)
                else -> HistoryScreen(orders)
            }
        }
    }

    if (showAdd) AddProductDialog(onDismiss={showAdd=false}, onSave={n,c,p -> vm.saveProduct(n,c,p); showAdd=false})
    if (showCheckout) CheckoutDialog(
        total=cart.entries.sumOf { it.key.price * it.value },
        onDismiss={showCheckout=false},
        onConfirm={payment -> vm.checkout(cart,payment); cart=emptyMap(); showCheckout=false; tab="خانه"}
    )
}

@Composable
fun PageHeader(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
        Column {
            Text(title, fontSize=25.sp, fontWeight=FontWeight.Bold, color=Cream)
            if (subtitle != null) Text(subtitle, color=Muted, fontSize=12.sp)
        }
        trailing?.invoke()
    }
}

@Composable
fun Dashboard(sales: Long, count: Int, productCount: Int, orderCount: Int, onOrder:()->Unit, onProducts:()->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=20.dp), contentPadding=PaddingValues(top=28.dp,bottom=24.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Caramel), contentAlignment=Alignment.Center) {
                    Icon(Icons.Rounded.Coffee, null, tint=Ink, modifier=Modifier.size(25.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("CAFE FLOW", color=Caramel, fontWeight=FontWeight.ExtraBold, letterSpacing=2.sp, fontSize=13.sp)
                    Text("دستیار هوشمند کافه", color=Muted, fontSize=12.sp)
                }
                Icon(Icons.Rounded.WifiOff, null, tint=Green)
                Spacer(Modifier.width(5.dp))
                Text("آفلاین", color=Green, fontSize=11.sp)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(
                Brush.linearGradient(listOf(Color(0xFF3A2A20), Color(0xFF201B17)))
            ).border(1.dp, Caramel.copy(alpha=.25f), RoundedCornerShape(25.dp)).padding(20.dp)) {
                Text("فروش امروز", color=Muted, fontSize=13.sp)
                Spacer(Modifier.height(8.dp))
                Text(money(sales), color=Cream, fontSize=27.sp, fontWeight=FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Rounded.TrendingUp, null, tint=Green, modifier=Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("$count سفارش ثبت‌شده امروز", color=Green, fontSize=12.sp)
                }
            }
        }
        item { Text("دسترسی سریع", color=Cream, fontSize=17.sp, fontWeight=FontWeight.Bold) }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                QuickAction("ثبت سفارش", "سفارش جدید", Icons.Rounded.AddShoppingCart, Modifier.weight(1f), onOrder)
                QuickAction("محصولات", "$productCount محصول", Icons.Rounded.Coffee, Modifier.weight(1f), onProducts)
            }
        }
        item { Text("نمای کلی", color=Cream, fontSize=17.sp, fontWeight=FontWeight.Bold) }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                StatCard("کل سفارش‌ها", orderCount.toString(), Icons.Rounded.ReceiptLong, Modifier.weight(1f))
                StatCard("محصولات فعال", productCount.toString(), Icons.Rounded.Inventory2, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(16.dp), verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, null, tint=Green)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("اطلاعات روی دستگاه ذخیره می‌شود", color=Cream, fontWeight=FontWeight.SemiBold, fontSize=13.sp)
                    Text("برای ثبت سفارش نیازی به اینترنت نیست", color=Muted, fontSize=11.sp)
                }
            }
        }
    }
}

@Composable
fun QuickAction(title:String, sub:String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier:Modifier, onClick:()->Unit) {
    Card(onClick=onClick, modifier=modifier, shape=RoundedCornerShape(20.dp), colors=CardDefaults.cardColors(containerColor=Panel)) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, null, tint=Caramel, modifier=Modifier.size(25.dp))
            Spacer(Modifier.height(17.dp))
            Text(title, color=Cream, fontWeight=FontWeight.Bold)
            Text(sub, color=Muted, fontSize=11.sp)
        }
    }
}

@Composable
fun StatCard(title:String, value:String, icon:androidx.compose.ui.graphics.vector.ImageVector, modifier:Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Panel).padding(16.dp)) {
        Icon(icon, null, tint=Caramel)
        Spacer(Modifier.height(12.dp))
        Text(value, color=Cream, fontSize=22.sp, fontWeight=FontWeight.Bold)
        Text(title, color=Muted, fontSize=11.sp)
    }
}

@Composable
fun OrderScreen(products:List<Product>, cart:Map<Product,Int>, onCart:(Map<Product,Int>)->Unit, onCheckout:()->Unit) {
    var category by remember { mutableStateOf("همه") }
    var search by remember { mutableStateOf("") }
    val categories = listOf("همه") + products.map { it.category }.distinct()
    val shown = products.filter { (category=="همه" || it.category==category) && it.name.contains(search,true) }
    val total = cart.entries.sumOf { it.key.price * it.value }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp)) {
        Spacer(Modifier.height(24.dp))
        PageHeader("ثبت سفارش", "محصولات را انتخاب و تعداد را مشخص کنید")
        Spacer(Modifier.height(15.dp))
        OutlinedTextField(search, {search=it}, modifier=Modifier.fillMaxWidth(), placeholder={Text("جستجوی محصول...")}, leadingIcon={Icon(Icons.Rounded.Search,null)},
            singleLine=true, shape=RoundedCornerShape(16.dp), colors=fieldColors())
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
                FilterChip(selected=category==c, onClick={category=c}, label={Text(c)}, colors=FilterChipDefaults.filterChipColors(
                    selectedContainerColor=Caramel, selectedLabelColor=Ink, labelColor=Muted))
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(8.dp), contentPadding=PaddingValues(bottom=12.dp)) {
            items(shown, key={it.id}) { p ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(12.dp), verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Caramel.copy(alpha=.14f)), contentAlignment=Alignment.Center) {
                        Icon(Icons.Rounded.LocalCafe, null, tint=Caramel)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color=Cream, fontWeight=FontWeight.SemiBold)
                        Text(money(p.price), color=Muted, fontSize=11.sp)
                    }
                    val qty = cart[p] ?: 0
                    if (qty > 0) {
                        IconButton(onClick={val m=cart.toMutableMap(); if(qty==1)m.remove(p) else m[p]=qty-1; onCart(m)}) { Icon(Icons.Rounded.RemoveCircleOutline,null,tint=Caramel) }
                        Text(qty.toString(), color=Cream, fontWeight=FontWeight.Bold)
                    }
                    IconButton(onClick={val m=cart.toMutableMap(); m[p]=(m[p]?:0)+1; onCart(m)}) { Icon(Icons.Rounded.AddCircle,null,tint=Caramel) }
                }
            }
        }
        AnimatedVisibility(cart.isNotEmpty(), enter=slideInVertically()+fadeIn(), exit=fadeOut()) {
            Row(Modifier.fillMaxWidth().padding(bottom=12.dp).clip(RoundedCornerShape(20.dp)).background(Caramel).clickable { onCheckout() }.padding(16.dp), verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${cart.values.sum()} قلم در سفارش", color=Ink, fontSize=12.sp)
                    Text(money(total), color=Ink, fontWeight=FontWeight.Bold, fontSize=17.sp)
                }
                Text("ادامه و تسویه", color=Ink, fontWeight=FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowBack, null, tint=Ink)
            }
        }
    }
}

@Composable
fun ProductsScreen(products:List<Product>, onAdd:()->Unit, onDelete:(Product)->Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal=18.dp)) {
        Spacer(Modifier.height(25.dp))
        PageHeader("محصولات", "${products.size} محصول ثبت‌شده") {
            FilledIconButton(onClick=onAdd, colors=IconButtonDefaults.filledIconButtonColors(containerColor=Caramel, contentColor=Ink)) {
                Icon(Icons.Rounded.Add,null)
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp), contentPadding=PaddingValues(bottom=20.dp)) {
            items(products, key={it.id}) { p ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(14.dp), verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Coffee, null, tint=Caramel, modifier=Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color=Cream, fontWeight=FontWeight.SemiBold)
                        Text(p.category, color=Muted, fontSize=11.sp)
                    }
                    Text(money(p.price), color=Caramel, fontSize=12.sp, fontWeight=FontWeight.Bold)
                    IconButton(onClick={onDelete(p)}) { Icon(Icons.Rounded.DeleteOutline,null,tint=Muted) }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(orders:List<CafeOrder>) {
    Column(Modifier.fillMaxSize().padding(horizontal=18.dp)) {
        Spacer(Modifier.height(25.dp))
        PageHeader("تاریخچه فروش", "${orders.size} سفارش ثبت‌شده")
        Spacer(Modifier.height(16.dp))
        if (orders.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.ReceiptLong,null,tint=Muted,modifier=Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("هنوز سفارشی ثبت نشده", color=Muted)
                }
            }
        } else LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
            items(orders, key={it.id}) { o ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(15.dp), verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("سفارش #${o.id}", color=Cream, fontWeight=FontWeight.Bold)
                        Text(SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale("fa")).format(Date(o.createdAt)), color=Muted, fontSize=11.sp)
                        Text(o.payment, color=Green, fontSize=11.sp)
                    }
                    Text(money(o.total), color=Caramel, fontWeight=FontWeight.Bold, fontSize=13.sp)
                }
            }
        }
    }
}

@Composable
fun AddProductDialog(onDismiss:()->Unit, onSave:(String,String,Long)->Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("قهوه") }
    val cats = listOf("قهوه","نوشیدنی","کیک و دسر","غذا","سایر")
    AlertDialog(onDismissRequest=onDismiss, containerColor=Panel, title={Text("افزودن محصول",color=Cream,fontWeight=FontWeight.Bold)},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name,{name=it},label={Text("نام محصول")},singleLine=true,colors=fieldColors())
                OutlinedTextField(price,{price=it.filter(Char::isDigit)},label={Text("قیمت به تومان")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),colors=fieldColors())
                Text("دسته‌بندی",color=Muted,fontSize=12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    cats.forEach { c -> FilterChip(selected=category==c,onClick={category=c},label={Text(c)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Caramel,selectedLabelColor=Ink,labelColor=Muted)) }
                }
            }
        },
        confirmButton={TextButton(onClick={onSave(name,category,price.toLongOrNull()?:0)}){Text("ذخیره",color=Caramel)}},
        dismissButton={TextButton(onClick=onDismiss){Text("انصراف",color=Muted)}})
}

@Composable
fun CheckoutDialog(total:Long, onDismiss:()->Unit, onConfirm:(String)->Unit) {
    var payment by remember { mutableStateOf("نقدی") }
    AlertDialog(onDismissRequest=onDismiss, containerColor=Panel,
        title={Text("تسویه سفارش",color=Cream,fontWeight=FontWeight.Bold)},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("مبلغ نهایی",color=Muted)
                Text(money(total),color=Caramel,fontSize=22.sp,fontWeight=FontWeight.Bold)
                Text("روش پرداخت",color=Muted,fontSize=12.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf("نقدی","کارت‌خوان","کارت به کارت").forEach {
                        FilterChip(selected=payment==it,onClick={payment=it},label={Text(it)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Caramel,selectedLabelColor=Ink,labelColor=Muted))
                    }
                }
            }
        },
        confirmButton={TextButton(onClick={onConfirm(payment)}){Text("ثبت نهایی سفارش",color=Caramel)}},
        dismissButton={TextButton(onClick=onDismiss){Text("بازگشت",color=Muted)}})
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor=Caramel, unfocusedBorderColor=Muted.copy(alpha=.35f),
    focusedLabelColor=Caramel, unfocusedLabelColor=Muted,
    focusedTextColor=Cream, unfocusedTextColor=Cream, cursorColor=Caramel
)

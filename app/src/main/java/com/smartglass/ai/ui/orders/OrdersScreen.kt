package com.smartglass.ai.ui.orders

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(onNavigateBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Orders", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp)) {
            ScrollableTabRow(
                selectedTabIndex = 0,
                edgePadding = 0.dp,
                divider = {},
                indicator = {}
            ) {
                Tab(selected = true, onClick = { }, text = { Text("Processing") })
                Tab(selected = false, onClick = { }, text = { Text("Shipped") })
                Tab(selected = false, onClick = { }, text = { Text("Delivered") })
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(sampleOrders) { order ->
                    OrderCard(order)
                }
            }
        }
    }
}

@Composable
fun OrderCard(order: Order) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            // Placeholder for product image
            Box(
                modifier = Modifier.size(60.dp).padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color.LightGray)
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Order #${order.id}", fontWeight = FontWeight.Bold)
                Text(text = order.date, fontSize = 12.sp, color = Color.Gray)
                Text(text = "$${order.price}", fontWeight = FontWeight.SemiBold)
            }
            
            Text(
                text = order.status,
                color = if (order.status == "Delivered") Color.Green else Color(0xFFFF9800),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}

data class Order(val id: String, val date: String, val price: String, val status: String)

val sampleOrders = listOf(
    Order("12345", "May 15, 2024", "199.00", "Delivered"),
    Order("12346", "May 18, 2024", "89.00", "Shipped"),
    Order("12347", "May 20, 2024", "49.00", "Processing")
)

package com.smartglass.ai.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateToEditInfo: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToInterested: () -> Unit,
    onNavigateToDevices: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            
            // User Avatar
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEEEEEE)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.LightGray)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Kumar Gandhudl", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("kumar@gmail.com", color = Color.Gray, fontSize = 14.sp)
            Text("Customer ID: SG12345", style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Options List
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ProfileOption(title = "Edit Info", icon = Icons.Default.Edit, onClick = onNavigateToEditInfo)
                ProfileOption(title = "Orders", icon = Icons.Default.Receipt, onClick = onNavigateToOrders)
                ProfileOption(title = "Interested Items", icon = Icons.Default.Favorite, onClick = onNavigateToInterested)
                ProfileOption(title = "Connected Devices", icon = Icons.Default.Devices, onClick = onNavigateToDevices)
                ProfileOption(title = "Settings", icon = Icons.Default.Settings, onClick = onNavigateToSettings)
                ProfileOption(title = "About", icon = Icons.Default.Info, onClick = onNavigateToAbout)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = { },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Logout", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun ProfileOption(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(20.dp))
        }
    }
}

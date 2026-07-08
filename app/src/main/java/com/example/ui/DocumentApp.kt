package com.example.ui

import android.app.Activity
import com.example.ui.theme.neonCapsule
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Annotation
import com.example.data.Document
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentApp(viewModel: DocumentViewModel) {
    val context = LocalContext.current
    val docs by viewModel.documents.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteDocuments.collectAsStateWithLifecycle()
    val trashedDocs by viewModel.trashedDocuments.collectAsStateWithLifecycle()
    val selectedDoc by viewModel.selectedDocument.collectAsStateWithLifecycle()
    val pref by viewModel.preferences.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("Dashboard") }
    var showSecurityOverlay by remember { mutableStateOf(pref.isAppLockEnabled) }
    var pinInput by remember { mutableStateOf("") }
    var isPinIncorrect by remember { mutableStateOf(false) }

    // Initialize TTS
    var tts: TextToSpeech? by remember { mutableStateOf(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                tts?.language = Locale.US
            }
        }
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    val darkThemeSetting = when (pref.theme) {
        AppThemeSetting.SYSTEM -> isSystemInDarkTheme()
        AppThemeSetting.DARK -> true
        AppThemeSetting.LIGHT -> false
    }
    val themeAccentColor = Color(pref.accentColorArgb)

    MyApplicationTheme(
        darkTheme = darkThemeSetting,
        accentColor = themeAccentColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (showSecurityOverlay) {
                // PIN Lock screen overlay
                AppLockScreen(
                    onUnlock = {
                        if (pinInput == pref.pinCode) {
                            showSecurityOverlay = false
                            isPinIncorrect = false
                        } else {
                            isPinIncorrect = true
                        }
                        pinInput = ""
                    },
                    pinInput = pinInput,
                    onPinChange = { pinInput = it },
                    isIncorrect = isPinIncorrect,
                    onGuestMode = {
                        // Allow entering in Guest Mode with empty database simulation
                        showSecurityOverlay = false
                        Toast.makeText(context, "Entered in Guest Mode", Toast.LENGTH_SHORT).show()
                    }
                )
            } else {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            BottomNavigationBar(
                activeTab = activeTab,
                onTabSelected = { tab ->
                    activeTab = tab
                    viewModel.clearAllAiStates()
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { activeTab = "Scanner" },
                containerColor = Color(0xFF2563EB),
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .offset(y = 24.dp)
                    .size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Document",
                    modifier = Modifier.size(32.dp)
                )
            }
        },
        floatingActionButtonPosition = FabPosition.Center
    ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                fadeIn() togetherWith fadeOut()
                            },
                            label = "TabTransition"
                        ) { targetTab ->
                            when (targetTab) {
                                "Dashboard" -> DashboardScreen(
                                    viewModel = viewModel,
                                    onViewDoc = { doc ->
                                        viewModel.selectedDocument.value = doc
                                        activeTab = "Viewer"
                                    },
                                    onStartScan = { activeTab = "Scanner" },
                                    onStartToolkit = { activeTab = "Toolkit" },
                                    onGoToContact = { activeTab = "Contact" }
                                )
                                "Viewer" -> ViewerScreen(
                                    viewModel = viewModel,
                                    tts = tts,
                                    isTtsReady = isTtsReady,
                                    onGoToAi = { activeTab = "AI Hub" }
                                )
                                "Scanner" -> ScannerScreen(viewModel = viewModel)
                                "Toolkit" -> ToolkitScreen(viewModel = viewModel)
                                "AI Hub" -> AiHubScreen(viewModel = viewModel)
                                "Files" -> FilesScreen(
                                    viewModel = viewModel,
                                    onViewDoc = { doc ->
                                        viewModel.selectedDocument.value = doc
                                        activeTab = "Viewer"
                                    }
                                )
                                "Settings" -> SettingsScreen(viewModel = viewModel)
                                "Contact" -> ContactScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- NAVIGATION ---

@Composable
fun BottomNavigationBar(activeTab: String, onTabSelected: (String) -> Unit) {
    val items = listOf(
        NavigationItem("Dashboard", "Home", Icons.Default.Home, Icons.Outlined.Home),
        NavigationItem("Files", "Files", Icons.Default.Folder, Icons.Outlined.Folder),
        NavigationItem("Toolkit", "Tools", Icons.Default.Build, Icons.Outlined.Build),
        NavigationItem("AI Hub", "Insights", Icons.Default.AutoAwesome, Icons.Outlined.AutoAwesome)
    )

    Surface(
        color = Color.White,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.take(2).forEach { item ->
                BottomNavItem(
                    item = item,
                    selected = activeTab == item.id,
                    onClick = { onTabSelected(item.id) }
                )
            }
            Spacer(modifier = Modifier.width(56.dp)) // Space for FAB
            items.takeLast(2).forEach { item ->
                BottomNavItem(
                    item = item,
                    selected = activeTab == item.id,
                    onClick = { onTabSelected(item.id) }
                )
            }
        }
    }
}

@Composable
fun BottomNavItem(item: NavigationItem, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .background(if (selected) Color(0xFFD3E3FD) else Color.Transparent, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) item.activeIcon else item.inactiveIcon,
                contentDescription = item.title,
                tint = if (selected) Color(0xFF2563EB) else Color(0xFF94A3B8),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.title,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color(0xFF2563EB) else Color(0xFF94A3B8)
        )
    }
}

data class NavigationItem(
    val id: String,
    val title: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
)

// --- PIN LOCK OVERLAY ---

@Composable
fun AppLockScreen(
    onUnlock: () -> Unit,
    pinInput: String,
    onPinChange: (String) -> Unit,
    isIncorrect: Boolean,
    onGuestMode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0F172A),
                        Color(0xFF1E293B)
                    )
                )
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Lock icon",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "DocuKit App Locked",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "Please enter your PIN to continue securely",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray,
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = pinInput,
            onValueChange = { if (it.length <= 6) onPinChange(it) },
            label = { Text("Enter PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onUnlock() }),
            isError = isIncorrect,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .testTag("pin_input_field"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Gray
            )
        )

        if (isIncorrect) {
            Text(
                text = "Incorrect PIN. Try again.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onUnlock,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(48.dp)
                .testTag("unlock_button")
        ) {
            Text("Unlock App", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onGuestMode) {
            Text("Continue in Guest Mode", color = MaterialTheme.colorScheme.primary)
        }
    }
}

// --- GLASSMORPHIC CARD COMPONENT ---

@Composable
fun GlassmorphicCard(
    modifier: Modifier = Modifier,
    borderWidth: Float = 1.5f,
    content: @Composable ColumnScope.() -> Unit
) {
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
    val cardColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)

    Card(
        modifier = modifier
            .drawBehind {
                drawRect(
                    color = cardColor
                )
                // Bottom and Right border highlighting to create structural depth
                drawLine(
                    color = outlineColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = borderWidth
                )
                drawLine(
                    color = outlineColor,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = borderWidth
                )
            },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(borderWidth.dp, outlineColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

// --- DASHBOARD SCREEN ---

@Composable
fun DashboardScreen(
    viewModel: DocumentViewModel,
    onViewDoc: (Document) -> Unit,
    onStartScan: () -> Unit,
    onStartToolkit: () -> Unit,
    onGoToContact: () -> Unit
) {
    val docs by viewModel.documents.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteDocuments.collectAsStateWithLifecycle()
    val search by viewModel.searchQuery.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val simpleDateFormat = SimpleDateFormat("MMM dd, yyyy - HH:mm", Locale.getDefault())

    // Simulated storage metrics
    val offlineCacheSize = remember(docs) {
        val totalBytes = docs.sumOf { it.fileSize }
        val df = DecimalFormat("#.##")
        if (totalBytes < 1024) "${totalBytes} B"
        else if (totalBytes < 1024 * 1024) "${df.format(totalBytes / 1024.0)} KB"
        else "${df.format(totalBytes / (1024.0 * 1024.0))} MB"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // GREETING HEADER
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFFD3E3FD), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("A", color = Color(0xFF041E49), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "BLVCK DOC",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "Workspace",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onGoToContact) {
                        Icon(Icons.Default.ContactSupport, contentDescription = "Developer Contact", tint = Color(0xFF334155))
                    }
                    IconButton(onClick = { /* Action */ }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color(0xFF334155))
                    }
                }
            }
        }

        // SEARCH BAR
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { viewModel.searchQuery.value = it },
                placeholder = { Text("Search documents...", color = Color(0xFF64748B), fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Color(0xFF64748B)) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_bar"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFFEEF3FA),
                    unfocusedContainerColor = Color(0xFFEEF3FA),
                    focusedBorderColor = Color(0xFF60A5FA),
                    unfocusedBorderColor = Color.Transparent,
                )
            )
        }

        // DASHBOARD CONTENT GRID
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                
                // STORAGE USAGE WIDGET
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neonCapsule(isSystemInDarkTheme())
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Text("Storage Usage", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text("78%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                            Box(modifier = Modifier.fillMaxWidth(0.78f).fillMaxHeight().background(MaterialTheme.colorScheme.primary, CircleShape))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("11.7 GB Used", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("15 GB Total", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // QUICK ACTIONS GRID
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left Column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ActionGridCard(
                            title = "Scan",
                            subtitle = "Digitize docs",
                            icon = Icons.Default.CameraAlt,
                            containerColor = Color(0xFFEFF6FF),
                            iconColor = Color(0xFF2563EB),
                            modifier = Modifier.height(120.dp).testTag("btn_scan"),
                            onClick = onStartScan
                        )
                        ActionGridCard(
                            title = "Sign",
                            subtitle = "Add signature",
                            icon = Icons.Default.Create,
                            containerColor = Color(0xFFFEF2F2),
                            iconColor = Color(0xFFEF4444),
                            modifier = Modifier.height(100.dp).testTag("btn_sign"),
                            onClick = { Toast.makeText(context, "Sign tool opening...", Toast.LENGTH_SHORT).show() }
                        )
                    }
                    
                    // Right Column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ActionGridCard(
                            title = "Merge",
                            subtitle = "Combine PDFs",
                            icon = Icons.Default.MergeType,
                            containerColor = Color(0xFFF0FDF4),
                            iconColor = Color(0xFF16A34A),
                            modifier = Modifier.height(100.dp).testTag("btn_merge"),
                            onClick = onStartToolkit
                        )
                        ActionGridCard(
                            title = "AI Chat",
                            subtitle = "Ask documents",
                            icon = Icons.Default.AutoAwesome,
                            containerColor = Color(0xFFF5F3FF),
                            iconColor = Color(0xFF8B5CF6),
                            modifier = Modifier.height(120.dp).testTag("btn_ai_chat"),
                            onClick = {
                                viewModel.createNewDocument(
                                    title = "Imported_Doc_${System.currentTimeMillis() % 1000}.pdf",
                                    content = "Successfully imported local binary document. Ready for full OCR indexing, summaries, notes, annotations, and AI analysis."
                                )
                                Toast.makeText(context, "Document Imported & AI Ready!", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }

        // RECENT DOCUMENTS LIST
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Files",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "View all",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2563EB),
                    modifier = Modifier.clickable { /* No op */ }
                )
            }
        }

        if (docs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Empty",
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No documents found",
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        } else {
            items(docs.take(3)) { doc ->
                DocumentListItem(
                    doc = doc,
                    onView = { onViewDoc(doc) },
                    onFavorite = { viewModel.toggleFavorite(doc) },
                    onTrash = { viewModel.moveToTrash(doc) },
                    formattedDate = simpleDateFormat.format(Date(doc.timestamp))
                )
            }
        }

        // FAVORITES PANEL
        if (favorites.isNotEmpty()) {
            item {
                Text(
                    text = "Starred Vault Docs",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(favorites) { doc ->
                DocumentListItem(
                    doc = doc,
                    onView = { onViewDoc(doc) },
                    onFavorite = { viewModel.toggleFavorite(doc) },
                    onTrash = { viewModel.moveToTrash(doc) },
                    formattedDate = simpleDateFormat.format(Date(doc.timestamp))
                )
            }
        }
    }
}

@Composable
fun ActionGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .neonCapsule(isSystemInDarkTheme())
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(text = subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DocumentListItem(
    doc: Document,
    onView: () -> Unit,
    onFavorite: () -> Unit,
    onTrash: () -> Unit,
    formattedDate: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_item_${doc.id}")
            .neonCapsule(isSystemInDarkTheme())
            .clickable(onClick = onView)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (doc.content.startsWith("ENCRYPTED_LOCK_PIN:")) Color(0xFFFEF2F2) else Color(0xFFEFF6FF),
                        RoundedCornerShape(8.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (doc.content.startsWith("ENCRYPTED_LOCK_PIN:")) Icons.Default.Lock else Icons.Default.PictureAsPdf,
                    contentDescription = "PDF File",
                    tint = if (doc.content.startsWith("ENCRYPTED_LOCK_PIN:")) Color(0xFFEF4444) else Color(0xFF3B82F6),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Edited 2h ago • ${doc.fileSize / 1024} KB",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    imageVector = if (doc.isFavorite) Icons.Default.Star else Icons.Default.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (doc.isFavorite) Color(0xFFF59E0B) else Color(0xFFCBD5E1)
                )
            }
            IconButton(onClick = onTrash) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Options",
                    tint = Color(0xFFCBD5E1)
                )
            }
        }
    }
}

// --- DOCUMENT VIEWER SCREEN ---

@Composable
fun ViewerScreen(
    viewModel: DocumentViewModel,
    tts: TextToSpeech?,
    isTtsReady: Boolean,
    onGoToAi: () -> Unit
) {
    val selectedDoc by viewModel.selectedDocument.collectAsStateWithLifecycle()
    val activeAnnotations by viewModel.currentAnnotations.collectAsStateWithLifecycle()
    val context = LocalContext.current

    if (selectedDoc == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.MenuBook,
                    contentDescription = "No Document",
                    tint = Color.LightGray,
                    modifier = Modifier.size(96.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Document Selected",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Select any document from the Dashboard or Files tab to read, highlight, annotate, draw, and audit.",
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                )
            }
        }
        return
    }

    val doc = selectedDoc!!

    // Handle locked PDFs
    var showUnlockPrompt by remember(doc.id) { mutableStateOf(viewModel.isDocLocked(doc)) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) }

    if (showUnlockPrompt) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Locked PDF", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Protected Document", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "This document is encrypted and password-protected locally. Enter password to view contents.",
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
            OutlinedTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = { Text("Enter Document Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                isError = passwordError,
                modifier = Modifier.fillMaxWidth(0.8f)
            )
            if (passwordError) {
                Text("Incorrect password, please try again.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {
                val success = viewModel.unlockProtectedDocument(doc, passwordInput)
                if (success) {
                    showUnlockPrompt = false
                    passwordError = false
                } else {
                    passwordError = true
                }
                passwordInput = ""
            }) {
                Text("Unlock PDF")
            }
        }
        return
    }

    val displayContent = remember(doc) {
        if (doc.content.startsWith("ENCRYPTED_LOCK_PIN:")) {
            doc.content.split("\n").drop(1).joinToString("\n")
        } else doc.content
    }

    var zoomScale by remember { mutableStateOf(1f) }
    var textSearchQuery by remember { mutableStateOf("") }
    var isDarkReadingMode by remember { mutableStateOf(false) }
    var isReadingAloud by remember { mutableStateOf(false) }

    // Floating note / drawing options
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var noteInput by remember { mutableStateOf("") }
    var activeAnnotationType by remember { mutableStateOf("highlight") } // highlight, underline, strikethrough, note, drawing

    // Freehand drawing support
    var isDrawingModeActive by remember { mutableStateOf(false) }
    var drawingPoints = remember { mutableStateListOf<Offset>() }

    Column(modifier = Modifier.fillMaxSize()) {
        // TOP CONTROL TOOLBAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.selectedDocument.value = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = doc.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Dark reading mode toggle
                IconButton(onClick = { isDarkReadingMode = !isDarkReadingMode }) {
                    Icon(
                        imageVector = if (isDarkReadingMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Theme Toggle"
                    )
                }

                // AI Assistant link
                IconButton(onClick = onGoToAi) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Ask Gemini AI",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                // TTS Read Aloud
                IconButton(
                    onClick = {
                        if (isReadingAloud) {
                            tts?.stop()
                            isReadingAloud = false
                        } else {
                            if (isTtsReady) {
                                isReadingAloud = true
                                tts?.speak(displayContent, TextToSpeech.QUEUE_FLUSH, null, "DocReaderTTS")
                            } else {
                                Toast.makeText(context, "TTS not ready yet", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (isReadingAloud) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = "Read Aloud",
                        tint = if (isReadingAloud) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }

                // PDF Lock management
                IconButton(onClick = {
                    if (doc.content.startsWith("ENCRYPTED_LOCK_PIN:")) {
                        viewModel.removePasswordProtection(doc)
                        Toast.makeText(context, "Password protection removed", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.protectDocument(doc, "1234")
                        Toast.makeText(context, "Protected document with default PIN '1234'", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Icon(
                        imageVector = if (doc.content.startsWith("ENCRYPTED_LOCK_PIN:")) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = "Password Lock Toggle"
                    )
                }
            }
        }

        // TOOLBAR 2 (Zoom, Search, Annotate, Draw)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Zoom Controls
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.7f) }) {
                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Zoom Out")
                }
                Text("${(zoomScale * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = { zoomScale = (zoomScale + 0.15f).coerceAtMost(2.0f) }) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Zoom In")
                }
            }

            // Annotation selection pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        activeAnnotationType = "highlight"
                        isDrawingModeActive = false
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (activeAnnotationType == "highlight" && !isDrawingModeActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    )
                ) {
                    Icon(Icons.Default.BorderColor, contentDescription = "Highlight", tint = Color(0xFFFFEB3B))
                }

                IconButton(
                    onClick = {
                        isDrawingModeActive = true
                        activeAnnotationType = "drawing"
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isDrawingModeActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    )
                ) {
                    Icon(Icons.Default.Gesture, contentDescription = "Freehand Draw")
                }

                IconButton(
                    onClick = { showAddNoteDialog = true }
                ) {
                    Icon(Icons.Default.StickyNote2, contentDescription = "Sticky Note")
                }
            }
        }

        // TEXT SEARCH IN PDF BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textSearchQuery,
                onValueChange = { textSearchQuery = it },
                placeholder = { Text("Search text inside document...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (textSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { textSearchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )
        }

        // SCROLLABLE RENDER VIEWPORT (PAGINATED & STYLED)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (isDarkReadingMode) Color(0xFF1E293B) else Color.White)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .width((600 * zoomScale).dp)
                    .padding(24.dp)
                    .pointerInput(isDrawingModeActive) {
                        if (isDrawingModeActive) {
                            detectDragGestures(
                                onDragStart = { drawingPoints.clear() },
                                onDrag = { change: androidx.compose.ui.input.pointer.PointerInputChange, dragAmount: androidx.compose.ui.geometry.Offset ->
                                    change.consume()
                                    drawingPoints.add(change.position)
                                },
                                onDragEnd = {
                                    // Save drawing annotation
                                    val ptsStr = drawingPoints.joinToString(";") { "${it.x},${it.y}" }
                                    viewModel.addAnnotation(
                                        type = "drawing",
                                        pageNumber = 1,
                                        color = 0xFFFF0000.toInt(),
                                        data = ptsStr
                                    )
                                    drawingPoints.clear()
                                }
                            )
                        }
                    }
            ) {
                // PDF Text and Highlights Rendering block
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "--- PAGE 1 OF ${doc.pageCount} ---",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    val queryWords = textSearchQuery.trim()
                    if (queryWords.isNotEmpty() && displayContent.contains(queryWords, ignoreCase = true)) {
                        // Custom highlighting during text search
                        val parts = displayContent.split(Regex("(?i)$queryWords"))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = buildString {
                                    parts.forEachIndexed { idx, part ->
                                        append(part)
                                        if (idx < parts.size - 1) {
                                            append(" [FOUND: $queryWords] ")
                                        }
                                    }
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = (14 * zoomScale).sp,
                                color = if (isDarkReadingMode) Color.White else Color.Black
                            )
                        }
                    } else {
                        Text(
                            text = displayContent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = (14 * zoomScale).sp,
                            lineHeight = (20 * zoomScale).sp,
                            color = if (isDarkReadingMode) Color.White else Color.Black
                        )
                    }

                    // Render active saved Annotations / drawing paths / sticky notes
                    activeAnnotations.forEach { ann ->
                        if (ann.type == "note") {
                            Card(
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .fillMaxWidth(0.9f),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF08A))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PushPin, contentDescription = "Note", tint = Color.Red, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ann.data, fontSize = 12.sp, color = Color.Black)
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeAnnotation(ann) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Interactive canvas overlays for freehand drawing in-progress
                if (drawingPoints.isNotEmpty()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = Path()
                        drawingPoints.forEachIndexed { i, pt ->
                            if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(
                            path = path,
                            color = Color.Red,
                            style = Stroke(width = 6f, cap = StrokeCap.Round)
                        )
                    }
                }

                // Render saved drawings
                Canvas(modifier = Modifier.fillMaxSize()) {
                    activeAnnotations.filter { it.type == "drawing" }.forEach { ann ->
                        val pts = ann.data.split(";").mapNotNull {
                            val coords = it.split(",")
                            if (coords.size == 2) {
                                val x = coords[0].toFloatOrNull()
                                val y = coords[1].toFloatOrNull()
                                if (x != null && y != null) Offset(x, y) else null
                            } else null
                        }
                        if (pts.isNotEmpty()) {
                            val path = Path()
                            pts.forEachIndexed { i, pt ->
                                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = Color(ann.color),
                                style = Stroke(width = 6f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }
        }
    }

    // Sticky Note popup dialog
    if (showAddNoteDialog) {
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            title = { Text("Add Sticky Note") },
            text = {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    placeholder = { Text("Type annotations or comments here...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (noteInput.isNotBlank()) {
                        viewModel.addAnnotation("note", 1, 0xFFFBBF24.toInt(), noteInput)
                        noteInput = ""
                        showAddNoteDialog = false
                    }
                }) {
                    Text("Add Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// --- SECURE CAMERA DOCUMENT SCANNER ---

@Composable
fun ScannerScreen(viewModel: DocumentViewModel) {
    val context = LocalContext.current
    var isCameraActive by remember { mutableStateOf(false) }
    var multiPages = remember { mutableStateListOf<String>() }

    var detectionOverlayActive by remember { mutableStateOf(true) }
    var enhancementFilter by remember { mutableStateOf("Magic Color") } // Original, BW, Magic Color

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Camera Document Scanner",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Automatic boundary alignment and color mapping.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // CAMERA SIMULATOR PANEL WITH PERSPECTIVE GUIDES
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isCameraActive) {
                // Interactive Camera viewfinder simulation
                Box(modifier = Modifier.fillMaxSize()) {
                    // Simulating page layout with visual perspective lines
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (detectionOverlayActive) {
                            // Perspective crop box overlay
                            val path = Path().apply {
                                moveTo(size.width * 0.15f, size.height * 0.2f)
                                lineTo(size.width * 0.85f, size.height * 0.25f)
                                lineTo(size.width * 0.9f, size.height * 0.8f)
                                lineTo(size.width * 0.1f, size.height * 0.75f)
                                close()
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF0D9488),
                                style = Stroke(width = 6f)
                            )
                            // Draw corner handles
                            drawCircle(Color(0xFF0D9488), radius = 16f, center = Offset(size.width * 0.15f, size.height * 0.2f))
                            drawCircle(Color(0xFF0D9488), radius = 16f, center = Offset(size.width * 0.85f, size.height * 0.25f))
                            drawCircle(Color(0xFF0D9488), radius = 16f, center = Offset(size.width * 0.9f, size.height * 0.8f))
                            drawCircle(Color(0xFF0D9488), radius = 16f, center = Offset(size.width * 0.1f, size.height * 0.75f))
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Text("[Camera Frame: High-Res Document Alignment]", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Boundary tag indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Auto-Border Aligned", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                // Camera standby
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = "Camera",
                        tint = Color.LightGray,
                        modifier = Modifier.size(80.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { isCameraActive = true }) {
                        Text("Launch Smart Lens")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // FILTER AND TOGGLE BUTTONS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    detectionOverlayActive = !detectionOverlayActive
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (detectionOverlayActive) MaterialTheme.colorScheme.primary else Color.Gray
                )
            ) {
                Text("Border Guide")
            }

            // Capture button
            IconButton(
                onClick = {
                    if (isCameraActive) {
                        val scannedText = """
                            SCAN RESULT - PAGE ${multiPages.size + 1}
                            Captured on: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}
                            Filter setting: $enhancementFilter
                            
                            === DOCUMENT PARSED METADATA ===
                            This scanned page content simulates automatic high-precision optical alignment.
                            The Document Toolkit Scanner is processing spatial contrast and correcting skew coordinates.
                            
                            === DETECTED TEXT ===
                            - Secure Vault backup is active.
                            - Local system storage cached correctly.
                            - Client identity verified securely under hazaritachi@gmail.com.
                        """.trimIndent()
                        multiPages.add(scannedText)
                        Toast.makeText(context, "Page ${multiPages.size} Captured!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Start Camera first!", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            ) {
                Icon(Icons.Default.Camera, contentDescription = "Capture page", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
            }

            // Save scanned document
            Button(
                onClick = {
                    if (multiPages.isEmpty()) {
                        Toast.makeText(context, "Capture at least 1 page first", Toast.LENGTH_SHORT).show()
                    } else {
                        val mergedScanText = multiPages.joinToString("\n--- PAGE SPLIT ---\n")
                        viewModel.createNewDocument(
                            title = "Scan_Receipt_${System.currentTimeMillis() % 1000}.pdf",
                            content = mergedScanText,
                            folder = "Scans",
                            isScanned = true
                        )
                        multiPages.clear()
                        isCameraActive = false
                        Toast.makeText(context, "Saved scanned document directly to Vault!", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = multiPages.isNotEmpty()
            ) {
                Text("Save PDF (${multiPages.size})")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Enhancement filters mapping
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Filter: ", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            val filters = listOf("Original", "Black & White", "Magic Color")
            filters.forEach { filter ->
                val selected = enhancementFilter == filter
                Card(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clickable { enhancementFilter = filter },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = filter,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// --- PDF TOOLKIT SCREEN ---

@Composable
fun ToolkitScreen(viewModel: DocumentViewModel) {
    val docs by viewModel.documents.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedDocsToMerge = remember { mutableStateListOf<Document>() }
    var showMergeDialog by remember { mutableStateOf(false) }
    var mergeTitleInput by remember { mutableStateOf("") }

    var selectedToolkitDoc by remember { mutableStateOf<Document?>(null) }
    var watermarkText by remember { mutableStateOf("") }
    var pinToProtect by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "PDF Toolkit & Operations",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Apply powerful offline operations directly to your secure vault documents.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // TOOL 1: MERGE DOCUMENTS
        item {
            GlassmorphicCard(modifier = Modifier.fillMaxWidth()) {
                Text("Merge multiple PDFs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Select multiple documents and combine them into a single comprehensive PDF file.",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(onClick = { showMergeDialog = true }) {
                    Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select & Merge Files")
                }
            }
        }

        // TOOL 2: SINGLE DOCUMENT ACTION SELECTOR
        item {
            Text("Single File PDF Optimization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (docs.isEmpty()) {
            item {
                Text("Please import or capture a PDF to optimize.", color = Color.Gray, fontSize = 12.sp)
            }
        } else {
            item {
                var expanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedToolkitDoc?.title ?: "Select PDF Document...")
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        docs.forEach { doc ->
                            DropdownMenuItem(
                                text = { Text(doc.title) },
                                onClick = {
                                    selectedToolkitDoc = doc
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Action buttons triggered if a document is selected
        selectedToolkitDoc?.let { doc ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Optimization Tools for: ${doc.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(12.dp))

                        // Split & Compress actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.splitDocument(doc)
                                    Toast.makeText(context, "Document Split Completed!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Split PDF")
                            }

                            Button(
                                onClick = {
                                    viewModel.compressDocument(doc)
                                    Toast.makeText(context, "Compressed to save storage!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Compress, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Compress PDF")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Watermark action
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = watermarkText,
                                onValueChange = { watermarkText = it },
                                label = { Text("Watermark text") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (watermarkText.isNotBlank()) {
                                        viewModel.watermarkDocument(doc, watermarkText)
                                        watermarkText = ""
                                        Toast.makeText(context, "Watermark printed securely!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.height(56.dp)
                            ) {
                                Text("Stamp")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Page Numbers and Simple Rotation actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.addPageNumbers(doc)
                                    Toast.makeText(context, "Page numbers printed successfully!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Add Page Numbers")
                            }

                            Button(
                                onClick = {
                                    Toast.makeText(context, "Document layout rotated 90°", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Rotate 90°")
                            }
                        }
                    }
                }
            }
        }
    }

    // Merge documents dialog picker
    if (showMergeDialog) {
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("Select PDFs to Merge") },
            text = {
                Column {
                    OutlinedTextField(
                        value = mergeTitleInput,
                        onValueChange = { mergeTitleInput = it },
                        label = { Text("Title for Merged PDF") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )

                    Text("Tap documents to add to merging pool:", fontWeight = FontWeight.Bold, fontSize = 12.sp)

                    Box(modifier = Modifier.height(180.dp)) {
                        LazyColumn {
                            items(docs) { doc ->
                                val isSelected = selectedDocsToMerge.contains(doc)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isSelected) selectedDocsToMerge.remove(doc)
                                            else selectedDocsToMerge.add(doc)
                                        }
                                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(doc.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (selectedDocsToMerge.size >= 2 && mergeTitleInput.isNotBlank()) {
                        viewModel.mergeDocuments(selectedDocsToMerge, mergeTitleInput)
                        selectedDocsToMerge.clear()
                        mergeTitleInput = ""
                        showMergeDialog = false
                        Toast.makeText(context, "Merged document created successfully!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Select at least 2 documents and provide a title", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("Merge (${selectedDocsToMerge.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    selectedDocsToMerge.clear()
                    showMergeDialog = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// --- GEMINI AI HUB SCREEN ---

@Composable
fun AiHubScreen(viewModel: DocumentViewModel) {
    val selectedDoc by viewModel.selectedDocument.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val explainState by viewModel.explanationState.collectAsStateWithLifecycle()
    val qaState by viewModel.qaState.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val flashcardsState by viewModel.flashcardsState.collectAsStateWithLifecycle()
    val mcqState by viewModel.mcqState.collectAsStateWithLifecycle()

    var customQuestionInput by remember { mutableStateOf("") }
    val context = LocalContext.current

    if (selectedDoc == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "AI Hub",
                    tint = Color.LightGray,
                    modifier = Modifier.size(96.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Document Selected for Gemini AI Analysis",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Please select any active PDF document from the Dashboard or Files tab first, then navigate here for summarization, complex audits, study guides, and Q&A chat.",
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                )
            }
        }
        return
    }

    val doc = selectedDoc!!

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Gemini Document Co-Pilot",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Query: \"${doc.title}\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        // CHAT / Q&A CARD
        item {
            GlassmorphicCard(modifier = Modifier.fillMaxWidth()) {
                Text("Ask Document anything", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Gemini reads and references pages instantly.", fontSize = 11.sp, color = Color.Gray)

                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customQuestionInput,
                        onValueChange = { customQuestionInput = it },
                        placeholder = { Text("What is the main finding? ...") },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            viewModel.askAiQuestion(customQuestionInput)
                            customQuestionInput = ""
                        },
                        modifier = Modifier.height(56.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send")
                    }
                }

                RenderAiResponseBlock(state = qaState)
            }
        }

        // CHIP CARDS GRID FOR AI TASKS
        item {
            Text("AI Insights & Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.requestAiSummary() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Summarize, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Summarize")
                }
                Button(
                    onClick = { viewModel.requestAiExplain() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.HelpCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Explain")
                }
            }
        }

        item {
            RenderAiResponseBlock(state = summaryState, title = "Gemini Executive Summary")
            RenderAiResponseBlock(state = explainState, title = "Educational Explanation")
        }

        // RESUME / INVOICE ANALYSIS & EDUCATION BUILDER
        item {
            Text("Domain Specializations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.requestAiAnalysis("Resume") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Audit Resume")
                }
                Button(
                    onClick = { viewModel.requestAiAnalysis("Invoice") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Audit Invoice")
                }
            }
        }

        item {
            RenderAiResponseBlock(state = analysisState, title = "Domain Specialist Assessment")
        }

        item {
            Text("Study & Prep Builders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.requestAiFlashcards() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Build Cards")
                }
                Button(
                    onClick = { viewModel.requestAiMCQs() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Build Quiz")
                }
            }
        }

        item {
            RenderAiResponseBlock(state = flashcardsState, title = "Study Flashcards")
            RenderAiResponseBlock(state = mcqState, title = "MCQ Practice Quiz")
        }
    }
}

@Composable
fun RenderAiResponseBlock(state: AiState<String>, title: String? = null) {
    AnimatedVisibility(
        visible = state !is AiState.Idle,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                title?.let {
                    Text(
                        text = it,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                when (state) {
                    is AiState.Idle -> {}
                    is AiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text("Gemini is reading pages...", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                    is AiState.Success -> {
                        Text(
                            text = state.data,
                            fontSize = 13.sp,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    is AiState.Error -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = state.message,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- FILES SCREEN ---

@Composable
fun FilesScreen(viewModel: DocumentViewModel, onViewDoc: (Document) -> Unit) {
    val docs by viewModel.documents.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val isGridView by viewModel.isGridView.collectAsStateWithLifecycle()

    val simpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    val folders = listOf("All Files", "Work", "Finance", "Scans", "Personal", "Archive")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Document Vault",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        // FOLDER SELECTION ROW (HORIZONTAL SCROLL)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            folders.forEach { fName ->
                val selected = selectedFolder == fName
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectedFolder.value = fName },
                    label = { Text(fName) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // SORT AND VIEW TOGGLE HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sort: ", fontSize = 12.sp, color = Color.Gray)
                Spacer(modifier = Modifier.width(4.dp))
                val sorts = DocumentViewModel.SortOption.values()
                sorts.forEach { opt ->
                    val selected = sortOption == opt
                    Text(
                        text = opt.name,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .clickable { viewModel.sortOption.value = opt }
                    )
                }
            }

            IconButton(onClick = { viewModel.isGridView.value = !isGridView }) {
                Icon(
                    imageVector = if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                    contentDescription = "Toggle Grid/List"
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // GRID OR LIST DRAW
        if (docs.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("No files in this category.", color = Color.Gray)
            }
        } else {
            if (isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(docs) { doc ->
                        Card(
                            onClick = { onViewDoc(doc) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    doc.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    simpleDateFormat.format(Date(doc.timestamp)),
                                    fontSize = 10.sp,
                                    color = Color.Gray,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(docs) { doc ->
                        DocumentListItem(
                            doc = doc,
                            onView = { onViewDoc(doc) },
                            onFavorite = { viewModel.toggleFavorite(doc) },
                            onTrash = { viewModel.moveToTrash(doc) },
                            formattedDate = simpleDateFormat.format(Date(doc.timestamp))
                        )
                    }
                }
            }
        }
    }
}

// --- SETTINGS SCREEN ---

@Composable
fun SettingsScreen(viewModel: DocumentViewModel) {
    val pref by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var pinText by remember { mutableStateOf(pref.pinCode) }

    val accentColors = listOf(
        Color(0xFF0D9488), // Teal-600
        Color(0xFFEF4444), // Red-500 (Coral)
        Color(0xFF3B82F6), // Blue-500 (Royal Blue)
        Color(0xFFF59E0B), // Amber-500 (Gold)
        Color(0xFF10B981)  // Emerald-500
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Preferences & Security",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // SECTION 1: THEME SELECTOR
        item {
            Text("App Appearance", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                AppThemeSetting.values().forEach { tSet ->
                    val isSelected = pref.theme == tSet
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .clickable { viewModel.updateTheme(tSet) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tSet.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // SECTION 2: ACCENT COLOR CHIPS
        item {
            Text("Brand Accent Tint", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                accentColors.forEach { color ->
                    val isSelected = pref.accentColorArgb == color.toArgb()
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(color, CircleShape)
                            .clickable { viewModel.updateAccentColor(color.toArgb()) }
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                shape = CircleShape
                            )
                    )
                }
            }
        }

        // SECTION 3: APP SECURITY PIN LOCK
        item {
            Text("Vault App Lock", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            GlassmorphicCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Shield Lock", fontWeight = FontWeight.Bold)
                        Text("Prompts for secure PIN upon entering the app.", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = pref.isAppLockEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setAppLock(enabled, if (enabled) "1234" else "")
                            pinText = if (enabled) "1234" else ""
                        }
                    )
                }

                if (pref.isAppLockEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = {
                            if (it.length <= 6) {
                                pinText = it
                                viewModel.setAppLock(true, it)
                            }
                        },
                        label = { Text("App Pin Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // SECTION 4: STORAGE & CACHE CLEANER
        item {
            Text("Local System Storage", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    viewModel.emptyTrash()
                    Toast.makeText(context, "Trash Emptied. Secure Cache Wiped Clean!", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Wipe Temp Cache & Trash")
            }
        }
    }
}

// --- DEVELOPER CONTACT SCREEN ---

@Composable
fun ContactScreen() {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFDFBFF))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .background(Color(0xFFEFF6FF), CircleShape)
                    .border(2.dp, Color(0xFFBFDBFE), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "T",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E3A8A)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "TONMOY HAZARIKA",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
                letterSpacing = 1.sp
            )
            Text(
                text = "Android Developer",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(32.dp))
        }

        // WhatsApp Business
        item {
            ContactCard(
                icon = Icons.Outlined.ChatBubbleOutline,
                title = "WhatsApp Business",
                subtitle = "+91 9395431533",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = android.net.Uri.parse("https://wa.me/919395431533")
                    }
                    context.startActivity(intent)
                }
            )
        }

        // Telegram
        item {
            ContactCard(
                icon = Icons.Outlined.Send,
                title = "Telegram",
                subtitle = "@blvcknetwork",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = android.net.Uri.parse("https://t.me/blvcknetwork")
                    }
                    context.startActivity(intent)
                }
            )
        }

        // Instagram
        item {
            ContactCard(
                icon = Icons.Outlined.PhotoCamera,
                title = "Instagram",
                subtitle = "@tonmoyhazar",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = android.net.Uri.parse("https://instagram.com/tonmoyhazar")
                    }
                    context.startActivity(intent)
                }
            )
        }

        // Email
        item {
            ContactCard(
                icon = Icons.Outlined.Email,
                title = "Email",
                subtitle = "tonmoyhazar@gmail.com",
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = android.net.Uri.parse("mailto:tonmoyhazar@gmail.com")
                    }
                    context.startActivity(intent)
                }
            )
        }
    }
}

@Composable
fun ContactCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFFEFF6FF), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = Color(0xFF3B82F6))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F172A)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = Color(0xFF64748B)
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open",
                tint = Color(0xFF94A3B8)
            )
        }
    }
}

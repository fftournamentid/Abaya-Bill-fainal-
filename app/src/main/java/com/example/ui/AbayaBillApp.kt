package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddChart
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.NotificationTargetRoute
import com.example.data.local.PerformanceEntryType
import com.example.ui.components.AppPrimaryButton
import com.example.ui.components.ConfirmDialog
import com.example.ui.screens.AddEditCustomerDialog
import com.example.ui.screens.AddEditWorkerDialog
import com.example.ui.screens.AddPerformanceScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InvoiceFormScreen
import com.example.ui.screens.InvoicePreviewScreen
import com.example.ui.screens.MyPerformanceScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.WorkersScreen
import com.example.ui.theme.AbayaBillTheme
import com.example.ui.theme.AppAccent
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.LocalReducedMotion
import com.example.util.BackupPolicy

private enum class MainTab { HOME, CUSTOMERS, WORKERS, SETTINGS }

private sealed class AppOverlay {
    data object None : AppOverlay()
    data class InvoiceForm(val editingInvoiceId: Long? = null, val preselectedCustomerId: Long? = null) : AppOverlay()
    data class InvoicePreview(val invoiceId: Long) : AppOverlay()
    data class AddPerformance(
        val editingEntryId: Long? = null,
        val initialType: String = PerformanceEntryType.CUT,
        val returnToMyPerformance: Boolean = false,
    ) : AppOverlay()
    data object MyPerformance : AppOverlay()
    data object Notifications : AppOverlay()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbayaBillApp(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val showDailyPopup by viewModel.showDailyPopup.collectAsStateWithLifecycle()
    val driveBusy by viewModel.driveBusy.collectAsStateWithLifecycle()
    val backupDoneTick by viewModel.backupDoneTick.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val performanceEntries by viewModel.performanceEntries.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestoreSnapshot.collectAsStateWithLifecycle()
    val customerDraft by viewModel.customerDraft.collectAsStateWithLifecycle()
    val invoiceDraft by viewModel.invoiceDraft.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var activeOverlay by remember { mutableStateOf<AppOverlay>(AppOverlay.None) }
    var isHomeDrawerOpen by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showAddWorkerDialog by remember { mutableStateOf(false) }

    val popupSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            if (uri != null) {
                val fileName = BackupPolicy.fileNameForDate(BackupPolicy.localDateIso(System.currentTimeMillis()))
                viewModel.exportBackupToUri(uri, fileName) { ok ->
                    if (ok) viewModel.dismissDailyPopup()
                }
            }
        },
    )

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    AbayaBillTheme(
        themeMode = settings.themeMode,
        accent = settings.accent,
    ) {
        val c = LocalAppColors.current
        val reducedMotion = LocalReducedMotion.current
        val showBottomBar = activeOverlay is AppOverlay.None

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
            containerColor = c.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    FiveTabBottomBar(
                        currentTab = currentTab,
                        onSelectTab = { tab ->
                            currentTab = tab
                            if (tab != MainTab.CUSTOMERS) selectedCustomerId = null
                        },
                        onCenterCreate = { showCreateSheet = true },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.background)
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                AnimatedContent(
                    targetState = activeOverlay,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else if (targetState !is AppOverlay.None) {
                            (slideInVertically(tween(220)) { it / 8 } + fadeIn(tween(180))) togetherWith fadeOut(tween(120))
                        } else {
                            fadeIn(tween(180)) togetherWith (slideOutVertically(tween(200)) { it / 8 } + fadeOut(tween(160)))
                        }
                    },
                    label = "overlay_transition",
                ) { overlay ->
                    when (overlay) {
                        is AppOverlay.None -> {
                            when (currentTab) {
                                MainTab.HOME -> HomeScreen(
                                    viewModel = viewModel,
                                    onOpenMenu = { isHomeDrawerOpen = true },
                                    onOpenNotifications = { activeOverlay = AppOverlay.Notifications },
                                    onOpenInvoice = { id -> activeOverlay = AppOverlay.InvoicePreview(id) },
                                    onCreateInvoice = { activeOverlay = AppOverlay.InvoiceForm() },
                                )
                                MainTab.CUSTOMERS -> CustomersScreen(
                                    viewModel = viewModel,
                                    selectedCustomerId = selectedCustomerId,
                                    onSelectCustomer = { selectedCustomerId = it },
                                    onCreateInvoiceForCustomer = { cid ->
                                        activeOverlay = AppOverlay.InvoiceForm(preselectedCustomerId = cid)
                                    },
                                    onOpenInvoice = { id -> activeOverlay = AppOverlay.InvoicePreview(id) },
                                )
                                MainTab.WORKERS -> WorkersScreen(
                                    viewModel = viewModel,
                                    onAddWorker = { showAddWorkerDialog = true },
                                )
                                MainTab.SETTINGS -> ProfileSettingsScreen(
                                    viewModel = viewModel,
                                )
                            }
                        }

                        is AppOverlay.InvoiceForm -> {
                            val editing = overlay.editingInvoiceId?.let { id -> invoices.find { it.id == id } }
                            InvoiceFormScreen(
                                viewModel = viewModel,
                                editingInvoice = editing,
                                preselectedCustomerId = overlay.preselectedCustomerId,
                                onBack = { activeOverlay = AppOverlay.None },
                                onSaved = { savedId -> activeOverlay = AppOverlay.InvoicePreview(savedId) },
                            )
                        }

                        is AppOverlay.InvoicePreview -> {
                            InvoicePreviewScreen(
                                invoiceId = overlay.invoiceId,
                                viewModel = viewModel,
                                onClose = { activeOverlay = AppOverlay.None },
                                onEdit = { id -> activeOverlay = AppOverlay.InvoiceForm(editingInvoiceId = id) },
                            )
                        }

                        is AppOverlay.AddPerformance -> {
                            val editing = overlay.editingEntryId?.let { id -> performanceEntries.find { it.id == id } }
                            AddPerformanceScreen(
                                viewModel = viewModel,
                                editingEntry = editing,
                                initialType = overlay.initialType,
                                onBack = {
                                    activeOverlay = if (overlay.returnToMyPerformance) {
                                        AppOverlay.MyPerformance
                                    } else {
                                        AppOverlay.None
                                    }
                                },
                            )
                        }

                        is AppOverlay.MyPerformance -> {
                            MyPerformanceScreen(
                                viewModel = viewModel,
                                onBack = { activeOverlay = AppOverlay.None },
                                onAddNew = {
                                    activeOverlay = AppOverlay.AddPerformance(returnToMyPerformance = true)
                                },
                                onEditEntry = { entry ->
                                    activeOverlay = AppOverlay.AddPerformance(
                                        editingEntryId = entry.id,
                                        initialType = entry.type,
                                        returnToMyPerformance = true,
                                    )
                                },
                            )
                        }

                        is AppOverlay.Notifications -> {
                            NotificationsScreen(
                                viewModel = viewModel,
                                onBack = { activeOverlay = AppOverlay.None },
                                onOpenTarget = { route ->
                                    when {
                                        route == NotificationTargetRoute.SETTINGS_BACKUP -> {
                                            activeOverlay = AppOverlay.None
                                            currentTab = MainTab.SETTINGS
                                        }
                                        route == NotificationTargetRoute.MY_PERFORMANCE -> {
                                            activeOverlay = AppOverlay.MyPerformance
                                        }
                                        NotificationTargetRoute.parseCustomerId(route) != null -> {
                                            val cid = NotificationTargetRoute.parseCustomerId(route)
                                            activeOverlay = AppOverlay.None
                                            currentTab = MainTab.CUSTOMERS
                                            selectedCustomerId = cid
                                        }
                                        else -> {
                                            activeOverlay = AppOverlay.None
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Modal Left Navigation Drawer opened from Home hamburger icon
        HomeNavigationDrawerOverlay(
            visible = isHomeDrawerOpen && activeOverlay is AppOverlay.None && currentTab == MainTab.HOME,
            onDismiss = { isHomeDrawerOpen = false },
            onOpenAddPerformance = {
                isHomeDrawerOpen = false
                activeOverlay = AppOverlay.AddPerformance()
            },
            onOpenMyPerformance = {
                isHomeDrawerOpen = false
                activeOverlay = AppOverlay.MyPerformance
            },
        )
        }

        // Center (+) Create Bottom Sheet: Create Customer | Create Invoice | Add Worker
        if (showCreateSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showCreateSheet = false },
                sheetState = sheetState,
                containerColor = c.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Create New",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    CreateSheetActionCard(
                        icon = Icons.Rounded.PersonAdd,
                        title = "Create Customer",
                        subtitle = "Add a buyer to your billing & credit ledger",
                        showDraftBadge = customerDraft != null,
                        testTag = "sheet_create_customer",
                        onClick = {
                            showCreateSheet = false
                            showAddCustomerDialog = true
                        },
                    )
                    CreateSheetActionCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "Create Invoice",
                        subtitle = "Make a new A4 wholesale bill & PDF",
                        showDraftBadge = invoiceDraft != null,
                        testTag = "sheet_create_invoice",
                        onClick = {
                            showCreateSheet = false
                            activeOverlay = AppOverlay.InvoiceForm()
                        },
                    )
                    CreateSheetActionCard(
                        icon = Icons.Rounded.Badge,
                        title = "Add Worker",
                        subtitle = "Add a tailor, cutter, or finisher to piece-work ledger",
                        testTag = "sheet_add_worker",
                        onClick = {
                            showCreateSheet = false
                            showAddWorkerDialog = true
                        },
                    )
                    TextButton(
                        onClick = { showCreateSheet = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Cancel", color = c.mutedText, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // Global Add Customer Dialog (launched from center + sheet)
        if (showAddCustomerDialog) {
            AddEditCustomerDialog(
                initial = null,
                customCategories = settings.customCategories,
                draft = customerDraft,
                onDraftChange = { viewModel.saveCustomerDraft(it) },
                onDiscardDraft = { viewModel.clearCustomerDraft(showToast = true) },
                onAddCustomCategory = viewModel::addCustomCategory,
                onSave = { name, mobile, cat, opening, addr, notes ->
                    viewModel.saveCustomer(
                        name = name,
                        mobile = mobile,
                        category = cat,
                        openingBalance = opening,
                        address = addr,
                        notes = notes,
                        onSaved = { newId ->
                            currentTab = MainTab.CUSTOMERS
                            selectedCustomerId = newId
                        },
                    )
                    showAddCustomerDialog = false
                },
                onDismiss = { showAddCustomerDialog = false },
            )
        }

        // Global Add Worker Dialog (launched from center + sheet or Workers FAB)
        if (showAddWorkerDialog) {
            AddEditWorkerDialog(
                initial = null,
                availableRoles = settings.customWorkerRoles,
                onAddCustomRole = viewModel::addCustomWorkerRole,
                onSave = { name, phone, role, opening, notes ->
                    viewModel.saveWorker(
                        name = name,
                        phone = phone,
                        role = role,
                        openingBalance = opening,
                        notes = notes,
                        onSaved = {
                            currentTab = MainTab.WORKERS
                        },
                    )
                    showAddWorkerDialog = false
                },
                onDismiss = { showAddWorkerDialog = false },
            )
        }

        // Confirmed Atomic Restore Dialog
        pendingRestore?.let { snap ->
            val perfLine = if (snap.performanceEntries.isNotEmpty()) {
                "\n• ${snap.performanceEntries.size} performance entries"
            } else {
                ""
            }
            ConfirmDialog(
                title = "Restore Backup?",
                message = "This will replace your current data with:\n" +
                    "• ${snap.customers.size} customers & ${snap.customerLedgerEntries.size} ledger entries\n" +
                    "• ${snap.invoices.size} invoices\n" +
                    "• ${snap.workers.size} workers, ${snap.workerWorkEntries.size} work entries & ${snap.workerPayments.size} payments" +
                    perfLine +
                    "\n• Business details, theme, and invoice defaults",
                confirmText = "Restore Now",
                isDanger = false,
                onConfirm = { viewModel.confirmPendingRestore() },
                onDismiss = { viewModel.cancelPendingRestore() },
            )
        }

        // Layer 2: Daily Backup Popup Safety Net
        if (showDailyPopup) {
            val status = remember(settings.lastBackupMillis, settings.drive.needsAttention) {
                BackupPolicy.evaluateBackupStatus(
                    lastBackupMillis = settings.lastBackupMillis,
                    needsAttention = settings.drive.needsAttention,
                )
            }
            DailyBackupPopupDialog(
                lastBackupText = status.popupLastBackupText,
                isBusy = driveBusy,
                isSuccessTick = backupDoneTick,
                onBackupNow = {
                    if (settings.drive.folderUri.isNotBlank()) {
                        viewModel.backupNowToConnectedFolder { ok ->
                            if (ok) viewModel.dismissDailyPopup()
                        }
                    } else {
                        val fileName = BackupPolicy.fileNameForDate(
                            BackupPolicy.localDateIso(System.currentTimeMillis())
                        )
                        popupSaveLauncher.launch(fileName)
                    }
                },
                onLater = { viewModel.dismissDailyPopup() },
            )
        }
    }
}

@Composable
private fun DailyBackupPopupDialog(
    lastBackupText: String,
    isBusy: Boolean,
    isSuccessTick: Boolean,
    onBackupNow: () -> Unit,
    onLater: () -> Unit,
) {
    val c = LocalAppColors.current
    Dialog(onDismissRequest = { if (!isBusy) onLater() }) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_backup_popup_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = c.surface,
            border = BorderStroke(1.dp, c.outline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (isSuccessTick) Icons.Rounded.CheckCircle else Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = if (isSuccessTick) c.success else c.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Back up today's data",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                    )
                }

                Text(
                    text = "Last backup: $lastBackupText. Back up now so your bills are safe.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.mutedText,
                )

                if (isBusy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = c.primary,
                        )
                        Text(
                            text = "Backing up…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = c.onSurface,
                        )
                    }
                } else if (isSuccessTick) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Backed up",
                            tint = c.success,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Backup saved safely!",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.success,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onLater,
                        enabled = !isBusy,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("daily_backup_popup_later"),
                    ) {
                        Text("Later", color = c.mutedText)
                    }
                    Spacer(Modifier.width(8.dp))
                    AppPrimaryButton(
                        text = "Back up now",
                        enabled = !isBusy && !isSuccessTick,
                        onClick = onBackupNow,
                        modifier = Modifier.testTag("daily_backup_popup_now"),
                    )
                }
            }
        }
    }
}

/**
 * Exact 5-tab flat bottom navigation bar with the (+) Create button centered:
 * Home | Customers | (+ Create) | Workers | Settings
 */
@Composable
private fun FiveTabBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onCenterCreate: () -> Unit,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = c.surface,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = c.outline, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavItem(
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    selected = currentTab == MainTab.HOME,
                    testTag = "nav_home",
                    onClick = { onSelectTab(MainTab.HOME) },
                    modifier = Modifier.weight(1f),
                )
                BottomNavItem(
                    label = "Customers",
                    icon = Icons.Rounded.People,
                    selected = currentTab == MainTab.CUSTOMERS,
                    testTag = "nav_customers",
                    onClick = { onSelectTab(MainTab.CUSTOMERS) },
                    modifier = Modifier.weight(1f),
                )

                // Exact center (+) Create button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onCenterCreate,
                        shape = CircleShape,
                        color = c.primary,
                        contentColor = c.onPrimary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("nav_center_create"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create",
                                tint = c.onPrimary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                BottomNavItem(
                    label = "Workers",
                    icon = Icons.Rounded.Badge,
                    selected = currentTab == MainTab.WORKERS,
                    testTag = "nav_workers",
                    onClick = { onSelectTab(MainTab.WORKERS) },
                    modifier = Modifier.weight(1f),
                )
                BottomNavItem(
                    label = "Settings",
                    icon = Icons.Rounded.Settings,
                    selected = currentTab == MainTab.SETTINGS,
                    testTag = "nav_settings",
                    onClick = { onSelectTab(MainTab.SETTINGS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val tint = if (selected) c.primary else c.mutedText
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(64.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CreateSheetActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    showDraftBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = c.background,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.onBackground,
                    )
                    if (showDraftBadge) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = c.primary.copy(alpha = if (c.isDark) 0.24f else 0.14f),
                        ) {
                            Text(
                                text = stringResource(R.string.draft_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                )
            }
        }
    }
}

private data class HomeDrawerItem(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Simple modal left navigation drawer (~80% screen width, max 320dp, dimmed scrim, 250ms slide).
 * Designed around a flat item list so additional menu items can be appended cleanly later.
 */
@Composable
private fun HomeNavigationDrawerOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenAddPerformance: () -> Unit,
    onOpenMyPerformance: () -> Unit,
) {
    BackHandler(enabled = visible) { onDismiss() }

    val c = LocalAppColors.current
    val reducedMotion = LocalReducedMotion.current
    val animDuration = if (reducedMotion) 0 else 250
    val orangeTint = if (c.isDark) AppAccent.ORANGE.darkPrimary else AppAccent.ORANGE.lightPrimary

    val items = remember(onOpenAddPerformance, onOpenMyPerformance) {
        listOf(
            HomeDrawerItem(
                label = "Add Performance",
                icon = Icons.Rounded.AddChart,
                testTag = "drawer_add_performance",
                onClick = onOpenAddPerformance,
            ),
            HomeDrawerItem(
                label = "My Performance",
                icon = Icons.Rounded.Insights,
                testTag = "drawer_my_performance",
                onClick = onOpenMyPerformance,
            ),
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val drawerWidth = (maxWidth * 0.80f).coerceAtMost(320.dp)

        // Dimmed Scrim
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(animDuration)),
            exit = fadeOut(tween(animDuration)),
        ) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onDismiss,
                    )
                    .testTag("home_drawer_scrim"),
            )
        }

        // Left Sliding Panel
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(tween(animDuration)) { -it },
            exit = slideOutHorizontally(tween(animDuration)) { -it },
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Surface(
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .testTag("home_navigation_drawer"),
                color = c.surface,
                shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(vertical = 16.dp),
                ) {
                    items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable(onClick = item.onClick)
                                .padding(horizontal = 20.dp)
                                .testTag(item.testTag),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = orangeTint,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

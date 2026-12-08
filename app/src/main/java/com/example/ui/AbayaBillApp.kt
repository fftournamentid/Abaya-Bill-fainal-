package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.PdfProgressBanner
import com.example.ui.screens.BillingCustomerDialog
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InvoiceFormScreen
import com.example.ui.screens.InvoicePreviewScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.hisab.MyHisabScreen
import com.example.ui.theme.AbayaBillTheme
import com.example.ui.theme.LocalAppColors
import kotlinx.coroutines.flow.collectLatest

private enum class MainTab { HOME, CUSTOMERS, MY_HISAB }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbayaBillApp(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val invoices by viewModel.billingInvoices.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestoreSnapshot.collectAsStateWithLifecycle()
    val pdfState by viewModel.pdfExportState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Navigation state saved safely across configuration changes
    var activeTabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
    val activeTab = remember(activeTabName) { MainTab.valueOf(activeTabName) }

    var selectedBillingCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    var showInvoiceForm by rememberSaveable { mutableStateOf(false) }
    var editingInvoiceId by rememberSaveable { mutableStateOf<Long?>(null) }
    var preselectedCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }

    var previewInvoiceId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var showNewBillingCustomerDialog by rememberSaveable { mutableStateOf(false) }

    val editingInvoice = remember(invoices, editingInvoiceId) {
        editingInvoiceId?.let { id -> invoices.find { it.id == id } }
    }

    AbayaBillTheme(
        themeMode = settings.themeMode,
        preset = settings.themePreset,
    ) {
        val c = LocalAppColors.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.background)
        ) {
            Scaffold(
                containerColor = c.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    val hideBottomBar = showSettings || showInvoiceForm || previewInvoiceId != null
                    if (!hideBottomBar) {
                        AbayaBottomNavigationBar(
                            activeTab = activeTab,
                            onSelectTab = { tab ->
                                activeTabName = tab.name
                                if (tab != MainTab.CUSTOMERS) selectedBillingCustomerId = null
                            },
                            onTapCreate = { showCreateSheet = true },
                        )
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                ) {
                    when {
                        showSettings -> {
                            ProfileSettingsScreen(
                                viewModel = viewModel,
                                onBack = { showSettings = false },
                            )
                        }

                        showInvoiceForm -> {
                            InvoiceFormScreen(
                                viewModel = viewModel,
                                editingInvoice = editingInvoice,
                                preselectedCustomerId = preselectedCustomerId,
                                onBack = {
                                    showInvoiceForm = false
                                    editingInvoiceId = null
                                    preselectedCustomerId = null
                                },
                                onSaved = { savedId ->
                                    showInvoiceForm = false
                                    editingInvoiceId = null
                                    preselectedCustomerId = null
                                    previewInvoiceId = savedId
                                },
                            )
                        }

                        else -> {
                            when (activeTab) {
                                MainTab.HOME -> {
                                    HomeScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { showSettings = true },
                                        onOpenInvoice = { id -> previewInvoiceId = id },
                                        onCreateInvoice = {
                                            editingInvoiceId = null
                                            preselectedCustomerId = null
                                            showInvoiceForm = true
                                        },
                                    )
                                }

                                MainTab.CUSTOMERS -> {
                                    CustomersScreen(
                                        viewModel = viewModel,
                                        selectedCustomerId = selectedBillingCustomerId,
                                        onSelectCustomer = { selectedBillingCustomerId = it },
                                        onCreateInvoiceForCustomer = { custId ->
                                            editingInvoiceId = null
                                            preselectedCustomerId = custId
                                            showInvoiceForm = true
                                        },
                                        onOpenInvoice = { id -> previewInvoiceId = id },
                                        onCreateCustomer = { showNewBillingCustomerDialog = true },
                                    )
                                }

                                MainTab.MY_HISAB -> {
                                    MyHisabScreen(viewModel = viewModel)
                                }
                            }
                        }
                    }
                }
            }

            // Smooth slide-up / slide-down Invoice Preview Overlay
            AnimatedVisibility(
                visible = previewInvoiceId != null && !showInvoiceForm && !showSettings,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            ) {
                previewInvoiceId?.let { invId ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(c.background)
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                        color = c.background,
                    ) {
                        InvoicePreviewScreen(
                            invoiceId = invId,
                            viewModel = viewModel,
                            onClose = { previewInvoiceId = null },
                            onEdit = { idToEdit ->
                                previewInvoiceId = null
                                editingInvoiceId = idToEdit
                                preselectedCustomerId = null
                                showInvoiceForm = true
                            },
                        )
                    }
                }
            }

            // Global PDF export spinner when exporting My Hisab statements
            if (previewInvoiceId == null && pdfState != PdfExportUiState.IDLE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                ) {
                    PdfProgressBanner(pdfState)
                }
            }
        }

        // Big "+" Create Bottom Sheet: Create Customer / Create Invoice
        if (showCreateSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showCreateSheet = false },
                sheetState = sheetState,
                containerColor = c.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "What would you like to create?",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    CreateSheetActionRow(
                        icon = Icons.Rounded.PersonAdd,
                        title = "Create Customer",
                        subtitle = "Save wholesale customer contact & track due balance",
                        accentColor = c.primary,
                        testTag = "create_sheet_customer",
                        onClick = {
                            showCreateSheet = false
                            showNewBillingCustomerDialog = true
                        },
                    )
                    CreateSheetActionRow(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Create Invoice",
                        subtitle = "Generate A4 PDF wholesale bill in 6 designs",
                        accentColor = c.accent,
                        testTag = "create_sheet_invoice",
                        onClick = {
                            showCreateSheet = false
                            editingInvoiceId = null
                            preselectedCustomerId = null
                            showInvoiceForm = true
                        },
                    )
                    TextButton(
                        onClick = { showCreateSheet = false },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        // New Billing Customer Dialog
        if (showNewBillingCustomerDialog) {
            BillingCustomerDialog(
                initial = null,
                onDismiss = { showNewBillingCustomerDialog = false },
                onSave = { name, phone, addr ->
                    viewModel.saveBillingCustomer(
                        id = 0L,
                        name = name,
                        phone = phone,
                        address = addr,
                        onSaved = { newId ->
                            showNewBillingCustomerDialog = false
                            activeTabName = MainTab.CUSTOMERS.name
                            selectedBillingCustomerId = newId
                        },
                    )
                },
            )
        }

        // Confirmed Atomic Restore Dialog (never silently overwrites data!)
        pendingRestore?.let { snap ->
            ConfirmDialog(
                title = "Restore Backup?",
                message = "This will replace your current local data with:\n" +
                    "• ${snap.billingCustomers.size} billing customers\n" +
                    "• ${snap.billingInvoices.size} invoices & ${snap.billingPayments.size} payments\n" +
                    "• ${snap.hisabParties.size} My Hisab parties & ${snap.hisabEntries.size} entries\n\n" +
                    "Continue?",
                confirmText = "Restore Now",
                isDanger = true,
                onConfirm = { viewModel.confirmPendingRestore() },
                onDismiss = { viewModel.cancelPendingRestore() },
            )
        }
    }
}

@Composable
private fun AbayaBottomNavigationBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onTapCreate: () -> Unit,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            NavTabItem(
                icon = Icons.Rounded.Home,
                label = stringResource(R.string.nav_home),
                selected = activeTab == MainTab.HOME,
                testTag = "nav_home",
                onClick = { onSelectTab(MainTab.HOME) },
                modifier = Modifier.weight(1f),
            )
            NavTabItem(
                icon = Icons.Rounded.People,
                label = stringResource(R.string.nav_customers),
                selected = activeTab == MainTab.CUSTOMERS,
                testTag = "nav_customers",
                onClick = { onSelectTab(MainTab.CUSTOMERS) },
                modifier = Modifier.weight(1f),
            )

            // Prominent centered orange "+" Create button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    onClick = onTapCreate,
                    shape = CircleShape,
                    color = c.accent,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("nav_create_fab"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.nav_create),
                            tint = c.onAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }

            // My Hisab directly beside Create
            NavTabItem(
                icon = Icons.Rounded.AccountBalanceWallet,
                label = stringResource(R.string.nav_my_hisab),
                selected = activeTab == MainTab.MY_HISAB,
                testTag = "nav_my_hisab",
                onClick = { onSelectTab(MainTab.MY_HISAB) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NavTabItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val tint = if (selected) c.primary else c.mutedText
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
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
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun CreateSheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: androidx.compose.ui.graphics.Color,
    testTag: String,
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
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.mutedText)
            }
        }
    }
}

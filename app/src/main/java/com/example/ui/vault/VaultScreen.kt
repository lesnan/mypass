package com.example.ui.vault

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.PasswordCategory
import com.example.model.PasswordEntry
import com.example.model.PasswordStrength
import com.example.model.PasswordUtils
import com.example.pdf.PdfExporter
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CatBankingColor
import com.example.ui.theme.CatOtherColor
import com.example.ui.theme.CatShoppingColor
import com.example.ui.theme.CatSocialColor
import com.example.ui.theme.CatWorkColor
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.VaultNavy
import com.example.ui.theme.VaultObsidian
import com.example.viewmodel.VaultFilter
import com.example.viewmodel.VaultUiState
import com.example.viewmodel.VaultViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    userDisplayName: String?,
    userEmail: String?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.entriesState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var showEntrySheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<PasswordEntry?>(null) }
    var entryToDelete by remember { mutableStateOf<PasswordEntry?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showPdfSheet by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    // Pending PDF export configuration when waiting for SAF CreateDocument URI
    var pendingPdfEntries by remember { mutableStateOf<List<PasswordEntry>>(emptyList()) }
    var pendingMaskPasswords by remember { mutableStateOf(false) }

    val revealedIds = remember { mutableStateMapOf<String, Boolean>() }

    val accountLabel = remember(userDisplayName, userEmail) {
        listOfNotNull(
            userDisplayName?.takeIf { it.isNotBlank() },
            userEmail?.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { "Pengguna SandiKu" }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExportingPdf = true
                val result = PdfExporter.writePdfToUri(
                    context = context,
                    uri = uri,
                    entries = pendingPdfEntries,
                    accountLabel = accountLabel,
                    maskPasswords = pendingMaskPasswords
                )
                isExportingPdf = false
                result.onSuccess { count ->
                    showPdfSheet = false
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.msg_pdf_saved, count)
                    )
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.msg_pdf_failed, err.localizedMessage ?: "Error")
                    )
                }
            }
        }
    }

    val allEntries = (uiState as? VaultUiState.Success)?.entries.orEmpty()
    val filteredEntries = remember(allEntries, searchQuery, selectedFilter) {
        viewModel.filterEntries(allEntries, searchQuery, selectedFilter)
    }

    val msgCopiedUser = stringResource(R.string.msg_copied_username)
    val msgCopiedPass = stringResource(R.string.msg_copied_password)
    val msgPdfEmpty = stringResource(R.string.msg_pdf_empty)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.vault_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        val greetingName = userDisplayName?.takeIf { it.isNotBlank() }
                            ?: userEmail?.substringBefore("@")
                            ?: "Pengguna"
                        Text(
                            text = "${stringResource(R.string.vault_greeting_prefix)} $greetingName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = {
                            if (allEntries.isEmpty()) {
                                scope.launch { snackbarHostState.showSnackbar(msgPdfEmpty) }
                            } else {
                                showPdfSheet = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_export_pdf),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    IconButton(
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.action_sign_out)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingEntry = null
                    showEntrySheet = true
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_password)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_password_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                when (val state = uiState) {
                    is VaultUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is VaultUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Gagal Memuat Brankas",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    is VaultUiState.Success -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                VaultSummaryCard(
                                    totalCount = allEntries.size,
                                    favoriteCount = allEntries.count { it.favorite },
                                    strongCount = allEntries.count {
                                        val s = PasswordUtils.evaluateStrength(it.password)
                                        s == PasswordStrength.STRONG || s == PasswordStrength.VERY_STRONG
                                    },
                                    userEmail = userEmail
                                )
                            }

                            item {
                                SearchAndFilterBar(
                                    query = searchQuery,
                                    onQueryChange = viewModel::updateSearchQuery,
                                    selectedFilter = selectedFilter,
                                    onFilterSelected = viewModel::selectFilter
                                )
                            }

                            if (allEntries.isEmpty()) {
                                item {
                                    EmptyVaultCard(
                                        isSearchResult = false,
                                        onAddClick = {
                                            editingEntry = null
                                            showEntrySheet = true
                                        }
                                    )
                                }
                            } else if (filteredEntries.isEmpty()) {
                                item {
                                    EmptyVaultCard(
                                        isSearchResult = true,
                                        onAddClick = {
                                            viewModel.updateSearchQuery("")
                                            viewModel.selectFilter(VaultFilter.ALL)
                                        }
                                    )
                                }
                            } else {
                                items(filteredEntries, key = { it.id }) { entry ->
                                    val isRevealed = revealedIds[entry.id] == true
                                    PasswordItemCard(
                                        entry = entry,
                                        isPasswordRevealed = isRevealed,
                                        onToggleReveal = {
                                            revealedIds[entry.id] = !isRevealed
                                        },
                                        onCopyUsername = {
                                            clipboard.setText(AnnotatedString(entry.username))
                                            scope.launch { snackbarHostState.showSnackbar(msgCopiedUser) }
                                        },
                                        onCopyPassword = {
                                            clipboard.setText(AnnotatedString(entry.password))
                                            scope.launch { snackbarHostState.showSnackbar(msgCopiedPass) }
                                        },
                                        onToggleFavorite = {
                                            viewModel.toggleFavorite(entry) { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        },
                                        onEdit = {
                                            editingEntry = entry
                                            showEntrySheet = true
                                        },
                                        onDelete = { entryToDelete = entry }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEntrySheet) {
        PasswordEntrySheet(
            existingEntry = editingEntry,
            isSaving = isSaving,
            onDismiss = { showEntrySheet = false },
            onSave = { title, username, password, category, website, notes, favorite ->
                viewModel.saveEntry(
                    existingEntryId = editingEntry?.id,
                    title = title,
                    username = username,
                    password = password,
                    category = category,
                    website = website,
                    notes = notes,
                    favorite = favorite
                ) { result ->
                    result.onSuccess {
                        showEntrySheet = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (editingEntry == null) {
                                    "Kata sandi berhasil disimpan."
                                } else {
                                    "Data kata sandi diperbarui."
                                }
                            )
                        }
                    }.onFailure { err ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                err.localizedMessage ?: "Gagal menyimpan data."
                            )
                        }
                    }
                }
            }
        )
    }

    if (showPdfSheet) {
        val hasActiveFilter = searchQuery.isNotBlank() || selectedFilter != VaultFilter.ALL
        PdfExportSheet(
            totalCount = allEntries.size,
            filteredCount = filteredEntries.size,
            hasActiveFilter = hasActiveFilter,
            isExporting = isExportingPdf,
            onDismiss = { showPdfSheet = false },
            onSaveToDevice = { useFiltered, mask ->
                pendingPdfEntries = if (useFiltered) filteredEntries else allEntries
                pendingMaskPasswords = mask
                createPdfLauncher.launch(PdfExporter.defaultFileName())
            },
            onSharePdf = { useFiltered, mask ->
                val targetEntries = if (useFiltered) filteredEntries else allEntries
                scope.launch {
                    isExportingPdf = true
                    val uriResult = PdfExporter.createShareablePdfUri(
                        context = context,
                        entries = targetEntries,
                        accountLabel = accountLabel,
                        maskPasswords = mask
                    )
                    isExportingPdf = false
                    uriResult.onSuccess { uri ->
                        showPdfSheet = false
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Cadangan Kata Sandi SandiKu")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Bagikan / Simpan PDF")
                            )
                        } catch (_: ActivityNotFoundException) {
                            snackbarHostState.showSnackbar(
                                "Tidak ada aplikasi untuk membuka atau membagikan PDF."
                            )
                        }
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.msg_pdf_failed, err.localizedMessage ?: "Error")
                        )
                    }
                }
            }
        )
    }

    entryToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.dialog_delete_message, target.title)) },
            confirmButton = {
                Button(
                    onClick = {
                        entryToDelete = null
                        viewModel.deleteEntry(target) { result ->
                            scope.launch {
                                result.onSuccess {
                                    snackbarHostState.showSnackbar("\"${target.title}\" dihapus.")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(
                                        err.localizedMessage ?: "Gagal menghapus data."
                                    )
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.btn_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.dialog_signout_title)) },
            text = { Text(stringResource(R.string.dialog_signout_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOutWithCleanup(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    }
                ) {
                    Text(stringResource(R.string.action_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun VaultSummaryCard(
    totalCount: Int,
    favoriteCount: Int,
    strongCount: Int,
    userEmail: String?
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = EmeraldBright.copy(alpha = 0.25f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(VaultObsidian, VaultNavy, Color(0xFF0A2E2A))
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Status Brankas",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Tersinkron",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricTile(
                        label = stringResource(R.string.vault_total_label),
                        value = totalCount.toString(),
                        accent = EmeraldBright,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = stringResource(R.string.vault_favorite_label),
                        value = favoriteCount.toString(),
                        accent = AmberBright,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = stringResource(R.string.vault_strong_label),
                        value = strongCount.toString(),
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: VaultFilter,
    onFilterSelected: (VaultFilter) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                VaultFilter.ALL to stringResource(R.string.filter_all),
                VaultFilter.FAVORITES to stringResource(R.string.filter_favorites),
                VaultFilter.SOSIAL to PasswordCategory.SOSIAL.label,
                VaultFilter.PERBANKAN to PasswordCategory.PERBANKAN.label,
                VaultFilter.KERJA to PasswordCategory.KERJA.label,
                VaultFilter.BELANJA to PasswordCategory.BELANJA.label,
                VaultFilter.LAINNYA to PasswordCategory.LAINNYA.label
            )
            chips.forEach { (filter, label) ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
private fun PasswordItemCard(
    entry: PasswordEntry,
    isPasswordRevealed: Boolean,
    onToggleReveal: () -> Unit,
    onCopyUsername: () -> Unit,
    onCopyPassword: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val categoryColor = categoryAccentColor(entry.categoryEnum)
    val categoryIcon = categoryIcon(entry.categoryEnum)

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("password_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(categoryColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = null,
                        tint = categoryColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        color = categoryColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = entry.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = categoryColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (entry.favorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (entry.favorite) AmberGold else MaterialTheme.colorScheme.outline
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Username row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Username / Email",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = entry.username,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCopyUsername,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_username),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Password row
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kata Sandi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isPasswordRevealed) {
                                entry.password
                            } else {
                                PasswordUtils.maskPassword(entry.password)
                            },
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onToggleReveal,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (isPasswordRevealed) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = stringResource(
                                if (isPasswordRevealed) R.string.cd_hide_password else R.string.cd_show_password
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopyPassword,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_password),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (!entry.website.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = entry.website,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!entry.notes.isNullOrBlank()) {
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.cd_edit_entry),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ubah")
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_entry),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_delete))
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultCard(
    isSearchResult: Boolean,
    onAddClick: () -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isSearchResult) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_vault_1796575745783),
                    contentDescription = stringResource(R.string.empty_vault_title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(180.dp, 135.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = stringResource(
                    if (isSearchResult) R.string.empty_search_title else R.string.empty_vault_title
                ),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (isSearchResult) R.string.empty_search_subtitle else R.string.empty_vault_subtitle
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = if (isSearchResult) Icons.Filled.Close else Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (isSearchResult) "Reset Filter" else stringResource(R.string.action_add_password)
                )
            }
        }
    }
}

private fun categoryAccentColor(category: PasswordCategory): Color {
    return when (category) {
        PasswordCategory.SOSIAL -> CatSocialColor
        PasswordCategory.PERBANKAN -> CatBankingColor
        PasswordCategory.KERJA -> CatWorkColor
        PasswordCategory.BELANJA -> CatShoppingColor
        PasswordCategory.LAINNYA -> CatOtherColor
    }
}

private fun categoryIcon(category: PasswordCategory): ImageVector {
    return when (category) {
        PasswordCategory.SOSIAL -> Icons.Filled.Groups
        PasswordCategory.PERBANKAN -> Icons.Filled.AccountBalance
        PasswordCategory.KERJA -> Icons.Filled.Work
        PasswordCategory.BELANJA -> Icons.Filled.ShoppingBag
        PasswordCategory.LAINNYA -> Icons.Filled.Key
    }
}

package com.rogger.bp.ui.home.view

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import com.rogger.bp.ui.commun.SharedPreferencesManager
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.rogger.bp.R
import com.rogger.bp.data.model.PostCategory
import com.rogger.bp.domain.model.Product
import com.rogger.bp.ui.commun.AnalyticsManager
import com.rogger.bp.ui.home.presentation.HomeState
import com.rogger.bp.ui.home.presentation.HomeViewModel
import com.rogger.bp.ui.home.view.componentes.DrawerHeader
import com.rogger.bp.ui.home.view.componentes.DrawerItem
import com.rogger.bp.ui.home.view.componentes.EmptyState
import com.rogger.bp.ui.home.view.componentes.HomeTopAppBar
import com.rogger.bp.ui.home.view.componentes.ProductGroupHeader
import com.rogger.bp.ui.home.view.componentes.ProductItem
import com.rogger.bp.ui.home.view.componentes.SearchTopAppBar
import com.rogger.bp.ui.home.view.componentes.TrialWelcomeDialog
import com.rogger.bp.ui.home.view.componentes.UpdateBottomSheet
import com.rogger.bp.ui.naviation.Routes
import com.rogger.bp.ui.category.view.componentes.CategoryInstructionBottomSheet
import com.rogger.bp.util.CategorySelectionDialog
import com.rogger.bp.util.DeleteConfirmationDialog
import com.rogger.bp.util.ShareUtil
import com.rogger.bp.util.TimeFormatter
import com.rogger.bp.util.VoiceSearchDialog
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    navController: NavController,
    initialCategoryId: String? = null,
    initialCategoryName: String? = null,
    onProductClick: (Product) -> Unit,
    onImageClick: (String) -> Unit,
    onScannerNavigate: (String, String) -> Unit,
    onProfileClick: () -> Unit,
    onCategoryClick: () -> Unit,
    onPaymentClick: (Boolean) -> Unit,
    onScannerSearch: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showVoiceSearchDialog by remember { mutableStateOf(false) }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showVoiceSearchDialog = true
        }
    }
    // Observa o resultado do scanner para pesquisa vindo do savedStateHandle
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(navBackStackEntry) {
        navBackStackEntry?.savedStateHandle?.get<String>("search_barcode")?.let { barcode ->
            viewModel.toggleSearch(true)
            viewModel.onSearchQueryChange(barcode)
            navBackStackEntry?.savedStateHandle?.remove<String>("search_barcode")
        }
    }

    // Refresh ao carregar ou voltar para a tela (Resume)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.updateWorkMode(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        // Carrega as informações do usuário. O sync de produtos ocorrerá após carregar o perfil ou no init.
        viewModel.loadUserInfo(context)
        viewModel.syncAndFetchProducts(context)
    }

    LaunchedEffect(initialCategoryId, initialCategoryName) {
        if (initialCategoryId != null) {
            viewModel.fetchProducts(initialCategoryId, initialCategoryName)
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            if (!msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.8f), // Adiciona uma sombra mais intensa ao fundo
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(300.dp), // Define uma largura fixa menor para aumentar a margem à direita
                windowInsets = WindowInsets(0, 0, 0, 0) // Remove insets para o header encostar no topo
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    DrawerHeader(state = state)
                    Spacer(modifier = Modifier.height(8.dp))
                    DrawerItem(
                        label = stringResource(R.string.menu_home),
                        icon = Icons.Default.Home,
                        count = state.activeCount,
                        onClick = {
                            scope.launch { drawerState.close() }
                            if (state.categoryFilterName != null || state.isSearchActive) {
                                viewModel.toggleSearch(false)
                                viewModel.fetchProducts(null, null)
                            }
                        }
                    )
                    DrawerItem(
                        label = stringResource(R.string.category),
                        icon = Icons.Default.Category,
                        count = state.categoryCount,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onCategoryClick()
                        }
                    )
                    DrawerItem(
                        label = stringResource(R.string.menu_profile),
                        icon = Icons.Default.Person,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onProfileClick()
                        }
                    )
                    DrawerItem(
                        label = stringResource(R.string.menu_premium),
                        icon = Icons.Default.WorkspacePremium,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onPaymentClick(false)
                        }
                    )
                    DrawerItem(
                        label = stringResource(R.string.menu_groups),
                        icon = Icons.Default.Group,
                        onClick = {
                            scope.launch { drawerState.close() }
                            navController.navigate(Routes.GROUPS) { launchSingleTop = true }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    DrawerItem(
                        label = stringResource(R.string.menu_share_app),
                        icon = Icons.Default.Share,
                        onClick = {
                            scope.launch { drawerState.close() }
                            ShareUtil.shareApp(context)
                        }
                    )
                    DrawerItem(
                        label = stringResource(R.string.menu_support),
                        icon = Icons.Default.Email,
                        onClick = {
                            scope.launch { drawerState.close() }
                            abrirSuporteEmail(context)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    DrawerItem(
                        label = stringResource(R.string.menu_rate_app),
                        icon = Icons.Default.Star,
                        iconTint = Color(0xFFFFC107),
                        onClick = {
                            scope.launch { drawerState.close() }
                            ShareUtil.rateApp(context)
                        }
                    )
                }
            }
        }
    ) {
        HomeScreenContent(
            state = state,
            categories = categories,
            userRole = state.userRole,
            onProductClick = onProductClick,
            onImageClick = onImageClick,
            onScannerNavigate = onScannerNavigate,
            onCategoryClick = onCategoryClick,
            onMenuClick = { scope.launch { drawerState.open() } },
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onToggleSearch = { active ->
                if (active) AnalyticsManager.logProductSearch("text")
                viewModel.toggleSearch(active)
            },
            onScannerSearch = {
                AnalyticsManager.logProductSearch("barcode")
                onScannerSearch()
            },
            onVoiceSearchClick = {
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDeleteProducts = { products -> viewModel.deleteProducts(context, products) },
            onLogout = { viewModel.logout(context, onLogout) },
            onPaymentClick = onPaymentClick,
            onExportPdf = { viewModel.exportPdf(context) },
            onExportExcel = { viewModel.exportExcel(context) },
            onDismissTrialBanner = viewModel::dismissTrialBanner
        )



        if (showVoiceSearchDialog) {
            VoiceSearchDialog(
                onDismiss = { showVoiceSearchDialog = false },
                onResult = { result ->
                    AnalyticsManager.logVoiceSearch()
                    AnalyticsManager.logProductSearch("voice")
                    viewModel.onSearchQueryChange(result)
                }
            )
        }
        // Verifica e exibe o BottomSheet de Atualização do Google Play (In-App Update)
        UpdateBottomSheet()
    }
}
private fun abrirSuporteEmail(context: android.content.Context) {
    val subject = context.getString(R.string.support_email_subject)
    val uriText = "mailto:bipandosuporte@gmail.com" +
            "?subject=" + Uri.encode(subject)

    val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse(uriText)
    }
    try {
        context.startActivity(Intent.createChooser(emailIntent, context.getString(R.string.support_email_chooser)))
    } catch (_: Exception) {
        // Tratar caso não tenha app de email
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    state: HomeState,
    categories: List<PostCategory>,
    userRole: String = "Admin",
    onProductClick: (Product) -> Unit,
    onImageClick: (String) -> Unit,
    onScannerNavigate: (String, String) -> Unit,
    onCategoryClick: () -> Unit,
    onMenuClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onScannerSearch: () -> Unit,
    onVoiceSearchClick: () -> Unit,
    onDeleteProducts: (List<Product>) -> Unit,
    onLogout: () -> Unit,
    onPaymentClick: (Boolean) -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onDismissTrialBanner: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCategoryDialog by remember { mutableStateOf(false) }
    var deleteDialogProducts by remember { mutableStateOf<Pair<List<Product>, String>?>(null) }
    val removingProductUuids = remember { mutableStateListOf<String>() }
    var showWelcomeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.isTrialActive, state.userName) {
        val currentUid = SharedPreferencesManager.getUserInfo(context).getOrNull(0) ?: ""
        if (state.isTrialActive && !SharedPreferencesManager.hasSeenTrialWelcome(context, currentUid)) {
            showWelcomeDialog = true
        }
    }

    if (showWelcomeDialog) {
        val n = if (state.trialStartedAtMillis != null && state.trialEndsAtMillis != null) {
            ((state.trialEndsAtMillis - state.trialStartedAtMillis) / (1000L * 60 * 60 * 24)).toInt().coerceAtLeast(1)
        } else {
            state.trialDaysRemaining.coerceAtLeast(1)
        }
        val currentUid = SharedPreferencesManager.getUserInfo(context).getOrNull(0) ?: ""

        val dismissWelcome = {
            SharedPreferencesManager.setSeenTrialWelcome(context, currentUid, true)
            showWelcomeDialog = false
            if (currentUid.isNotEmpty()) {
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users").document(currentUid)
                    .update("seenTrialWelcome", true)
            }
        }
        val endsAt = state.trialEndsAtMillis
        val dateFormatPattern = stringResource(R.string.date_format)
        val formattedEndDate = remember(endsAt, dateFormatPattern) {
            if (endsAt != null && endsAt > 0) {
                java.text.SimpleDateFormat(dateFormatPattern, java.util.Locale.getDefault())
                    .format(java.util.Date(endsAt))
            } else {
                ""
            }
        }

        TrialWelcomeDialog(
            days = n,
            validUntil = formattedEndDate,   // data formatada de trialEndsAt
            onDismiss = { dismissWelcome() }
        )
    }

    // Estado derivado para evitar que o "EmptyState" apareça enquanto itens ainda estão sendo removidos visualmente
    val isListVisuallyEmpty by remember(state.products, removingProductUuids) {
        derivedStateOf {
            state.products.isEmpty() || state.products.all { removingProductUuids.contains(it.uuid) }
        }
    }

    if (showCategoryDialog) {
        if (categories.isEmpty()) {
            CategoryInstructionBottomSheet(
                onDismiss = { showCategoryDialog = false },
                onCreateCategoryClick = {
                    showCategoryDialog = false
                    onCategoryClick()
                }
            )
        } else {
            CategorySelectionDialog(
                categories = categories,
                onDismiss = { showCategoryDialog = false },
                onCategorySelected = { id, name -> onScannerNavigate(id, name) },
                onAddCategory = { onCategoryClick() }
            )
        }
    }

    deleteDialogProducts?.let { (products, statusText) ->
        val total = products.size
        val message = if (total == 1) {
            stringResource(id = R.string.delete_confirm_single, products.first().name)
        } else {
            stringResource(id = R.string.delete_confirm_multiple, total, statusText)
        }

        DeleteConfirmationDialog(
            message = message,
            onDismiss = { deleteDialogProducts = null },
            onConfirm = {
                val uuids = products.map { it.uuid }
                removingProductUuids.addAll(uuids)
                scope.launch {
                    // Tempo da animação (600ms) + um pequeno buffer para garantir suavidade
                    kotlinx.coroutines.delay(650)
                    onDeleteProducts(products)
                    // Aguardamos o processamento do DB e a emissão do novo Flow de produtos
                    // Isso evita que o item 'pisque' de volta caso a lista local ainda contenha o item
                    kotlinx.coroutines.delay(400)
                    removingProductUuids.removeAll(uuids)
                    deleteDialogProducts = null
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (state.isSearchActive) {
                SearchTopAppBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onBarcodeClick = onScannerSearch,
                    onVoiceSearchClick = onVoiceSearchClick,
                    onCloseClick = { onToggleSearch(false) }
                )
            } else {
                HomeTopAppBar(
                    title = state.categoryFilterName ?: "",
                    onSearchClick = { onToggleSearch(true) },
                    onMenuClick = onMenuClick,
                    onLogout = onLogout,
                    onExportPdf = onExportPdf,
                    onExportExcel = onExportExcel
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (state.isLimitReached) {
                        onPaymentClick(true)
                    } else if (categories.isEmpty()) {
                        onCategoryClick()
                    } else {
                        showCategoryDialog = true
                    }
                },
                modifier = Modifier.navigationBarsPadding(),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_product))
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
        ) {
            // Overlay para garantir legibilidade (consistente com CategoryScreen)
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.2f)))

            // Se estiver carregando pela primeira vez, mostramos apenas o loader centralizado
            if (state.isLoading && state.products.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (isListVisuallyEmpty && state.isRoomReady && !state.isFirstLoad) {
                // Estado vazio real (após o Room já ter emitido a leitura e a lista realmente estar vazia)
                EmptyState(
                    isSearch = state.searchQuery.isNotEmpty(),
                    onAddClick = {
                        if (categories.isEmpty()) {
                            onCategoryClick()
                        } else {
                            showCategoryDialog = true
                        }
                    }
                )
            } else if (!isListVisuallyEmpty) {
                val groupedProducts = remember(state.products) {
                    state.products
                        .map { it to TimeFormatter.getDaysRemaining(it.timestamp) }
                        .sortedBy { it.second }
                        .groupBy { it.second }
                }

                val navBarBottomPadding = WindowInsets.navigationBars
                    .asPaddingValues()
                    .calculateBottomPadding()
                val totalBottomPadding = 88.dp + navBarBottomPadding

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 0.9.dp, bottom = totalBottomPadding)
                ) {
                    if (state.isTrialActive && state.trialDaysRemaining <= 7 && !state.isPremium && !state.isTrialBannerDismissed) {
                        item {
                            TrialWarningBanner(
                                daysRemaining = state.trialDaysRemaining,
                                onPaymentClick = { onPaymentClick(false) },
                                onDismiss = onDismissTrialBanner
                            )
                        }
                    }

                    groupedProducts.forEach { (days, items) ->
                        val isGroupRemoving =
                            items.all { removingProductUuids.contains(it.first.uuid) }

                        item {
                            ProductGroupHeader(
                                daysRemaining = days,
                                isGroupRemoving = isGroupRemoving,
                                yellowWarningLimit = state.yellowWarningDays,
                                userRole = userRole,
                                onRemoveGroup = { statusText ->
                                    if (userRole.equals("Reader", ignoreCase = true)) {
                                        android.widget.Toast.makeText(context,
                                            "Apenas Administradores ou Editores podem remover itens.",
                                            android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        deleteDialogProducts = items.map { it.first } to statusText
                                    }
                                }
                            )
                        }

                        itemsIndexed(
                            items = items,
                            key = { _, item -> item.first.uuid },
                            contentType = { _, _ -> "product" }
                        ) { index, (product, _) ->
                            val isItemVisible = !removingProductUuids.contains(product.uuid)
                            val itemOnClick = remember(product.uuid) { { onProductClick(product) } }
                            val itemOnImageClick = remember(product.uuid) {
                                { if (product.imageUri.isNotEmpty()) onImageClick(product.imageUri) }
                            }

                            ProductItem(
                                product = product,
                                isItemVisible = isItemVisible,
                                showDivider = index < items.lastIndex,
                                onClick = itemOnClick,
                                onImageClick = itemOnImageClick
                            )
                        }
                    }
                }
            }

            // Sombra/Gradiente sutil na barra de navegação inferior
            val navBarBottomHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            if (navBarBottomHeight > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(navBarBottomHeight + 28.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f)
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun TrialWarningBanner(
    daysRemaining: Int,
    onPaymentClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val titleText = when (daysRemaining) {
                        0 -> stringResource(R.string.trial_ending_today_title)
                        1 -> stringResource(R.string.trial_ending_one_day_title)
                        else -> stringResource(R.string.trial_ending_days_title, daysRemaining)
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.trial_ending_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onPaymentClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(stringResource(R.string.trial_ending_button))
                }
            }
        }
    }
}


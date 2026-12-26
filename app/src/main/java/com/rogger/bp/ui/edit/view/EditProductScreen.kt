package com.rogger.bp.ui.edit.view

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import com.rogger.bp.util.RoundedTopAppBarContainer
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.rogger.bp.BuildConfig
import com.rogger.bp.R
import com.rogger.bp.R.drawable
import com.rogger.bp.ui.commun.SharedPreferencesManager
import com.rogger.bp.ui.componentes.BipandoButton
import com.rogger.bp.ui.componentes.BipandoTextField
import com.rogger.bp.ui.edit.presentation.EditProductViewModel
import com.rogger.bp.util.ImagePickerBottomSheet
import com.rogger.bp.util.ImagePikerUtil
import com.rogger.bp.util.TimeFormatter
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProductScreen(
    viewModel: EditProductViewModel,
    productUuid: String,
    onBackClick: () -> Unit,
    onDeleteSuccess: () -> Unit,
    onBarcodeClick: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showImagePicker by remember { mutableStateOf(false) }

    var cameraImageFile by remember { mutableStateOf<File?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.onImageChange(it.toString()) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraImageFile != null) {
            viewModel.onImageChange(Uri.fromFile(cameraImageFile).toString())
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val file = ImagePikerUtil.createImageFile(context)
            cameraImageFile = file
            val uri = ImagePikerUtil.getUriForFile(context, file)
            cameraLauncher.launch(uri)
        }
    }

    LaunchedEffect(productUuid) {
        viewModel.updateUserRole(context)
        viewModel.loadProduct(productUuid)
    }

    LaunchedEffect(state.isSaved, state.isDeleted) {
        if (state.isSaved || state.isDeleted) {
            if (state.isDeleted) onDeleteSuccess() else onBackClick()
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_product_title)) },
            text = { Text(stringResource(R.string.delete_product_confirm_msg, state.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteProduct()
                    },
                    enabled = !state.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.excluir))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }, enabled = !state.isLoading) { Text(stringResource(R.string.dialog_button_cancel)) }
            }
        )
    }

    if (showDatePicker) {
        val pickerType = SharedPreferencesManager.getDatePickerType(context)

        if (pickerType == 1) { // Spinner
            var isFallbackToCompose by remember { mutableStateOf(false) }

            if (!isFallbackToCompose) {
                LaunchedEffect(Unit) {
                    try {
                        val calendar = java.util.Calendar.getInstance().apply {
                            timeInMillis = state.expirationDate
                        }
                        val datePickerDialog = android.app.DatePickerDialog(
                            context,
                            android.R.style.Theme_Holo_Light_Dialog_MinWidth,
                            { _, year, month, dayOfMonth ->
                                val selectedCalendar = java.util.Calendar.getInstance()
                                selectedCalendar.set(year, month, dayOfMonth)
                                viewModel.onDateChange(selectedCalendar.timeInMillis)
                                showDatePicker = false
                            },
                            calendar.get(java.util.Calendar.YEAR),
                            calendar.get(java.util.Calendar.MONTH),
                            calendar.get(java.util.Calendar.DAY_OF_MONTH)
                        )
                        // Desativa a CalendarView legada para evitar o crash android.icu.util.Calendar.setTimeInMillis na Samsung
                        datePickerDialog.datePicker.calendarViewShown = false
                        datePickerDialog.datePicker.spinnersShown = true
                        datePickerDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
                        datePickerDialog.setOnDismissListener { showDatePicker = false }
                        datePickerDialog.show()
                    } catch (e: Exception) {
                        android.util.Log.e("EditProductScreen", "Erro ao exibir DatePickerDialog Spinner", e)
                        isFallbackToCompose = true
                    }
                }
            }

            if (isFallbackToCompose) {
                val datePickerState = rememberDatePickerState(
                    initialSelectedDateMillis = state.expirationDate
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            datePickerState.selectedDateMillis?.let { viewModel.onDateChange(it) }
                            showDatePicker = false
                        }) { Text(stringResource(R.string.scanner_confirm)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.dialog_button_cancel)) }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }
        } else { // Calendário (Padrao)
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = state.expirationDate
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { viewModel.onDateChange(it) }
                        showDatePicker = false
                    }) { Text(stringResource(R.string.scanner_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(stringResource(R.string.dialog_button_cancel)) }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            RoundedTopAppBarContainer {
                TopAppBar(
                    title = { Text(stringResource(R.string.edit_product_title), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back))
                        }
                    },
                    actions = {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete, 
                                contentDescription = stringResource(R.string.excluir), 
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
    ) { padding ->
        if (state.isLoading && state.product == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Imagem do Produto
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF0F0F0))
                        .clickable {
                            showImagePicker = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val imageRequest = remember(state.imageUri) {
                        ImageRequest.Builder(context)
                            .data(state.imageUri.ifEmpty { drawable.ic_shopping })
                            .size(600, 600)
                            .precision(Precision.INEXACT)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        error = painterResource(drawable.ic_shopping)
                    )
                }

                if (state.barcode.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clickable { onBarcodeClick(state.barcode) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = drawable.ic_barcode_scanner_24,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = state.barcode,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                BipandoTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = stringResource(R.string.edit_hint_name),
                    leadingIcon = Icons.Default.ShoppingBasket
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedCard(
                    onClick = { showCategoryPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Category, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = state.category?.name ?: stringResource(R.string.select_category_hint),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedCard(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CalendarToday,
                            contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(stringResource(R.string.expiration_date_label),
                                style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(
                                text = TimeFormatter.formatTimestamp(state.expirationDate),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                BipandoTextField(
                    value = state.note,
                    onValueChange = viewModel::onNoteChange,
                    label = stringResource(R.string.notes_hint),
                    leadingIcon = Icons.AutoMirrored.Filled.Notes
                )

                Spacer(modifier = Modifier.height(32.dp))

                BipandoButton(
                    text = stringResource(R.string.save_changes_button),
                    onClick = viewModel::saveProduct,
                    isLoading = state.isLoading
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Banner de publicidade com ID de teste oficial do AdMob
                AdBanner(
                    modifier = Modifier.fillMaxWidth(),
                    //adUnitId = "ca-app-pub-3940256099942544/6300978111"
                )
            }
        }
    }

    if (showCategoryPicker) {
        ModalBottomSheet(onDismissRequest = { showCategoryPicker = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(stringResource(R.string.select_category_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 16.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(state.categories) { category ->
                        ListItem(
                            headlineContent = { Text(category.name) },
                            modifier = Modifier.clickable {
                                viewModel.onCategoryChange(category)
                                showCategoryPicker = false
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showImagePicker) {
        ImagePickerBottomSheet(
            onDismiss = { showImagePicker = false },
            onCameraClick = {
                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
            },
            onGalleryClick = {
                imagePickerLauncher.launch("image/*")
            }
        )
    }
}

/**
 * Componente de Banner do AdMob para Jetpack Compose
 */
@Composable
fun AdBanner(
    modifier: Modifier = Modifier,
    adUnitId: String =  "ca-app-pub-9022156527276774/5455163691"
         // seu bloco real
) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                this.adUnitId = adUnitId
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

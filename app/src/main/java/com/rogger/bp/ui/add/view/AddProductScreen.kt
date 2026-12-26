package com.rogger.bp.ui.add.view

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.rogger.bp.util.RoundedTopAppBarContainer
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.rogger.bp.R
import com.rogger.bp.R.drawable
import com.rogger.bp.domain.model.Category
import com.rogger.bp.ui.add.presentation.AddProductViewModel
import com.rogger.bp.ui.commun.SharedPreferencesManager
import com.rogger.bp.ui.componentes.BipandoButton
import com.rogger.bp.ui.componentes.BipandoTextField
import com.rogger.bp.util.ImagePickerBottomSheet
import com.rogger.bp.util.ImagePikerUtil
import com.rogger.bp.util.TimeFormatter
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProductScreen(
    viewModel: AddProductViewModel,
    barcode: String? = null,
    initialCategoryId: String? = null,
    onBackClick: () -> Unit,
    onSaveSuccess: () -> Unit,
    onBarcodeClick: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showImagePicker by remember { mutableStateOf(false) }

    var cameraImageFile by remember { mutableStateOf<File?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.onImageChange(it) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraImageFile != null) {
            viewModel.onImageChange(Uri.fromFile(cameraImageFile))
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

    LaunchedEffect(barcode) {
        barcode?.let { viewModel.onBarcodeChange(it) }
    }

    LaunchedEffect(initialCategoryId, state.categories) {
        if (initialCategoryId != null && state.categories.isNotEmpty()) {
            state.categories.find { it.id == initialCategoryId }?.let {
                viewModel.onCategoryChange(it)
            }
        }
    }

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            onSaveSuccess()
        }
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
                            android.R.style.Theme_Holo_Light_Dialog_MinWidth, // Estilo Spinner (legado)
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
                        android.util.Log.e("AddProductScreen", "Erro ao exibir DatePickerDialog Spinner", e)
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
                    TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.dialog_button_cancel)) }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }

    Scaffold(
        topBar = {
            RoundedTopAppBarContainer {
                TopAppBar(
                    title = { Text(stringResource(R.string.add_product_title), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back))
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
                if (state.imageUri != null) {
                    val imageRequest = remember(state.imageUri) {
                        ImageRequest.Builder(context)
                            .data(state.imageUri)
                            .size(600, 600)
                            .precision(Precision.INEXACT)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                        Text(stringResource(R.string.add_photo), color = Color.Gray, fontSize = 12.sp)
                    }
                }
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

            // Seletor de Categoria
            OutlinedCard(
                onClick = { showCategoryPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = state.category?.name ?: stringResource(R.string.select_category_hint),
                        modifier = Modifier.weight(1f),
                        color = if (state.category == null) Color.Gray else Color.Unspecified
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Data de Vencimento
            OutlinedCard(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.expiration_date_label), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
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
                label = stringResource(R.string.notes_optional_hint),
                leadingIcon = Icons.Default.Notes
            )

            Spacer(modifier = Modifier.height(32.dp))

            BipandoButton(
                text = stringResource(R.string.save_product_button),
                onClick = viewModel::saveProduct,
                isLoading = state.isLoading
            )

            if (state.errorMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(state.errorMessage!!, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    // Modal para Categoria
    if (showCategoryPicker) {
        ModalBottomSheet(
            onDismissRequest = { showCategoryPicker = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(stringResource(R.string.select_category_title), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp))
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

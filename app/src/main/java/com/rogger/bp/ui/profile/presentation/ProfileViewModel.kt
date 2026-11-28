package com.rogger.bp.ui.profile.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.asFlow
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.rogger.bp.R
import com.rogger.bp.data.dao.ProductDao
import com.rogger.bp.notification.NotificationPrefs
import com.rogger.bp.notification.NotificationScheduler
import com.rogger.bp.ui.commun.SharedPreferencesManager
import com.rogger.bp.ui.profile.data.FetchProfileCallback
import com.rogger.bp.ui.profile.data.ProfileRepository
import com.rogger.bp.ui.theme.BipandoThemeType
import com.rogger.bp.ui.groups.data.GroupRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.util.Locale
import kotlinx.coroutines.launch

data class ProfileState(
    val userName: String = "",
    val userEmail: String = "",
    val userPhotoUrl: String = "",
    val userUid: String = "",
    val totalProductsCount: Int = 0,
    val deletedProductsCount: Int = 0,
    val isPremium: Boolean = false,
    val trialEndsAtMillis: Long? = null,
    val freeLimit: Int = 100,
    val isTrialActive: Boolean = false,
    val trialDaysRemaining: Int = 0,
    val hasUnlimitedAccess: Boolean = false,
    val themeType: BipandoThemeType = BipandoThemeType.CLASSIC,
    val isBeepEnabled: Boolean = false,
    val isNotificationEnabled: Boolean = false,
    val notificationDays: Int = 7,
    val notificationTime: String = "08:00",
    val soundType: Int = 2,
    val soundName: String = "Padrão",
    val soundUri: String = "",
    val datePickerType: Int = 0, // 0 = Calendário, 1 = Spinner
    val groupId: String = "",
    val isLoading: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val errorMessage: String? = null,
    val isLoggedOut: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val productDao: ProductDao,
    private val homeRepository: com.rogger.bp.ui.home.data.HomeRepository,
    private val categoryRepository: com.rogger.bp.ui.category.data.CategoryRepository,
    private val authRepository: com.rogger.bp.domain.repository.AuthRepository,
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileState())
    val uiState: StateFlow<ProfileState> = _uiState.asStateFlow()

    init {
        observeGroupChanges()
        observeProductCount()
    }

    private fun observeGroupChanges() {
        groupRepository.getLocalGroupsFlow().onEach { groups ->
            val currentGroupId = _uiState.value.groupId
            if (currentGroupId.isNotEmpty()) {
                val groupExists = groups.any { it.groupId == currentGroupId }
                if (!groupExists) {
                    _uiState.update { it.copy(groupId = "") }
                }
            }
        }.launchIn(viewModelScope)
    }

    private fun observeProductCount() {
        productDao.getGlobalTotalProductsCountLiveData().asFlow()
            .onEach { count ->
                _uiState.update { it.copy(totalProductsCount = count ?: 0) }
            }
            .launchIn(viewModelScope)

        uiState.map { it.groupId }
            .distinctUntilChanged()
            .flatMapLatest { groupId ->
                productDao.getDeletedProductsCountLiveData(true, groupId).asFlow()
            }
            .onEach { count ->
                _uiState.update { it.copy(deletedProductsCount = count ?: 0) }
            }
            .launchIn(viewModelScope)
    }

    fun loadProfile(context: Context) {
        val isPremium = SharedPreferencesManager.isPremium(context)
        val themeNumber = SharedPreferencesManager.getThemeNumber(context, "chave")
        val beepState = SharedPreferencesManager.getBeepState(context, "beep")
        val notifEnabled = NotificationPrefs.getAlert(context)
        val notifDays = NotificationPrefs.getDays(context)
        val hour = NotificationPrefs.getHour(context)
        val minute = NotificationPrefs.getMinute(context)
        val soundType = NotificationPrefs.getSoundType(context)
        val soundName = NotificationPrefs.getSoundName(context)
        val soundUri = NotificationPrefs.getSoundUri(context)
        val datePickerType = SharedPreferencesManager.getDatePickerType(context)

        val themeType = when (themeNumber) {
            2 -> BipandoThemeType.GREEN
            3 -> BipandoThemeType.RED
            4 -> BipandoThemeType.DARK
            else -> BipandoThemeType.CLASSIC
        }

        val userInfo = SharedPreferencesManager.getUserInfo(context)
        val userId = userInfo.getOrNull(0) ?: ""
        
        val trialEndsAt = SharedPreferencesManager.getTrialEndsAt(context)
        val freeLimit = SharedPreferencesManager.getFreeLimit(context)
        val isTrialActive = com.rogger.bp.domain.policy.AccessPolicy.isTrialActive(trialEndsAt)
        val daysRemaining = com.rogger.bp.domain.policy.AccessPolicy.getTrialDaysRemaining(trialEndsAt)
        val hasUnlimited = com.rogger.bp.domain.policy.AccessPolicy.hasUnlimitedAccess(isPremium, trialEndsAt)

        val workMode = SharedPreferencesManager.getWorkMode(context)
        val activeGroupId = SharedPreferencesManager.getActiveGroupId(context)
        val effectiveGroupId = if (workMode == 1) activeGroupId else ""

        _uiState.update {
            it.copy(
                userUid = userId,
                userName = userInfo.getOrNull(1) ?: "",
                userEmail = userInfo.getOrNull(3) ?: "",
                userPhotoUrl = userInfo.getOrNull(2) ?: "",
                isPremium = isPremium,
                trialEndsAtMillis = trialEndsAt,
                freeLimit = freeLimit,
                isTrialActive = isTrialActive,
                trialDaysRemaining = daysRemaining,
                hasUnlimitedAccess = hasUnlimited,
                themeType = themeType,
                isBeepEnabled = beepState,
                isNotificationEnabled = notifEnabled,
                notificationDays = notifDays,
                notificationTime = String.format(Locale.getDefault(), "%02d:%02d", hour, minute),
                soundType = soundType,
                soundName = soundName,
                soundUri = soundUri,
                datePickerType = datePickerType,
                groupId = effectiveGroupId
            )
        }

        _uiState.update { it.copy(isLoading = true) }
        
        profileRepository.getUserProfile(object : FetchProfileCallback {
            override fun onSuccess(name: String, email: String, photoUrl: String, isPremium: Boolean, trialEndsAtMillis: Long?) {
                val currentFreeLimit = SharedPreferencesManager.getFreeLimit(context)
                val currentIsTrialActive = com.rogger.bp.domain.policy.AccessPolicy.isTrialActive(trialEndsAtMillis)
                val currentDaysRemaining = com.rogger.bp.domain.policy.AccessPolicy.getTrialDaysRemaining(trialEndsAtMillis)
                val currentHasUnlimited = com.rogger.bp.domain.policy.AccessPolicy.hasUnlimitedAccess(isPremium, trialEndsAtMillis)

                _uiState.update { 
                    it.copy(
                        userName = name,
                        userEmail = email,
                        userPhotoUrl = photoUrl,
                        isPremium = isPremium,
                        trialEndsAtMillis = trialEndsAtMillis,
                        freeLimit = currentFreeLimit,
                        isTrialActive = currentIsTrialActive,
                        trialDaysRemaining = currentDaysRemaining,
                        hasUnlimitedAccess = currentHasUnlimited
                    )
                }
                SharedPreferencesManager.saveUserInfo(context, userId, name, photoUrl, email)
                SharedPreferencesManager.setPremiumState(context, isPremium)
                SharedPreferencesManager.setTrialEndsAt(context, trialEndsAtMillis)
            }
            override fun onFailure(message: String) {
                _uiState.update { it.copy(errorMessage = message) }
            }
            override fun onComplete() {
                _uiState.update { it.copy(isLoading = false) }
            }
        })
    }

    fun onThemeChange(context: Context, themeType: BipandoThemeType) {
        val themeNumber = when (themeType) {
            BipandoThemeType.CLASSIC -> 1
            BipandoThemeType.GREEN -> 2
            BipandoThemeType.RED -> 3
            BipandoThemeType.DARK -> 4
        }
        SharedPreferencesManager.updateThemeNumber(context, "chave", themeNumber)
        _uiState.update { it.copy(themeType = themeType) }
    }

    fun onBeepToggle(context: Context, enabled: Boolean) {
        SharedPreferencesManager.sharedBeepState(context, "beep", enabled)
        _uiState.update { it.copy(isBeepEnabled = enabled) }
    }

    fun onDatePickerTypeChange(context: Context, type: Int) {
        SharedPreferencesManager.setDatePickerType(context, type)
        _uiState.update { it.copy(datePickerType = type) }
    }

    fun onNotificationToggle(context: Context, enabled: Boolean) {
        NotificationPrefs.onAlert(context, enabled)
        if (enabled) {
            NotificationScheduler.start(context, true)
        } else {
            NotificationScheduler.stop(context)
        }
        _uiState.update { it.copy(isNotificationEnabled = enabled) }
    }

    fun onNotificationDaysChange(context: Context, days: Int) {
        NotificationPrefs.saveDays(context, days)
        if (uiState.value.isNotificationEnabled) {
            NotificationScheduler.start(context, true)
        }
        _uiState.update { it.copy(notificationDays = days) }
    }

    fun onNotificationTimeChange(context: Context, hour: Int, minute: Int) {
        NotificationPrefs.saveTime(context, hour, minute)
        if (uiState.value.isNotificationEnabled) {
            NotificationScheduler.start(context, true)
        }
        _uiState.update { 
            it.copy(notificationTime = String.format(Locale.getDefault(), "%02d:%02d", hour, minute))
        }
    }

    fun onSoundTypeChange(context: Context, type: Int, uri: String, name: String) {
        NotificationPrefs.saveSoundType(context, type)
        if (type == 3 || type == 2) {
            if (uri.isNotEmpty()) {
                NotificationPrefs.saveSoundUri(context, uri, name)
            }
        }
        
        val currentUri = NotificationPrefs.getSoundUri(context)
        val currentName = NotificationPrefs.getSoundName(context)

        _uiState.update { 
            it.copy(
                soundType = type, 
                soundName = when(type) {
                    0 -> "Mudo"
                    1 -> "Vibrar"
                    2 -> if (currentUri.isEmpty()) "Padrão" else currentName
                    else -> name.ifEmpty { currentName }
                },
                soundUri = currentUri
            ) 
        }
    }

    fun logout(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            com.rogger.bp.ui.groups.data.GroupRepository.setLoggingOut(true)
            
            try {
                val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(context.getString(R.string.default_web_client_id))
                    .requestEmail()
                    .build()
                GoogleSignIn.getClient(context, gso).signOut()
            } catch (_: Exception) {}

            homeRepository.stopListeningForProducts()
            homeRepository.clearLocalCache()
            categoryRepository.clearLocalCache()
            groupRepository.clearLocalCache()
            authRepository.logout()
            SharedPreferencesManager.setLoginState(context, "state", false)
            SharedPreferencesManager.clearUserInfo(context)
            _uiState.update { it.copy(isLoggedOut = true) }
        }
    }

    fun deleteAccount(context: Context) {
        _uiState.update { it.copy(isDeletingAccount = true) }
        profileRepository.deleteUserAccount(object : com.rogger.bp.ui.profile.data.DeleteAccountCallback {
            override fun onSuccess() {
                // Mantemos isDeletingAccount como true durante o logout para cobrir a limpeza de cache
                logout(context)
            }

            override fun onFailure(message: String) {
                _uiState.update { it.copy(errorMessage = message, isDeletingAccount = false) }
            }

            override fun onComplete() {
                // Só resetamos se não houver sucesso iniciado (isLoggedOut ainda é false)
                // Se o logout já começou, a navegação cuidará de fechar a tela.
            }
        })
    }
}

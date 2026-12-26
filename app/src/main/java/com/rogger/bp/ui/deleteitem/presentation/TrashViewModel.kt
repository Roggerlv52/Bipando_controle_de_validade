package com.rogger.bp.ui.deleteitem.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.rogger.bp.data.model.PostProduct
import com.rogger.bp.data.repository.toData
import com.rogger.bp.domain.model.Product
import com.rogger.bp.ui.commun.SharedPreferencesManager
import com.rogger.bp.ui.deleteitem.data.DeleteItemCallback
import com.rogger.bp.ui.deleteitem.data.DeleteItemRepository
import com.rogger.bp.domain.usecase.GetDeletedProductsUseCase
import com.rogger.bp.ui.groups.data.GroupRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class TrashState(
    val items: List<Product> = emptyList(),
    val isLoading: Boolean = false,
    val userRole: String = "Admin",
    val errorMessage: String? = null
)

class TrashViewModel(
    private val getDeletedProductsUseCase: GetDeletedProductsUseCase,
    private val deleteItemRepository: DeleteItemRepository,
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrashState())
    val uiState: StateFlow<TrashState> = _uiState.asStateFlow()

    init {
        loadTrash()
    }

    fun updateUserRole(context: Context) {
        val workMode = SharedPreferencesManager.getWorkMode(context)
        val activeGroupId = SharedPreferencesManager.getActiveGroupId(context)

        if (workMode == 0 || activeGroupId.isNullOrEmpty()) {
            _uiState.update { it.copy(userRole = "Admin") }
            return
        }

        val cachedRole = SharedPreferencesManager.getCachedRole(context, activeGroupId)
        if (cachedRole != null) {
            _uiState.update { it.copy(userRole = cachedRole) }
        } else {
            _uiState.update { it.copy(userRole = "Reader") }
        }

        viewModelScope.launch {
            val activeGroup = groupRepository.getGroupById(activeGroupId)
            val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            if (activeGroup != null && currentUser != null && activeGroup.adminId == currentUser.uid) {
                SharedPreferencesManager.setCachedRole(context, activeGroupId, "Admin")
                _uiState.update { it.copy(userRole = "Admin") }
                return@launch
            }

            val members = groupRepository.fetchMembers(activeGroupId).getOrNull() ?: emptyList()
            val role = members.find { it.userId == currentUser?.uid }?.role ?: "Reader"
            SharedPreferencesManager.setCachedRole(context, activeGroupId, role)
            _uiState.update { it.copy(userRole = role) }
        }
    }

    fun checkAndCleanOldItems(context: Context) {
        val role = _uiState.value.userRole
        if (!role.equals("Admin", ignoreCase = true) && !role.equals("Editor", ignoreCase = true)) {
            return
        }

        val isPremium = SharedPreferencesManager.isPremium(context)
        if (isPremium) return

        val thirtyDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        
        _uiState.value.items.forEach { product ->
            val deletedAt = product.deletedAt ?: 0L
            if (deletedAt > 0 && deletedAt < thirtyDaysAgo) {
                deletePermanently(product)
            }
        }
    }

    private fun loadTrash() {
        _uiState.update { it.copy(isLoading = true) }
        
        // 1. Sincroniza do Firebase
        deleteItemRepository.fetchItemDeleted(object : DeleteItemCallback {
            override fun onSuccess(items: List<PostProduct>?) {}
            override fun onFailure(message: String) {
                _uiState.update { it.copy(errorMessage = message) }
            }
            override fun onComplete() {
                _uiState.update { it.copy(isLoading = false) }
            }
        })

        // 2. Observa o cache local
        viewModelScope.launch {
            getDeletedProductsUseCase()
                .catch { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.message) }
                }
                .collect { list ->
                    _uiState.update { it.copy(items = list) }
                }
        }
    }

    fun restoreItem(product: Product) {
        deleteItemRepository.restore(product.toData(), object : DeleteItemCallback {
            override fun onSuccess(items: List<PostProduct>?) {}
            override fun onFailure(message: String) {
                _uiState.update { it.copy(errorMessage = message) }
            }
            override fun onComplete() {}
        })
    }

    fun deletePermanently(product: Product) {
        val role = _uiState.value.userRole
        if (!role.equals("Admin", ignoreCase = true) && !role.equals("Editor", ignoreCase = true)) {
            _uiState.update { it.copy(errorMessage = "Apenas Administradores ou Editores podem excluir permanentemente.") }
            return
        }

        _uiState.update { it.copy(errorMessage = null) }
        deleteItemRepository.deletePermanently(product.toData(), object : DeleteItemCallback {
            override fun onSuccess(items: List<PostProduct>?) {}
            override fun onFailure(message: String) {
                _uiState.update { it.copy(errorMessage = message) }
            }
            override fun onComplete() {}
        })
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}

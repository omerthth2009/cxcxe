package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Chat
import com.example.data.model.DirectoryUser
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.UiState
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SearchCategoryFilter(val labelAr: String) {
    ALL("الكل"),
    CHATS("الدردشات"),
    CHANNELS("القنوات"),
    MESSAGES("الرسائل"),
    MEDIA("الوسائط"),
    FILES("الملفات"),
    LINKS("الروابط"),
    CONTACTS("الأشخاص"),
}

enum class SearchTimeFilter(val labelAr: String, val cutoffDays: Long?) {
    ANY("كل الأوقات", null),
    TODAY("اليوم", 1L),
    WEEK("آخر أسبوع", 7L),
    MONTH("آخر شهر", 30L),
}

data class GlobalSearchResults(
    val matchingChats: List<Chat> = emptyList(),
    val matchingChannels: List<Chat> = emptyList(),
    val matchingContacts: List<DirectoryUser> = emptyList(),
    val matchingMessages: List<Pair<Chat, Message>> = emptyList(),
    val isSearchingMessages: Boolean = false,
)

class GlobalSearchViewModel(
    private val chatRepository: ChatRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow(SearchCategoryFilter.ALL)
    val category: StateFlow<SearchCategoryFilter> = _category.asStateFlow()

    private val _timeFilter = MutableStateFlow(SearchTimeFilter.ANY)
    val timeFilter: StateFlow<SearchTimeFilter> = _timeFilter.asStateFlow()

    private val _messageMatches = MutableStateFlow<List<Pair<Chat, Message>>>(emptyList())
    private val _isSearchingMessages = MutableStateFlow(false)
    private var searchJob: Job? = null

    val userChats: StateFlow<List<Chat>> = chatRepository.observeUserChats(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicChannels: StateFlow<List<Chat>> = chatRepository.observePublicChannels(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val contacts: StateFlow<List<DirectoryUser>> = chatRepository.observeDirectoryUsers()
        .map { list -> list.filter { it.uid != currentUserId } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val results: StateFlow<GlobalSearchResults> = combine(
        _query,
        _category,
        _timeFilter,
        userChats,
        publicChannels,
    ) { q, cat, time, chats, channels ->
        Triple(q.trim().lowercase(), cat, time) to (chats to channels)
    }.combine(combine(contacts, _messageMatches, _isSearchingMessages) { c, m, loading ->
        Triple(c, m, loading)
    }) { (filterTuple, chatPair), (allContacts, rawMsgMatches, loadingMsgs) ->
        val (cleanQ, category, timeFilter) = filterTuple
        val (chats, channels) = chatPair
        val nowMillis = System.currentTimeMillis()
        val cutoffMillis = timeFilter.cutoffDays?.let { nowMillis - it * 86_400_000L }

        val chatMatches = if (cleanQ.isEmpty()) {
            chats.take(6)
        } else {
            chats.filter {
                it.displayTitle(currentUserId).lowercase().contains(cleanQ) ||
                    it.lastMessageText.lowercase().contains(cleanQ)
            }
        }

        val channelMatches = if (cleanQ.isEmpty()) {
            channels.take(8)
        } else {
            channels.filter {
                it.title.lowercase().contains(cleanQ) ||
                    it.channelHandle?.lowercase()?.contains(cleanQ) == true ||
                    it.description?.lowercase()?.contains(cleanQ) == true
            }
        }

        val contactMatches = if (cleanQ.isEmpty()) {
            allContacts.take(8)
        } else {
            allContacts.filter {
                it.displayName.lowercase().contains(cleanQ) ||
                    it.username?.lowercase()?.contains(cleanQ) == true ||
                    it.about.lowercase().contains(cleanQ)
            }
        }

        val urlRegex = Regex("https?://\\S+")
        val filteredMessages = rawMsgMatches.filter { (_, msg) ->
            val msgMillis = msg.createdAt?.toDate()?.time ?: nowMillis
            val inTime = cutoffMillis == null || msgMillis >= cutoffMillis
            val matchesCat = when (category) {
                SearchCategoryFilter.MEDIA -> msg.resolvedType() == MessageType.IMAGE || msg.resolvedType() == MessageType.VIDEO
                SearchCategoryFilter.FILES -> msg.resolvedType() == MessageType.FILE
                SearchCategoryFilter.LINKS -> urlRegex.containsMatchIn(msg.text)
                else -> true
            }
            inTime && matchesCat
        }

        GlobalSearchResults(
            matchingChats = chatMatches,
            matchingChannels = channelMatches,
            matchingContacts = contactMatches,
            matchingMessages = filteredMessages,
            isSearchingMessages = loadingMsgs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GlobalSearchResults())

    fun updateQuery(newQuery: String) {
        _query.value = newQuery
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            _messageMatches.value = emptyList()
            _isSearchingMessages.value = false
            return
        }
        searchJob = viewModelScope.launch {
            _isSearchingMessages.value = true
            delay(280L)
            val hits = chatRepository.searchGlobalMessages(userChats.value, trimmed)
            _messageMatches.value = hits
            _isSearchingMessages.value = false
        }
    }

    fun selectCategory(category: SearchCategoryFilter) {
        _category.value = category
    }

    fun selectTimeFilter(timeFilter: SearchTimeFilter) {
        _timeFilter.value = timeFilter
    }
}

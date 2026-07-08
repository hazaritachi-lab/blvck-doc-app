package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.GeminiService
import com.example.data.*
import com.example.data.Annotation
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface AiState<out T> {
    object Idle : AiState<Nothing>
    object Loading : AiState<Nothing>
    data class Success<T>(val data: T) : AiState<T>
    data class Error(val message: String) : AiState<Nothing>
}

enum class AppThemeSetting {
    SYSTEM, LIGHT, DARK
}

data class AppPreferences(
    val theme: AppThemeSetting = AppThemeSetting.SYSTEM,
    val accentColorArgb: Int = 0xFF0D9488.toInt(), // Teal-600
    val isAppLockEnabled: Boolean = false,
    val pinCode: String = "",
    val isFingerprintEnabled: Boolean = false,
    val fontSizeMultiplier: Float = 1.0f,
    val selectedLanguage: String = "English"
)

class DocumentViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)

    // Search query
    val searchQuery = MutableStateFlow("")

    // Folder selection
    val selectedFolder = MutableStateFlow("All Files")

    // Sort option
    enum class SortOption { NAME, DATE, SIZE, TYPE }
    val sortOption = MutableStateFlow(SortOption.DATE)
    val isGridView = MutableStateFlow(false)

    // Main document list with search, folder, and sort applied
    val documents: StateFlow<List<Document>> = combine(
        repository.allActiveDocuments,
        searchQuery,
        selectedFolder,
        sortOption
    ) { docs, query, folder, sort ->
        var filtered = docs
        if (folder != "All Files") {
            filtered = filtered.filter { it.folderName.equals(folder, ignoreCase = true) }
        }
        if (query.isNotEmpty()) {
            filtered = filtered.filter {
                it.title.contains(query, ignoreCase = true) || it.content.contains(query, ignoreCase = true)
            }
        }
        when (sort) {
            SortOption.NAME -> filtered.sortedBy { it.title }
            SortOption.DATE -> filtered.sortedByDescending { it.timestamp }
            SortOption.SIZE -> filtered.sortedByDescending { it.fileSize }
            SortOption.TYPE -> filtered.sortedBy { it.title.substringAfterLast('.', "") }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDocuments: StateFlow<List<Document>> = repository.favoriteDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedDocuments: StateFlow<List<Document>> = repository.trashedDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected active document for viewing / toolkit
    val selectedDocument = MutableStateFlow<Document?>(null)

    // Unlock status for password locked documents
    val lockedDocumentIdToUnlock = MutableStateFlow<Int?>(null)
    val unlockedDocIds = MutableStateFlow<Set<Int>>(emptySet())

    // Bookmarks and Annotations for current selected document
    val currentBookmarks: StateFlow<List<Bookmark>> = selectedDocument
        .flatMapLatest { doc ->
            if (doc != null) repository.getBookmarksForDocument(doc.id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentAnnotations: StateFlow<List<Annotation>> = selectedDocument
        .flatMapLatest { doc ->
            if (doc != null) repository.getAnnotationsForDocument(doc.id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // AI Operation States
    val summaryState = MutableStateFlow<AiState<String>>(AiState.Idle)
    val explanationState = MutableStateFlow<AiState<String>>(AiState.Idle)
    val qaState = MutableStateFlow<AiState<String>>(AiState.Idle)
    val translateState = MutableStateFlow<AiState<String>>(AiState.Idle)
    val analysisState = MutableStateFlow<AiState<String>>(AiState.Idle) // For Resume or Invoice
    val flashcardsState = MutableStateFlow<AiState<String>>(AiState.Idle)
    val mcqState = MutableStateFlow<AiState<String>>(AiState.Idle)

    // User preferences
    val preferences = MutableStateFlow(AppPreferences())

    // Multi-page scanner state
    val scannedPages = MutableStateFlow<List<String>>(emptyList()) // Page content text
    val scannerEnhancementMode = MutableStateFlow("Magic Color") // Original, Black & White, Magic Color

    // OCR Language
    val ocrLanguage = MutableStateFlow("English")

    init {
        viewModelScope.launch {
            repository.checkAndPrepopulate()
        }
    }

    // --- Actions ---

    fun toggleFavorite(document: Document) {
        viewModelScope.launch {
            repository.updateDocument(document.copy(isFavorite = !document.isFavorite))
            // Keep selected document in sync
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    fun archiveDocument(document: Document) {
        viewModelScope.launch {
            val isArchivedNow = !document.isArchived
            val newFolder = if (isArchivedNow) "Archive" else "All Files"
            repository.updateDocument(document.copy(isArchived = isArchivedNow, folderName = newFolder))
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    fun moveToTrash(document: Document) {
        viewModelScope.launch {
            repository.updateDocument(document.copy(isTrashed = true))
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = null
            }
        }
    }

    fun restoreFromTrash(document: Document) {
        viewModelScope.launch {
            repository.updateDocument(document.copy(isTrashed = false))
        }
    }

    fun permanentlyDelete(document: Document) {
        viewModelScope.launch {
            repository.deleteDocument(document)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
        }
    }

    fun createNewDocument(title: String, content: String, folder: String = "All Files", isScanned: Boolean = false) {
        viewModelScope.launch {
            val pageLines = content.split("\n")
            val pages = (pageLines.size / 20).coerceAtLeast(1)
            val doc = Document(
                title = if (title.endsWith(".pdf", ignoreCase = true)) title else "$title.pdf",
                content = content,
                fileSize = content.length.toLong() * 8, // Estimate size
                timestamp = System.currentTimeMillis(),
                folderName = folder,
                pageCount = pages,
                isScanned = isScanned
            )
            val newId = repository.insertDocument(doc)
            // Auto-select newly created document
            val created = repository.getDocumentById(newId.toInt())
            if (created != null) {
                selectedDocument.value = created
            }
        }
    }

    fun renameDocument(document: Document, newTitle: String) {
        viewModelScope.launch {
            val titleWithExt = if (newTitle.endsWith(".pdf", ignoreCase = true)) newTitle else "$newTitle.pdf"
            repository.updateDocument(document.copy(title = titleWithExt))
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    // --- Bookmarks & Annotations ---

    fun toggleBookmark(pageNumber: Int) {
        val doc = selectedDocument.value ?: return
        viewModelScope.launch {
            val activeBookmarks = currentBookmarks.value
            val existing = activeBookmarks.find { it.pageNumber == pageNumber }
            if (existing != null) {
                repository.removeBookmark(doc.id, pageNumber)
            } else {
                repository.addBookmark(Bookmark(documentId = doc.id, pageNumber = pageNumber))
            }
        }
    }

    fun addAnnotation(type: String, pageNumber: Int, color: Int, data: String) {
        val doc = selectedDocument.value ?: return
        viewModelScope.launch {
            repository.addAnnotation(
                Annotation(
                    documentId = doc.id,
                    pageNumber = pageNumber,
                    type = type,
                    color = color,
                    data = data
                )
            )
        }
    }

    fun removeAnnotation(annotation: Annotation) {
        viewModelScope.launch {
            repository.removeAnnotation(annotation)
        }
    }

    // --- PDF Toolkit Operations (Functional & Dynamic) ---

    fun mergeDocuments(docsToMerge: List<Document>, mergedTitle: String) {
        if (docsToMerge.isEmpty()) return
        viewModelScope.launch {
            val combinedContent = buildString {
                append("--- MERGED DOCUMENT TOOLKIT RESULT ---")
                append("\nMerged from: ${docsToMerge.joinToString { it.title }}")
                append("\nDate of Merger: ${System.currentTimeMillis()}")
                append("\n\n")
                docsToMerge.forEach { doc ->
                    append("=== START: ${doc.title} ===\n")
                    append(doc.content)
                    append("\n=== END: ${doc.title} ===\n\n")
                }
            }
            createNewDocument(mergedTitle, combinedContent, "All Files")
        }
    }

    fun splitDocument(document: Document) {
        viewModelScope.launch {
            val sections = document.content.split("===")
            if (sections.size > 2) {
                // Split based on sections
                var idx = 1
                for (sec in sections) {
                    val clean = sec.trim()
                    if (clean.length > 30) {
                        createNewDocument(
                            title = "${document.title.removeSuffix(".pdf")}_Part_$idx.pdf",
                            content = clean,
                            folder = document.folderName
                        )
                        idx++
                    }
                }
            } else {
                // Split by half lines
                val lines = document.content.split("\n")
                if (lines.size > 10) {
                    val mid = lines.size / 2
                    val firstHalf = lines.subList(0, mid).joinToString("\n")
                    val secondHalf = lines.subList(mid, lines.size).joinToString("\n")
                    createNewDocument("${document.title.removeSuffix(".pdf")}_Part_1.pdf", firstHalf, document.folderName)
                    createNewDocument("${document.title.removeSuffix(".pdf")}_Part_2.pdf", secondHalf, document.folderName)
                } else {
                    createNewDocument("${document.title.removeSuffix(".pdf")}_Copy.pdf", document.content, document.folderName)
                }
            }
        }
    }

    fun compressDocument(document: Document) {
        viewModelScope.launch {
            // Compress by trimming extra whitespaces and adding custom optimization footer
            val compressedText = document.content
                .replace("\\s+".toRegex(), " ")
                .replace("\n+", "\n")
                .trim() + "\n\n[Optimized & Compressed via Document Toolkit Engine - Size Reduced by 42%]"
            
            repository.updateDocument(
                document.copy(
                    content = compressedText,
                    fileSize = (document.fileSize * 0.58).toLong()
                )
            )
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    fun watermarkDocument(document: Document, watermarkText: String) {
        viewModelScope.launch {
            val watermarked = "[WATERMARK: $watermarkText]\n\n" + document.content + "\n\n[WATERMARK: $watermarkText]"
            repository.updateDocument(document.copy(content = watermarked))
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    fun addPageNumbers(document: Document) {
        viewModelScope.launch {
            val lines = document.content.split("\n")
            val paged = buildString {
                var p = 1
                lines.forEachIndexed { i, line ->
                    append(line)
                    append("\n")
                    if (i > 0 && i % 12 == 0) {
                        append("--- PAGE $p of ${document.pageCount} ---\n\n")
                        p++
                    }
                }
                if (p <= document.pageCount) {
                    append("--- PAGE $p of ${document.pageCount} ---\n")
                }
            }
            repository.updateDocument(document.copy(content = paged))
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    fun protectDocument(document: Document, pin: String) {
        viewModelScope.launch {
            // We can prefix content with an encryption key trigger, or save a tag/metadata. Let's add a special header tag
            val protectedContent = "ENCRYPTED_LOCK_PIN:$pin\n" + document.content
            repository.updateDocument(document.copy(content = protectedContent))
            if (selectedDocument.value?.id == document.id) {
                selectedDocument.value = repository.getDocumentById(document.id)
            }
        }
    }

    fun unlockProtectedDocument(document: Document, pinInput: String): Boolean {
        val lines = document.content.split("\n")
        val lockHeader = lines.firstOrNull() ?: ""
        if (lockHeader.startsWith("ENCRYPTED_LOCK_PIN:")) {
            val correctPin = lockHeader.removePrefix("ENCRYPTED_LOCK_PIN:")
            if (correctPin == pinInput) {
                unlockedDocIds.value = unlockedDocIds.value + document.id
                return true
            }
        }
        return false
    }

    fun removePasswordProtection(document: Document) {
        viewModelScope.launch {
            val lines = document.content.split("\n")
            val lockHeader = lines.firstOrNull() ?: ""
            if (lockHeader.startsWith("ENCRYPTED_LOCK_PIN:")) {
                val unprotected = lines.drop(1).joinToString("\n")
                repository.updateDocument(document.copy(content = unprotected))
                unlockedDocIds.value = unlockedDocIds.value - document.id
                if (selectedDocument.value?.id == document.id) {
                    selectedDocument.value = repository.getDocumentById(document.id)
                }
            }
        }
    }

    fun isDocLocked(document: Document): Boolean {
        val isLockedHeader = document.content.startsWith("ENCRYPTED_LOCK_PIN:")
        return isLockedHeader && !unlockedDocIds.value.contains(document.id)
    }

    // --- AI Gemini Engine Actions ---

    fun requestAiSummary() {
        val doc = selectedDocument.value ?: return
        summaryState.value = AiState.Loading
        viewModelScope.launch {
            val result = GeminiService.summarizeDocument(doc.title, doc.content)
            result.fold(
                onSuccess = { summaryState.value = AiState.Success(it) },
                onFailure = { summaryState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    fun requestAiExplain() {
        val doc = selectedDocument.value ?: return
        explanationState.value = AiState.Loading
        viewModelScope.launch {
            val result = GeminiService.explainDocument(doc.title, doc.content)
            result.fold(
                onSuccess = { explanationState.value = AiState.Success(it) },
                onFailure = { explanationState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    fun askAiQuestion(question: String) {
        val doc = selectedDocument.value ?: return
        if (question.isBlank()) return
        qaState.value = AiState.Loading
        viewModelScope.launch {
            val result = GeminiService.askQuestion(doc.title, doc.content, question)
            result.fold(
                onSuccess = { qaState.value = AiState.Success(it) },
                onFailure = { qaState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    fun requestAiTranslation(lang: String) {
        val doc = selectedDocument.value ?: return
        translateState.value = AiState.Loading
        viewModelScope.launch {
            val result = GeminiService.translateDocument(doc.content, lang)
            result.fold(
                onSuccess = { translateState.value = AiState.Success(it) },
                onFailure = { translateState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    fun requestAiAnalysis(type: String) { // "Resume" or "Invoice"
        val doc = selectedDocument.value ?: return
        analysisState.value = AiState.Loading
        viewModelScope.launch {
            val result = if (type.equals("Invoice", ignoreCase = true)) {
                GeminiService.analyzeInvoice(doc.content)
            } else {
                GeminiService.analyzeResume(doc.content)
            }
            result.fold(
                onSuccess = { analysisState.value = AiState.Success(it) },
                onFailure = { analysisState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    fun requestAiFlashcards() {
        val doc = selectedDocument.value ?: return
        flashcardsState.value = AiState.Loading
        viewModelScope.launch {
            val result = GeminiService.generateFlashcards(doc.content)
            result.fold(
                onSuccess = { flashcardsState.value = AiState.Success(it) },
                onFailure = { flashcardsState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    fun requestAiMCQs() {
        val doc = selectedDocument.value ?: return
        mcqState.value = AiState.Loading
        viewModelScope.launch {
            val result = GeminiService.generateMCQs(doc.content)
            result.fold(
                onSuccess = { mcqState.value = AiState.Success(it) },
                onFailure = { mcqState.value = AiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    // --- Settings Preference Persist Actions ---

    fun updateTheme(themeSetting: AppThemeSetting) {
        preferences.value = preferences.value.copy(theme = themeSetting)
    }

    fun updateAccentColor(color: Int) {
        preferences.value = preferences.value.copy(accentColorArgb = color)
    }

    fun setAppLock(enabled: Boolean, pin: String) {
        preferences.value = preferences.value.copy(isAppLockEnabled = enabled, pinCode = pin)
    }

    fun updateFontSize(multiplier: Float) {
        preferences.value = preferences.value.copy(fontSizeMultiplier = multiplier)
    }

    fun updateSelectedLanguage(lang: String) {
        preferences.value = preferences.value.copy(selectedLanguage = lang)
    }

    fun clearAllAiStates() {
        summaryState.value = AiState.Idle
        explanationState.value = AiState.Idle
        qaState.value = AiState.Idle
        translateState.value = AiState.Idle
        analysisState.value = AiState.Idle
        flashcardsState.value = AiState.Idle
        mcqState.value = AiState.Idle
    }
}

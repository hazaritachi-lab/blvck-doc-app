package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class DocumentRepository(private val context: Context) {

    private val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "document_toolkit_database"
        ).fallbackToDestructiveMigration().build()
    }

    private val documentDao = database.documentDao()
    private val bookmarkDao = database.bookmarkDao()
    private val annotationDao = database.annotationDao()

    val allActiveDocuments: Flow<List<Document>> = documentDao.getAllActiveDocuments()
    val favoriteDocuments: Flow<List<Document>> = documentDao.getFavoriteDocuments()
    val trashedDocuments: Flow<List<Document>> = documentDao.getTrashedDocuments()

    fun getDocumentsByFolder(folder: String): Flow<List<Document>> =
        documentDao.getDocumentsByFolder(folder)

    suspend fun getDocumentById(id: Int): Document? =
        documentDao.getDocumentById(id)

    suspend fun insertDocument(document: Document): Long =
        documentDao.insertDocument(document)

    suspend fun updateDocument(document: Document) =
        documentDao.updateDocument(document)

    suspend fun deleteDocument(document: Document) =
        documentDao.deleteDocument(document)

    suspend fun emptyTrash() =
        documentDao.emptyTrash()

    // Bookmarks
    fun getBookmarksForDocument(docId: Int): Flow<List<Bookmark>> =
        bookmarkDao.getBookmarksForDocument(docId)

    suspend fun addBookmark(bookmark: Bookmark): Long =
        bookmarkDao.insertBookmark(bookmark)

    suspend fun removeBookmark(docId: Int, page: Int) =
        bookmarkDao.deleteBookmark(docId, page)

    // Annotations
    fun getAnnotationsForDocument(docId: Int): Flow<List<Annotation>> =
        annotationDao.getAnnotationsForDocument(docId)

    suspend fun addAnnotation(annotation: Annotation): Long =
        annotationDao.insertAnnotation(annotation)

    suspend fun removeAnnotation(annotation: Annotation) =
        annotationDao.deleteAnnotation(annotation)

    // Check and pre-populate with default documents if empty
    suspend fun checkAndPrepopulate() {
        val currentDocs = allActiveDocuments.first()
        if (currentDocs.isEmpty()) {
            val sampleDocs = listOf(
                Document(
                    title = "Project_Alpha_Proposal.pdf",
                    content = """PROJECT ALPHA SPECIFICATION PROPOSAL
Date: July 8, 2026
Author: Hazari Tachi
Status: Approved

1. EXECUTIVE SUMMARY
Project Alpha is a revolutionary decentralised cloud storage architecture designed to secure personal computing telemetry and documents with zero-trust encryption parameters.

2. SYSTEM ARCHITECTURE
Our approach utilizes dual-layer encryption:
- Layer 1: AES-GCM 256-bit client-side state encryption with keys stored in hardware-backed KeyStores (TEE).
- Layer 2: Authenticated ephemeral secure channel over Noise Protocol framework.

3. RESOURCE METRICS
The expected network latency is under 45ms for edge transactions. Storage overhead maintains a flat 1.12x amplification ratio compared to raw unencrypted bytes.

4. ROADMAP & TIMELINE
- Q3 2026: Android client prototype alpha release.
- Q4 2026: Multi-device sync orchestration.
- Q1 2027: Enterprise security auditing.""",
                    fileSize = 124500L,
                    folderName = "Work",
                    tags = "proposal,work,important",
                    pageCount = 3,
                    isFavorite = true
                ),
                Document(
                    title = "Tax_Invoice_2026_04.pdf",
                    content = """GENIUS SOLUTIONS INC. - TAX INVOICE
Invoice Number: GS-2026-9844
Date: April 15, 2026
Due Date: May 15, 2026

BILL TO:
Client: Nexus Tech Corp
Address: 100 Innovation Way, Suite B
Email: finance@nexustech.io

ITEMS DELIVERED:
1. Enterprise Cloud Consulting Services (Period: Mar 1 - Mar 31)
   Rate: ${'$'}150.00/hour | Hours: 80.00
   Amount: ${'$'}12,000.00

2. Machine Learning Pipeline Automation (Module A & B)
   Flat Fee
   Amount: ${'$'}8,500.00

SUBTOTAL: ${'$'}20,500.00
TAX (VAT 10%): ${'$'}2,050.00
GRAND TOTAL DUE: ${'$'}22,550.00

PAYMENT DETAILS:
Bank: Global Trust Bank
Account: 9988-7766-5544-2233
SWIFT: GTB_US_NY""",
                    fileSize = 48200L,
                    folderName = "Finance",
                    tags = "invoice,finance,tax",
                    pageCount = 1,
                    isFavorite = false
                ),
                Document(
                    title = "Hazari_Tachi_Resume.pdf",
                    content = """HAZARI TACHI - SENIOR PLATFORM ARCHITECT
Email: hazari.tachi@gmail.com | Phone: +1-555-0199
Website: github.com/hazaritachi | Location: San Francisco, CA

SUMMARY
Highly accomplished platform architect with 8+ years of experience engineering secure cloud platforms, high-throughput microservices, and client-side SDKs. Specialized in cryptographic protocols, zero-trust architectures, and Kotlin Multiplatform core engines.

TECHNICAL SKILLS
- Languages: Kotlin, Swift, Rust, TypeScript, SQL, Go
- Cloud & Infra: AWS, Google Cloud, Docker, Kubernetes, Terraform, PostgreSQL
- Security: OAuth2, OpenID Connect, AES, RSA, JWT, Noise Protocol
- Frameworks: Jetpack Compose, Ktor, React, Spring Boot, Room, Retrofit

PROFESSIONAL EXPERIENCE
Senior Platform Engineer | Acme Cloud Solutions (2023 - Present)
- Engineered a zero-trust encrypted document container deployed to over 2M active clients.
- Reduced multi-region backend synchronization latency by 32% using custom Coroutines orchestration.
- Mentored a distributed team of 6 software engineers across Kotlin and TypeScript development stacks.

Software Engineer | Security First Technologies (2019 - 2023)
- Maintained a secure Local KeyVault library written in Kotlin and integrated with Android KeyStore.
- Co-designed authentication modules with Google Identity and Firebase, improving compliance auditing.

EDUCATION
B.S. in Computer Science | Stanford University (2015 - 2019)""",
                    fileSize = 75300L,
                    folderName = "Personal",
                    tags = "resume,personal,job",
                    pageCount = 2,
                    isFavorite = true
                )
            )
            for (doc in sampleDocs) {
                documentDao.insertDocument(doc)
            }
        }
    }
}

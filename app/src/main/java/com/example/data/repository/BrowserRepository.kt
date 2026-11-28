package com.example.data.repository

import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryDao
import com.example.data.local.HistoryEntity
import com.example.data.local.TabDao
import com.example.data.local.TabEntity
import com.example.model.BrowserTab
import com.example.util.UrlUtils
import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val tabDao: TabDao
) {
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val history: Flow<List<HistoryEntity>> = historyDao.observeRecent()

    suspend fun toggleBookmark(title: String, url: String): Boolean {
        if (UrlUtils.isHomePage(url)) return false
        val existing = bookmarkDao.findByUrl(url)
        return if (existing != null) {
            bookmarkDao.deleteByUrl(url)
            false
        } else {
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title.ifBlank { UrlUtils.extractDisplayHost(url) },
                    url = url
                )
            )
            true
        }
    }

    suspend fun addBookmark(title: String, url: String) {
        if (UrlUtils.isHomePage(url)) return
        val existing = bookmarkDao.findByUrl(url)
        if (existing == null) {
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title.ifBlank { UrlUtils.extractDisplayHost(url) },
                    url = url
                )
            )
        }
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }

    suspend fun recordHistoryVisit(title: String, url: String) {
        if (UrlUtils.isHomePage(url)) return
        historyDao.insert(
            HistoryEntity(
                title = title.ifBlank { UrlUtils.extractDisplayHost(url) },
                url = url,
                visitedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun loadPersistedTabs(): List<BrowserTab> {
        return tabDao.getAllSync().map { entity ->
            BrowserTab(
                id = entity.id,
                title = entity.title,
                url = entity.url,
                isIncognito = false,
                isDesktopMode = entity.isDesktopMode,
                lastAccessedAt = entity.lastAccessedAt
            )
        }
    }

    suspend fun persistTabs(tabs: List<BrowserTab>) {
        val regularTabs = tabs.filterNot { it.isIncognito }
        tabDao.clearAll()
        if (regularTabs.isNotEmpty()) {
            tabDao.upsertAll(
                regularTabs.mapIndexed { index, tab ->
                    TabEntity(
                        id = tab.id,
                        title = tab.title,
                        url = tab.url,
                        isDesktopMode = tab.isDesktopMode,
                        orderIndex = index,
                        lastAccessedAt = tab.lastAccessedAt
                    )
                }
            )
        }
    }
}

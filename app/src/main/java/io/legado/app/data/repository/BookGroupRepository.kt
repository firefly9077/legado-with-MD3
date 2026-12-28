package io.legado.app.data.repository

import io.legado.app.data.dao.BookGroupDao
import io.legado.app.data.entities.BookGroup
import kotlinx.coroutines.flow.Flow

class BookGroupRepository(private val bookGroupDao: BookGroupDao) {

    suspend fun arrivalOrder(groupId: Long): Map<String, Long> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            bookGroupDao.clearDeletedArrivals()
            bookGroupDao.arrivals(groupId.coerceAtLeast(0L)).associate { it.bookUrl to it.serial }
        }

    suspend fun saveShelfOrder(groupId: Long, urls: List<String>, descending: Boolean) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            bookGroupDao.saveShelfOrder(groupId, urls, descending)
        }

    fun flowAll(): Flow<List<BookGroup>> {
        return bookGroupDao.flowAll()
    }

    fun flowSelect(): Flow<List<BookGroup>> {
        return bookGroupDao.flowSelect()
    }

    fun flowShow(): Flow<List<BookGroup>> {
        return bookGroupDao.flowShow()
    }

    suspend fun update(vararg bookGroup: BookGroup) {
        bookGroupDao.update(*bookGroup)
    }

    suspend fun insert(vararg bookGroup: BookGroup) {
        bookGroupDao.insert(*bookGroup)
    }

    suspend fun delete(vararg bookGroup: BookGroup) {
        bookGroupDao.delete(*bookGroup)
    }

    suspend fun getUnusedId(): Long {
        return bookGroupDao.getUnusedId()
    }

    fun getMaxOrder(): Int {
        return bookGroupDao.maxOrder
    }

    suspend fun getByID(id: Long): BookGroup? {
        return bookGroupDao.getByID(id)
    }

    suspend fun getIdsSum(): Long {
        return bookGroupDao.idsSum
    }

    suspend fun getGroupNames(id: Long): List<String> {
        return bookGroupDao.getGroupNames(id)
    }

    suspend fun clearCover(groupId: Long) {
        bookGroupDao.clearCover(groupId)
    }
}

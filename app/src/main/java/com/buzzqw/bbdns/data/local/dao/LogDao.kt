/*
 * Copyright (C) 2025-2026 Vexzure
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package com.buzzqw.bbdns.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.buzzqw.bbdns.domain.model.Log
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: Log)

    /** One transaction for a whole batch: the callers write many rows at once. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<Log>)

    @Query("DELETE FROM logs WHERE id = :id")
    suspend fun deleteLogById(id: Int)

    @Query("DELETE FROM logs")
    suspend fun deleteLogs()

    @Query("DELETE FROM logs WHERE packet_time < :cutoff")
    suspend fun deleteLogsOlderThan(cutoff: Long): Int

    @Query("DELETE FROM logs WHERE id NOT IN (SELECT id FROM logs ORDER BY packet_time DESC LIMIT :keep)")
    suspend fun trimToLatest(keep: Int): Int

    @Query("SELECT * FROM logs WHERE id = :id")
    suspend fun getLogById(id: Int): Log?

    @Query("SELECT * FROM logs ORDER BY packet_time DESC")
    fun getAllLogs(): Flow<List<Log>>
}

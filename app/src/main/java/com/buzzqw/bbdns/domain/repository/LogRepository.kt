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

package com.buzzqw.bbdns.domain.repository

import com.buzzqw.bbdns.domain.model.Log
import kotlinx.coroutines.flow.Flow

interface LogRepository {

    suspend fun insertLog(log: Log)

    /** Insert a batch in a single transaction. */
    suspend fun insertLogs(logs: List<Log>)

    suspend fun deleteLogById(id: Int)

    suspend fun deleteLogs()

    suspend fun getLogById(id: Int): Log?

    suspend fun getAllLogs(): Flow<List<Log>>
}
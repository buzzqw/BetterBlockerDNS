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

package com.buzzqw.bbdns.domain.usecase.log

import com.buzzqw.bbdns.core.utils.Error
import com.buzzqw.bbdns.core.utils.Result
import com.buzzqw.bbdns.domain.model.Application
import com.buzzqw.bbdns.domain.model.Log
import com.buzzqw.bbdns.domain.repository.ApplicationRepository
import com.buzzqw.bbdns.domain.repository.LogRepository
import javax.inject.Inject

class AddLog @Inject constructor(
    private val logRepository: LogRepository
) {
    suspend fun execute(log: Log): Result<Unit, Error> {
        return try {
            logRepository.insertLog(log)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Failure(Error.ServerError(e.message ?: "Error while adding log $log"))
        }
    }

    /** Write a batch in one database transaction. */
    suspend fun execute(logs: List<Log>): Result<Unit, Error> {
        if (logs.isEmpty()) return Result.Success(Unit)
        return try {
            logRepository.insertLogs(logs)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Failure(Error.ServerError(e.message ?: "Error while adding ${logs.size} logs"))
        }
    }
}
